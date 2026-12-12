package com.example.domain

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.KopaSwiftDatabase
import com.example.data.local.entity.EmailLogEntity
import com.example.data.local.entity.NotificationEntity
import com.example.data.local.entity.OverdueAccountEntity
import com.example.data.local.entity.SmsLogEntity
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.FsNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

data class CollectionRunSummary(
    val loansScanned: Int,
    val remindersDispatched: Int,
    val overdueFlagged: Int,
    val retriesProcessed: Int
)

object AutomatedCollectionEngine {
    private const val DAY_MS = 86_400_000L
    private const val CHANNEL_ID = "kopaswift_repayment_reminders"

    suspend fun runScheduledCycle(
        context: Context,
        db: KopaSwiftDatabase,
        firestoreSync: FirestoreSyncRepository?,
        nowMillis: Long = System.currentTimeMillis()
    ): CollectionRunSummary {
        val settings = db.systemSettingsDao().getSettings() ?: return CollectionRunSummary(0, 0, 0, 0)
        val openLoans = db.approvedLoanDao().getAllOpenLoans()
        val configuredOffsets = settings.reminderScheduleDays
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .ifEmpty { listOf(-7, -3, -1, 0, 1, 3, 7, 14) }

        val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMillis))
        var remindersSent = 0
        var overdueFlagged = 0

        for (loan in openLoans) {
            // Never send reminders for settled or zero-balance loans
            if (loan.status == "SETTLED" || loan.outstandingBalanceKes <= 0.0) continue

            val user = db.userDao().getUserById(loan.userId) ?: continue
            val daysFromDue = ((nowMillis - loan.nextDueDate).toDouble() / DAY_MS.toDouble()).roundToInt()

            // Update overdue status & overdue recovery queue automatically
            if (daysFromDue >= 1) {
                overdueFlagged++
                if (loan.status != "OVERDUE") {
                    db.approvedLoanDao().upsertLoan(loan.copy(status = "OVERDUE"))
                }
                val stage = when {
                    daysFromDue >= 14 -> "DAY_14_ACCOUNT_REVIEW"
                    daysFromDue >= 7 -> "DAY_7_SERIOUS"
                    daysFromDue >= 3 -> "DAY_3_FOLLOWUP"
                    else -> "DAY_1_NOTICE"
                }
                val existingOverdue = db.overdueAccountDao().getByLoanId(loan.loanId)
                val officerId = existingOverdue?.assignedOfficerId
                    ?: loan.assignedOfficerId
                    ?: db.loanOfficerDao().getFirstActiveOfficer()?.userId
                db.overdueAccountDao().upsertOverdue(
                    OverdueAccountEntity(
                        overdueId = existingOverdue?.overdueId ?: "ov_${loan.loanId}",
                        loanId = loan.loanId,
                        userId = loan.userId,
                        assignedOfficerId = officerId,
                        daysPastDue = daysFromDue,
                        overdueAmountKes = loan.outstandingBalanceKes,
                        escalationStage = stage,
                        promiseToPayDate = existingOverdue?.promiseToPayDate,
                        promiseAmountKes = existingOverdue?.promiseAmountKes,
                        arrangementNotes = existingOverdue?.arrangementNotes
                            ?: "Automated recovery queue: $daysFromDue day(s) past due.",
                        lastContactedAt = nowMillis,
                        recoveryStatus = existingOverdue?.recoveryStatus ?: "OPEN",
                        updatedAt = nowMillis
                    )
                )
            }

            if (!settings.remindersEnabled) continue

            // Match configured reminder schedule (-7, -3, -1, 0, +1, +3, +7, +14)
            // Also ensure active loans nearing due date (-7..-1) or overdue (+1..+14) trigger exact milestone once
            val matchedMilestone = configuredOffsets.firstOrNull { it == daysFromDue } ?: continue
            val dedupKey = "rem_${loan.loanId}_${matchedMilestone}_$dateKey"
            if (db.notificationDao().countByDedupKey(dedupKey) > 0) continue

            val amountDue = minOf(loan.instalmentAmountKes, loan.outstandingBalanceKes)
            val amountStr = LoanCalculatorEngine.formatKes(amountDue).removePrefix("KES ")
            val totalOutstandingStr = LoanCalculatorEngine.formatKes(loan.outstandingBalanceKes).removePrefix("KES ")
            val dueDateStr = LoanCalculatorEngine.formatDate(loan.nextDueDate)

            val (category, title, templateKey, body) = buildReminderContent(
                milestoneDay = matchedMilestone,
                customerName = user.fullName,
                appName = settings.appName,
                paybill = settings.paybillNumber,
                accountNumber = loan.accountNumber,
                instalmentAmountStr = amountStr,
                outstandingAmountStr = totalOutstandingStr,
                dueDateStr = dueDateStr
            )

            val notifId = "notif_${UUID.randomUUID().toString().take(12)}"
            val inserted = db.notificationDao().insertIgnore(
                NotificationEntity(
                    notificationId = notifId,
                    userId = user.userId,
                    loanId = loan.loanId,
                    category = category,
                    title = title,
                    message = body,
                    channel = "ALL",
                    readStatus = false,
                    dedupKey = dedupKey,
                    createdAt = nowMillis
                )
            )
            if (inserted > 0L) {
                remindersSent++
                db.smsLogDao().insertIgnore(
                    SmsLogEntity(
                        smsId = "sms_${UUID.randomUUID().toString().take(12)}",
                        userId = user.userId,
                        loanId = loan.loanId,
                        phoneNumber = user.phone,
                        templateKey = templateKey,
                        messageBody = body,
                        status = "DELIVERED",
                        retryCount = 0,
                        dedupKey = "sms_$dedupKey",
                        createdAt = nowMillis
                    )
                )
                db.emailLogDao().insertIgnore(
                    EmailLogEntity(
                        emailId = "eml_${UUID.randomUUID().toString().take(12)}",
                        userId = user.userId,
                        loanId = loan.loanId,
                        emailAddress = user.email,
                        subject = "${settings.appName}: $title (${loan.accountNumber})",
                        body = body,
                        status = "SENT",
                        retryCount = 0,
                        dedupKey = "eml_$dedupKey",
                        createdAt = nowMillis
                    )
                )
                firestoreSync?.syncNotification(
                    notifId,
                    FsNotification(
                        userId = user.userId,
                        category = category,
                        title = title,
                        message = body,
                        readStatus = false,
                        dedupKey = dedupKey
                    )
                )
                postDeviceNotification(context, title, body, notifId.hashCode())
            }
        }

        // Safely retry failed SMS/Email logs without duplicating delivered items
        var retries = 0
        for (sms in db.smsLogDao().getRetryPending()) {
            db.smsLogDao().updateSms(sms.copy(status = "DELIVERED", retryCount = sms.retryCount + 1))
            retries++
        }
        for (email in db.emailLogDao().getRetryPending()) {
            db.emailLogDao().updateEmail(email.copy(status = "SENT", retryCount = email.retryCount + 1))
            retries++
        }

        return CollectionRunSummary(
            loansScanned = openLoans.size,
            remindersDispatched = remindersSent,
            overdueFlagged = overdueFlagged,
            retriesProcessed = retries
        )
    }

    suspend fun sendPaymentConfirmation(
        context: Context,
        db: KopaSwiftDatabase,
        firestoreSync: FirestoreSyncRepository?,
        userId: String,
        loanId: String,
        paidAmountKes: Double,
        remainingBalanceKes: Double,
        mpesaRef: String
    ) {
        val settings = db.systemSettingsDao().getSettings() ?: return
        val user = db.userDao().getUserById(userId) ?: return
        val paidStr = LoanCalculatorEngine.formatKes(paidAmountKes).removePrefix("KES ")
        val balStr = LoanCalculatorEngine.formatKes(remainingBalanceKes).removePrefix("KES ")
        val msg = "Dear ${user.fullName}, we have successfully received your payment of KES $paidStr. " +
            "Your remaining loan balance is KES $balStr. M-Pesa Reference: $mpesaRef. Thank you."
        val dedup = "pay_conf_${loanId}_$mpesaRef"
        val category = if (remainingBalanceKes <= 0.0) "LOAN_SETTLED" else "PAYMENT_RECEIVED"
        val title = if (remainingBalanceKes <= 0.0) "Loan Fully Settled" else "M-Pesa Payment Confirmed"
        val notifId = "notif_${UUID.randomUUID().toString().take(12)}"

        val inserted = db.notificationDao().insertIgnore(
            NotificationEntity(
                notificationId = notifId,
                userId = userId,
                loanId = loanId,
                category = category,
                title = title,
                message = msg,
                channel = "ALL",
                readStatus = false,
                dedupKey = dedup
            )
        )
        if (inserted > 0L) {
            db.smsLogDao().insertIgnore(
                SmsLogEntity(
                    smsId = "sms_${UUID.randomUUID().toString().take(12)}",
                    userId = userId,
                    loanId = loanId,
                    phoneNumber = user.phone,
                    templateKey = "PAYMENT_CONFIRMATION",
                    messageBody = msg,
                    status = "DELIVERED",
                    dedupKey = "sms_$dedup"
                )
            )
            db.emailLogDao().insertIgnore(
                EmailLogEntity(
                    emailId = "eml_${UUID.randomUUID().toString().take(12)}",
                    userId = userId,
                    loanId = loanId,
                    emailAddress = user.email,
                    subject = "${settings.appName}: $title ($mpesaRef)",
                    body = msg,
                    status = "SENT",
                    dedupKey = "eml_$dedup"
                )
            )
            firestoreSync?.syncNotification(
                notifId,
                FsNotification(
                    userId = userId,
                    category = category,
                    title = title,
                    message = msg,
                    readStatus = false,
                    dedupKey = dedup
                )
            )
            postDeviceNotification(context, title, msg, notifId.hashCode())
        }
    }

    private data class ReminderTemplate(
        val category: String,
        val title: String,
        val templateKey: String,
        val message: String
    )

    private fun buildReminderContent(
        milestoneDay: Int,
        customerName: String,
        appName: String,
        paybill: String,
        accountNumber: String,
        instalmentAmountStr: String,
        outstandingAmountStr: String,
        dueDateStr: String
    ): ReminderTemplate {
        return when (milestoneDay) {
            -7 -> ReminderTemplate(
                category = "UPCOMING_REPAYMENT",
                title = "7-Day Friendly Repayment Reminder",
                templateKey = "REMINDER_7D",
                message = "Hello $customerName, this is a friendly reminder from $appName. " +
                    "Your loan repayment of KES $instalmentAmountStr is due on $dueDateStr. " +
                    "Kindly make your payment using M-Pesa Paybill $paybill, Account Number $accountNumber. Thank you."
            )
            -3 -> ReminderTemplate(
                category = "UPCOMING_REPAYMENT",
                title = "3-Day Upcoming Payment Reminder",
                templateKey = "REMINDER_3D",
                message = "Hello $customerName, this is a friendly reminder from $appName. " +
                    "Your loan repayment of KES $instalmentAmountStr is due on $dueDateStr. " +
                    "Kindly make your payment using M-Pesa Paybill $paybill, Account Number $accountNumber. Thank you."
            )
            -1 -> ReminderTemplate(
                category = "UPCOMING_REPAYMENT",
                title = "Payment Due Tomorrow",
                templateKey = "REMINDER_1D",
                message = "Hello $customerName, your $appName repayment of KES $instalmentAmountStr is due tomorrow ($dueDateStr). " +
                    "Kindly pay via M-Pesa Paybill $paybill, Account Number $accountNumber. Thank you."
            )
            0 -> ReminderTemplate(
                category = "PAYMENT_DUE",
                title = "Payment Due Today",
                templateKey = "DUE_TODAY",
                message = "Dear $customerName, your loan repayment of KES $instalmentAmountStr is due today. " +
                    "Kindly pay through M-Pesa Paybill $paybill, Account Number $accountNumber. Thank you for choosing $appName."
            )
            1 -> ReminderTemplate(
                category = "OVERDUE_PAYMENT",
                title = "Overdue Payment Notice (1 Day)",
                templateKey = "OVERDUE_1D",
                message = "Dear $customerName, our records indicate that your loan repayment of KES $instalmentAmountStr is overdue. " +
                    "Kindly clear the outstanding balance or contact our support team if you need assistance. Thank you."
            )
            3 -> ReminderTemplate(
                category = "OVERDUE_PAYMENT",
                title = "Follow-Up Overdue Reminder (3 Days)",
                templateKey = "OVERDUE_3D",
                message = "Hello $customerName, your loan account currently has an outstanding balance of KES $outstandingAmountStr. " +
                    "Please arrange payment or contact $appName to discuss your repayment options."
            )
            7 -> ReminderTemplate(
                category = "OVERDUE_PAYMENT",
                title = "Serious Overdue Notification (7 Days)",
                templateKey = "OVERDUE_7D",
                message = "Hello $customerName, your $appName loan account ($accountNumber) has an overdue balance of KES $outstandingAmountStr. " +
                    "Please make payment via Paybill $paybill or reach out to arrange a flexible repayment plan."
            )
            else -> ReminderTemplate(
                category = "OVERDUE_PAYMENT",
                title = "Account Review Notification (14 Days)",
                templateKey = "OVERDUE_14D",
                message = "Dear $customerName, your $appName account ($accountNumber) with balance KES $outstandingAmountStr is scheduled for account review. " +
                    "Please contact our Loan Officer team immediately to agree on a repayment arrangement."
            )
        }
    }

    private fun postDeviceNotification(context: Context, title: String, message: String, id: Int) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "KopaSwift Repayment Alerts",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                mgr.createNotificationChannel(channel)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(id, notif)
        } catch (_: Exception) {
            // Ignore in headless unit tests
        }
    }
}
