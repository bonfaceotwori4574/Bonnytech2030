package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.local.entity.ApprovedLoanEntity
import com.example.data.local.entity.MpesaPaymentEntity
import com.example.data.preferences.ThemeMode
import com.example.data.remote.DarajaClient
import com.example.domain.LoanCalculatorEngine
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExecutiveHeroCard
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFintechColors
import com.example.ui.viewmodel.MainViewModel

@Composable
fun MyLoansAndDetailsScreen(
    viewModel: MainViewModel,
    onRepayLoan: (String) -> Unit
) {
    val loans by viewModel.userLoans.collectAsState()
    val apps by viewModel.userApplications.collectAsState()
    val settings by viewModel.systemSettings.collectAsState()
    var selectedLoan by remember { mutableStateOf<ApprovedLoanEntity?>(null) }

    val statementLoan = selectedLoan
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && statementLoan != null) {
            val lines = listOf(
                "Account Number: ${statementLoan.accountNumber}",
                "Product: ${statementLoan.productName} (${statementLoan.interestMethod})",
                "Principal Disbursed: ${LoanCalculatorEngine.formatKes(statementLoan.principalKes)}",
                "Interest + Fees: ${LoanCalculatorEngine.formatKes(statementLoan.interestKes + statementLoan.processingFeeKes)}",
                "Total Repaid: ${LoanCalculatorEngine.formatKes(statementLoan.amountRepaidKes)}",
                "Outstanding Balance: ${LoanCalculatorEngine.formatKes(statementLoan.outstandingBalanceKes)}",
                "Status: ${statementLoan.status}",
                "Disbursed Date: ${LoanCalculatorEngine.formatDateTime(statementLoan.disbursedAt)}",
                "Next Due Date: ${LoanCalculatorEngine.formatDate(statementLoan.nextDueDate)}"
            )
            viewModel.exportPdfReport(
                uri = uri,
                title = "KopaSwift Customer Loan Statement",
                subtitle = "Account ${statementLoan.accountNumber} • Generated ${LoanCalculatorEngine.formatDateTime(System.currentTimeMillis())}",
                lines = lines
            )
        }
    }

    if (statementLoan != null) {
        val schedules by viewModel.observeSchedulesForLoan(statementLoan.loanId).collectAsState(initial = emptyList())
        val earlyQuote = LoanCalculatorEngine.calculateEarlySettlement(
            outstandingBalanceKes = statementLoan.outstandingBalanceKes,
            totalInterestKes = statementLoan.interestKes,
            totalPayableKes = statementLoan.totalPayableKes,
            amountRepaidKes = statementLoan.amountRepaidKes,
            discountPercentOnRemainingInterest = settings.earlySettlementDiscountPercent
        )
        var showRestructureDialog by remember { mutableStateOf(false) }

        if (showRestructureDialog) {
            var reason by remember { mutableStateOf("Temporary cashflow adjustment") }
            AlertDialog(
                onDismissRequest = { showRestructureDialog = false },
                title = { Text("Request Flexible Repayment Plan") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Extend your next due date by 14 days for ${statementLoan.accountNumber}.")
                        OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") })
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.requestRestructure(statementLoan.loanId, 14, reason)
                        showRestructureDialog = false
                    }) { Text("Confirm +14 Days") }
                },
                dismissButton = { TextButton(onClick = { showRestructureDialog = false }) { Text("Cancel") } }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TextButton(onClick = { selectedLoan = null }) { Text("< Back to My Loans") }
                ExecutiveHeroCard(
                    title = "${statementLoan.productName.uppercase()} • ${statementLoan.accountNumber}",
                    primaryAmountKes = statementLoan.outstandingBalanceKes,
                    subtitle = "Repaid ${LoanCalculatorEngine.formatKes(statementLoan.amountRepaidKes)} of ${LoanCalculatorEngine.formatKes(statementLoan.totalPayableKes)}",
                    badgeText = statementLoan.status
                ) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Early Settlement Quote: ${LoanCalculatorEngine.formatKes(earlyQuote.netPayoffKes)} (Save ${LoanCalculatorEngine.formatKes(earlyQuote.unearnedInterestDiscountKes)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (statementLoan.status != "SETTLED") {
                        Button(onClick = { onRepayLoan(statementLoan.loanId) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("Repay M-Pesa")
                        }
                        OutlinedButton(onClick = { showRestructureDialog = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("Restructure")
                        }
                    }
                    OutlinedButton(
                        onClick = { pdfLauncher.launch("KopaSwift_Statement_${statementLoan.accountNumber}.pdf") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("PDF Statement")
                    }
                }
            }

            item { Text("Instalment Schedule", style = MaterialTheme.typography.titleMedium) }

            items(schedules) { sch ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Instalment #${sch.instalmentNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Due ${LoanCalculatorEngine.formatDate(sch.dueDateMillis)}", style = MaterialTheme.typography.bodySmall)
                            Text("Paid: ${LoanCalculatorEngine.formatKes(sch.amountPaidKes)} / ${LoanCalculatorEngine.formatKes(sch.totalDueKes)}", style = MaterialTheme.typography.labelSmall)
                        }
                        StatusBadgeChip(sch.status)
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("My Loans & Applications", style = MaterialTheme.typography.headlineSmall) }

        if (loans.isEmpty()) {
            item { EmptyStateCard("No Active Loans", "Apply for a loan to view your repayment schedule and statements here.") }
        } else {
            items(loans) { loan ->
                Card(modifier = Modifier.fillMaxWidth().clickable { selectedLoan = loan }) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${loan.productName} (${loan.accountNumber})", style = MaterialTheme.typography.titleMedium)
                            StatusBadgeChip(loan.status)
                        }
                        Text(
                            "Outstanding: ${LoanCalculatorEngine.formatKes(loan.outstandingBalanceKes)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Next Due: ${LoanCalculatorEngine.formatDate(loan.nextDueDate)} • Tap for schedule & PDF statement",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Text("Loan Application History", style = MaterialTheme.typography.titleMedium) }

        items(apps) { app ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${app.productName} • ${LoanCalculatorEngine.formatKes(app.requestedAmountKes)}", style = MaterialTheme.typography.titleSmall)
                        StatusBadgeChip(app.status)
                    }
                    Text("Score: ${app.assessmentScore} (${app.riskTier} Risk) • ${app.decisionType}", style = MaterialTheme.typography.labelSmall)
                    Text(app.decisionReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun RepayLoanMpesaScreen(
    viewModel: MainViewModel,
    preselectedLoanId: String? = null
) {
    val user by viewModel.currentUser.collectAsState()
    val loans by viewModel.userLoans.collectAsState()
    val payments by viewModel.userPayments.collectAsState()
    val settings by viewModel.systemSettings.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val semantics = LocalFintechColors.current

    val openLoans = loans.filter { it.status != "SETTLED" && it.outstandingBalanceKes > 0.0 }
    var selectedLoan by remember(openLoans, preselectedLoanId) {
        mutableStateOf(openLoans.firstOrNull { it.loanId == preselectedLoanId } ?: openLoans.firstOrNull())
    }
    var paymentType by remember { mutableStateOf("INSTALMENT") }
    var phoneText by remember(user) { mutableStateOf(user?.phone ?: "254712345678") }
    var amountText by remember(selectedLoan, paymentType) {
        val defaultAmt = when (paymentType) {
            "FULL_SETTLEMENT" -> selectedLoan?.outstandingBalanceKes ?: 0.0
            "EARLY_SETTLEMENT" -> selectedLoan?.let {
                LoanCalculatorEngine.calculateEarlySettlement(
                    it.outstandingBalanceKes, it.interestKes, it.totalPayableKes, it.amountRepaidKes,
                    settings.earlySettlementDiscountPercent
                ).netPayoffKes
            } ?: 0.0
            else -> selectedLoan?.let { minOf(it.instalmentAmountKes, it.outstandingBalanceKes) } ?: 1000.0
        }
        mutableStateOf(defaultAmt.toInt().toString())
    }
    var activeStkPayment by remember { mutableStateOf<MpesaPaymentEntity?>(null) }
    var confirmedReceipt by remember { mutableStateOf<MpesaPaymentEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("M-Pesa STK Push Repayment", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Paybill ${settings.paybillNumber} • ${if (DarajaClient.hasLiveCredentials()) "Live Daraja Sandbox" else "Daraja Sandbox Verification Mode"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (openLoans.isEmpty()) {
            item { EmptyStateCard("All Loans Settled", "You have no outstanding loan balances to repay.") }
        } else {
            item {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Select Loan Account", style = MaterialTheme.typography.titleMedium)
                        openLoans.forEach { loan ->
                            val isSel = loan.loanId == selectedLoan?.loanId
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { selectedLoan = loan },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                )
                            ) {
                                Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("${loan.productName} (${loan.accountNumber})", style = MaterialTheme.typography.titleSmall)
                                        Text("Balance: ${LoanCalculatorEngine.formatKes(loan.outstandingBalanceKes)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    StatusBadgeChip(loan.status)
                                }
                            }
                        }

                        Text("Repayment Type", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("INSTALMENT" to "Instalment", "PARTIAL" to "Partial", "EARLY_SETTLEMENT" to "Early Settle", "FULL_SETTLEMENT" to "Full Payoff")
                                .forEach { (code, lbl) ->
                                    FilterChip(selected = paymentType == code, onClick = { paymentType = code }, label = { Text(lbl) })
                                }
                        }

                        OutlinedTextField(
                            value = phoneText,
                            onValueChange = { phoneText = it },
                            label = { Text("M-Pesa Phone Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("mpesa_phone_input")
                        )

                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Amount (KES)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("mpesa_amount_input")
                        )

                        Surface(color = semantics.successContainer, shape = MaterialTheme.shapes.small) {
                            Text(
                                "Security Notice: KopaSwift never collects or stores your M-Pesa PIN. Enter your PIN only on the Safaricom STK prompt on your phone.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        Button(
                            onClick = {
                                val target = selectedLoan ?: return@Button
                                val amt = amountText.toDoubleOrNull() ?: 0.0
                                confirmedReceipt = null
                                viewModel.initiateMpesaPayment(target.loanId, phoneText, amt, paymentType) {
                                    activeStkPayment = it
                                }
                            },
                            enabled = !isBusy && selectedLoan != null,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("send_stk_push_button")
                        ) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = "STK Push")
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBusy) "Sending STK Push..." else "Send M-Pesa STK Push")
                        }
                    }
                }
            }
        }

        activeStkPayment?.let { pending ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("STK Push Pending Safaricom Callback", style = MaterialTheme.typography.titleMedium)
                        Text("CheckoutRequestID: ${pending.checkoutRequestId}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily))
                        Text("Amount: ${LoanCalculatorEngine.formatKes(pending.amountKes)} • Phone: ${pending.phoneNumber}")
                        Button(
                            onClick = {
                                viewModel.verifyAndConfirmMpesaPayment(pending.paymentId) {
                                    confirmedReceipt = it
                                    activeStkPayment = null
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("confirm_stk_callback_button")
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = "Verify STK")
                            Spacer(Modifier.width(8.dp))
                            Text(if (DarajaClient.hasLiveCredentials()) "Query Daraja STK Status" else "Verify Daraja STK Callback")
                        }
                    }
                }
            }
        }

        confirmedReceipt?.let { rec ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = semantics.successContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Official M-Pesa Transaction Receipt", style = MaterialTheme.typography.titleMedium, color = semantics.success)
                        Text("Receipt: ${rec.mpesaReceiptNumber}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                        Text("Amount Paid: ${LoanCalculatorEngine.formatKes(rec.amountKes)} • Phone: ${rec.phoneNumber}")
                        Text("Confirmed: ${LoanCalculatorEngine.formatDateTime(rec.confirmedAt ?: rec.createdAt)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item { Text("Payment History", style = MaterialTheme.typography.titleMedium) }

        items(payments) { p ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(p.mpesaReceiptNumber ?: p.checkoutRequestId.take(18), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                        Text("${p.paymentType} • ${p.phoneNumber}", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(LoanCalculatorEngine.formatKes(p.amountKes), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                        StatusBadgeChip(p.status)
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(viewModel: MainViewModel) {
    val notifications by viewModel.userNotifications.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val context = LocalContext.current

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Notification Center", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = { viewModel.markAllNotificationsRead() }) { Text("Mark All Read") }
            }
        }

        item {
            Card {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Reminder Channels", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("SMS Reminders", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = prefs.smsRemindersEnabled, onCheckedChange = { viewModel.setNotificationPrefs(it, prefs.emailRemindersEnabled, prefs.inAppRemindersEnabled) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Email Reminders", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = prefs.emailRemindersEnabled, onCheckedChange = { viewModel.setNotificationPrefs(prefs.smsRemindersEnabled, it, prefs.inAppRemindersEnabled) })
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OutlinedButton(onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                            Text("Enable System Push Alerts")
                        }
                    }
                }
            }
        }

        if (notifications.isEmpty()) {
            item { EmptyStateCard("No Notifications", "Automated repayment reminders and loan updates appear here.") }
        } else {
            items(notifications) { n ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.markNotificationRead(n.notificationId) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (n.readStatus) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusBadgeChip(n.category)
                        }
                        Text(n.message, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${LoanCalculatorEngine.formatDateTime(n.createdAt)} • ${if (n.readStatus) "Read" else "Tap to mark read"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SupportCenterScreen(viewModel: MainViewModel) {
    val tickets by viewModel.userTickets.collectAsState()
    var category by remember { mutableStateOf("REPAYMENT_INQUIRY") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Customer Support Center", style = MaterialTheme.typography.headlineSmall)
            Text("Submit repayment inquiries, payment disputes, or complaints", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("REPAYMENT_INQUIRY" to "Repayment", "PAYMENT_DISPUTE" to "Dispute", "COMPLAINT" to "Complaint")
                            .forEach { (code, lbl) ->
                                FilterChip(selected = category == code, onClick = { category = code }, label = { Text(lbl) })
                            }
                    }
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Message / M-Pesa Reference Details") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            viewModel.submitTicket(category, subject, description) {
                                subject = ""
                                description = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Submit Support Ticket")
                    }
                }
            }
        }

        item { Text("Your Support Tickets", style = MaterialTheme.typography.titleMedium) }

        items(tickets) { t ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(t.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusBadgeChip(t.status)
                    }
                    Text(t.description, style = MaterialTheme.typography.bodySmall)
                    t.adminResponse?.let { resp ->
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                            Text("Support Response: $resp", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileAndSettingsScreen(
    viewModel: MainViewModel,
    onOpenKyc: () -> Unit
) {
    val user by viewModel.currentUser.collectAsState()
    val profile by viewModel.currentProfile.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var newPin by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(user?.fullName ?: "Customer", style = MaterialTheme.typography.titleLarge)
                    Text("${user?.email ?: ""} • ${user?.phone ?: ""}", style = MaterialTheme.typography.bodySmall)
                    Text("Role: ${user?.role ?: "CUSTOMER"} • Branch: ${profile?.branchCode ?: "NBI-HQ"}", style = MaterialTheme.typography.labelMedium)
                    Text("Referral Code: ${profile?.referralCode ?: "KOPA-NEW"} • Loyalty Points: ${profile?.loyaltyPoints ?: 50}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Button(onClick = onOpenKyc, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Edit KYC, National ID & Profile Details")
                    }
                }
            }
        }

        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance (Light / Dark Mode)", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reset Security Password / PIN", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it },
                        label = { Text("New Password / PIN (6+ chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            viewModel.resetSecurityPin(newPin)
                            newPin = ""
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Update Security Credential") }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { signOutUser(credentialManager, scope) },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.Default.Logout, contentDescription = "Sign Out")
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
