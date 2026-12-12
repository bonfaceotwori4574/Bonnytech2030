package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// 1. Users
@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true), Index(value = ["phone"])]
)
data class UserEntity(
    @PrimaryKey val userId: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val nationalId: String,
    val passwordHash: String,
    val passwordSalt: String,
    val role: String, // CUSTOMER, LOAN_OFFICER, ADMIN, SUPER_ADMIN
    val accountStatus: String, // ACTIVE, SUSPENDED, LOCKED
    val suspensionReason: String? = null,
    val failedLoginAttempts: Int = 0,
    val lastLoginAt: Long = System.currentTimeMillis(),
    val sessionExpiresAt: Long = System.currentTimeMillis() + 30 * 60_000L,
    val createdAt: Long = System.currentTimeMillis()
)

// 2. Customer Profiles
@Entity(
    tableName = "customer_profiles",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["userId"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"], unique = true)]
)
data class CustomerProfileEntity(
    @PrimaryKey val customerId: String,
    val userId: String,
    val residentialAddress: String,
    val employmentStatus: String,
    val employerOrBusinessName: String,
    val monthlyIncomeKes: Double,
    val existingObligationsKes: Double,
    val nextOfKinName: String,
    val nextOfKinPhone: String,
    val nextOfKinRelationship: String,
    val creditScore: Int = 650,
    val loanLimitKes: Double = 35000.0,
    val loyaltyPoints: Int = 50,
    val referralCode: String,
    val referredByCode: String? = null,
    val branchCode: String = "NBI-HQ",
    val repeatBorrowerTier: String = "BRONZE",
    val profilePhotoUri: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

// 3. Identity Verification
@Entity(
    tableName = "identity_verifications",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["userId"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"], unique = true)]
)
data class IdentityVerificationEntity(
    @PrimaryKey val verificationId: String,
    val userId: String,
    val nationalIdNumber: String,
    val idFrontUri: String? = null,
    val idBackUri: String? = null,
    val selfieUri: String? = null,
    val phoneVerified: Boolean = false,
    val otpLastCodeHash: String? = null,
    val otpExpiresAt: Long = 0L,
    val kycStatus: String = "PENDING", // PENDING, VERIFIED, REJECTED, MORE_INFO_REQUIRED
    val verifiedBy: String? = null,
    val verifiedAt: Long? = null,
    val notes: String? = null
)

// 4. Loan Products
@Entity(tableName = "loan_products")
data class LoanProductEntity(
    @PrimaryKey val productId: String,
    val name: String,
    val description: String,
    val minAmountKes: Double,
    val maxAmountKes: Double,
    val minDurationDays: Int,
    val maxDurationDays: Int,
    val annualInterestRatePercent: Double,
    val processingFeePercent: Double,
    val interestMethod: String, // FLAT_RATE, REDUCING_BALANCE
    val allowedFrequencies: String, // WEEKLY,BIWEEKLY,MONTHLY
    val minCreditScore: Int,
    val minMonthlyIncomeKes: Double,
    val latePenaltyPercentPerDay: Double,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

// 5. Loan Applications
@Entity(
    tableName = "loan_applications",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["userId"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = LoanProductEntity::class,
            parentColumns = ["productId"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("userId"), Index("productId"), Index("status")]
)
data class LoanApplicationEntity(
    @PrimaryKey val applicationId: String,
    val userId: String,
    val productId: String,
    val productName: String,
    val requestedAmountKes: Double,
    val approvedAmountKes: Double? = null,
    val durationDays: Int,
    val repaymentFrequency: String, // WEEKLY, BIWEEKLY, MONTHLY
    val interestMethod: String, // FLAT_RATE, REDUCING_BALANCE
    val purpose: String,
    val employmentStatus: String,
    val monthlyIncomeKes: Double,
    val existingObligationsKes: Double,
    val supportingDocUri: String? = null,
    val calculatedInterestKes: Double,
    val calculatedFeeKes: Double,
    val calculatedTotalRepayableKes: Double,
    val calculatedInstalmentKes: Double,
    val instalmentCount: Int,
    val assessmentScore: Int,
    val riskTier: String, // LOW, MEDIUM, HIGH
    val status: String, // PENDING, UNDER_REVIEW, APPROVED, REJECTED, MORE_INFO_REQUIRED, DISBURSED
    val decisionType: String, // AUTO, MANUAL, PENDING
    val decisionReason: String,
    val reviewedBy: String? = null,
    val agreementAccepted: Boolean = false,
    val isTopUp: Boolean = false,
    val parentLoanId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// 6. Approved Loans
@Entity(
    tableName = "approved_loans",
    foreignKeys = [
        ForeignKey(
            entity = LoanApplicationEntity::class,
            parentColumns = ["applicationId"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["userId"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["applicationId"], unique = true), Index("userId"), Index("status")]
)
data class ApprovedLoanEntity(
    @PrimaryKey val loanId: String,
    val applicationId: String,
    val userId: String,
    val accountNumber: String,
    val productName: String,
    val principalKes: Double,
    val interestKes: Double,
    val processingFeeKes: Double,
    val penaltyKes: Double = 0.0,
    val totalPayableKes: Double,
    val amountRepaidKes: Double = 0.0,
    val outstandingBalanceKes: Double,
    val instalmentAmountKes: Double,
    val interestMethod: String,
    val repaymentFrequency: String,
    val status: String, // ACTIVE, OVERDUE, SETTLED, RESTRUCTURED
    val assignedOfficerId: String? = null,
    val disbursedAt: Long,
    val nextDueDate: Long,
    val maturityDate: Long,
    val settledAt: Long? = null
)

// 7. Repayment Schedules
@Entity(
    tableName = "repayment_schedules",
    foreignKeys = [
        ForeignKey(
            entity = ApprovedLoanEntity::class,
            parentColumns = ["loanId"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("loanId"), Index("userId"), Index("dueDateMillis")]
)
data class RepaymentScheduleEntity(
    @PrimaryKey val scheduleId: String,
    val loanId: String,
    val userId: String,
    val instalmentNumber: Int,
    val dueDateMillis: Long,
    val principalDueKes: Double,
    val interestDueKes: Double,
    val feeDueKes: Double,
    val totalDueKes: Double,
    val amountPaidKes: Double = 0.0,
    val status: String, // UPCOMING, DUE_TODAY, PARTIAL, PAID, OVERDUE
    val paidAt: Long? = null
)

// 8. Loan Transactions
@Entity(
    tableName = "loan_transactions",
    foreignKeys = [
        ForeignKey(
            entity = ApprovedLoanEntity::class,
            parentColumns = ["loanId"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("loanId"), Index("userId"), Index("createdAt")]
)
data class LoanTransactionEntity(
    @PrimaryKey val transactionId: String,
    val loanId: String,
    val userId: String,
    val type: String, // DISBURSEMENT, REPAYMENT, FEE, PENALTY, EARLY_SETTLEMENT, RESTRUCTURE
    val amountKes: Double,
    val balanceAfterKes: Double,
    val reference: String,
    val channel: String, // MPESA_STK, MPESA_PAYBILL, SYSTEM, ADMIN_RECON
    val notes: String,
    val createdAt: Long = System.currentTimeMillis()
)

// 9. M-Pesa Payments
@Entity(
    tableName = "mpesa_payments",
    foreignKeys = [
        ForeignKey(
            entity = ApprovedLoanEntity::class,
            parentColumns = ["loanId"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("loanId"), Index("userId"), Index(value = ["checkoutRequestId"], unique = true)]
)
data class MpesaPaymentEntity(
    @PrimaryKey val paymentId: String,
    val loanId: String,
    val userId: String,
    val phoneNumber: String,
    val amountKes: Double,
    val merchantRequestId: String,
    val checkoutRequestId: String,
    val mpesaReceiptNumber: String? = null,
    val resultCode: Int? = null,
    val resultDesc: String,
    val status: String, // STK_INITIATED, CONFIRMED, FAILED, RECONCILED_MANUAL
    val paymentType: String, // PARTIAL, INSTALMENT, FULL_SETTLEMENT, EARLY_SETTLEMENT, OVERDUE
    val reconciled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val confirmedAt: Long? = null
)

// 10. Interest Calculations
@Entity(
    tableName = "interest_calculations",
    foreignKeys = [
        ForeignKey(
            entity = LoanApplicationEntity::class,
            parentColumns = ["applicationId"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("applicationId")]
)
data class InterestCalculationEntity(
    @PrimaryKey val calculationId: String,
    val applicationId: String,
    val principalKes: Double,
    val annualRatePercent: Double,
    val durationDays: Int,
    val method: String,
    val frequency: String,
    val interestKes: Double,
    val processingFeeKes: Double,
    val totalPayableKes: Double,
    val effectiveAprPercent: Double,
    val createdAt: Long = System.currentTimeMillis()
)

// 11. Notifications
@Entity(
    tableName = "notifications",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["userId"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("userId"), Index(value = ["dedupKey"], unique = true)]
)
data class NotificationEntity(
    @PrimaryKey val notificationId: String,
    val userId: String,
    val loanId: String? = null,
    val category: String,
    val title: String,
    val message: String,
    val channel: String,
    val readStatus: Boolean = false,
    val dedupKey: String,
    val createdAt: Long = System.currentTimeMillis()
)

// 12. SMS Logs
@Entity(
    tableName = "sms_logs",
    indices = [Index("userId"), Index(value = ["dedupKey"], unique = true)]
)
data class SmsLogEntity(
    @PrimaryKey val smsId: String,
    val userId: String,
    val loanId: String? = null,
    val phoneNumber: String,
    val templateKey: String,
    val messageBody: String,
    val status: String, // SENT, DELIVERED, FAILED, RETRY_PENDING
    val retryCount: Int = 0,
    val dedupKey: String,
    val createdAt: Long = System.currentTimeMillis()
)

// 13. Email Logs
@Entity(
    tableName = "email_logs",
    indices = [Index("userId"), Index(value = ["dedupKey"], unique = true)]
)
data class EmailLogEntity(
    @PrimaryKey val emailId: String,
    val userId: String,
    val loanId: String? = null,
    val emailAddress: String,
    val subject: String,
    val body: String,
    val status: String, // SENT, FAILED, RETRY_PENDING
    val retryCount: Int = 0,
    val dedupKey: String,
    val createdAt: Long = System.currentTimeMillis()
)

// 14. Overdue Accounts
@Entity(
    tableName = "overdue_accounts",
    foreignKeys = [
        ForeignKey(
            entity = ApprovedLoanEntity::class,
            parentColumns = ["loanId"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["loanId"], unique = true), Index("userId"), Index("assignedOfficerId")]
)
data class OverdueAccountEntity(
    @PrimaryKey val overdueId: String,
    val loanId: String,
    val userId: String,
    val assignedOfficerId: String? = null,
    val daysPastDue: Int,
    val overdueAmountKes: Double,
    val escalationStage: String,
    val promiseToPayDate: Long? = null,
    val promiseAmountKes: Double? = null,
    val arrangementNotes: String = "",
    val lastContactedAt: Long? = null,
    val recoveryStatus: String = "OPEN", // OPEN, PROMISE_RECORDED, ARRANGEMENT_ACTIVE, RESOLVED
    val updatedAt: Long = System.currentTimeMillis()
)

// 15. Loan Officers
@Entity(
    tableName = "loan_officers",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["userId"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"], unique = true)]
)
data class LoanOfficerEntity(
    @PrimaryKey val officerId: String,
    val userId: String,
    val employeeCode: String,
    val branchName: String,
    val assignedCustomersCount: Int = 0,
    val recoveredAmountKes: Double = 0.0,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

// 16. Support Tickets
@Entity(
    tableName = "support_tickets",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["userId"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("userId"), Index("status")]
)
data class SupportTicketEntity(
    @PrimaryKey val ticketId: String,
    val userId: String,
    val category: String,
    val subject: String,
    val description: String,
    val status: String = "OPEN", // OPEN, IN_PROGRESS, RESOLVED
    val adminResponse: String? = null,
    val respondedBy: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// 17. Audit Logs
@Entity(
    tableName = "audit_logs",
    indices = [Index("actorUserId"), Index("createdAt")]
)
data class AuditLogEntity(
    @PrimaryKey val auditId: String,
    val actorUserId: String,
    val actorRole: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val details: String,
    val createdAt: Long = System.currentTimeMillis()
)

// 18. System Settings
@Entity(tableName = "system_settings")
data class SystemSettingsEntity(
    @PrimaryKey val settingsId: String = "GLOBAL",
    val appName: String = "KopaSwift",
    val paybillNumber: String = "174379",
    val autoApprovalEnabled: Boolean = true,
    val autoApproveMinScore: Int = 640,
    val autoApproveMaxAmountKes: Double = 50000.0,
    val maxDebtToIncomeRatio: Double = 0.45,
    val remindersEnabled: Boolean = true,
    val reminderScheduleDays: String = "-7,-3,-1,0,1,3,7,14",
    val defaultInterestMethod: String = "REDUCING_BALANCE",
    val earlySettlementDiscountPercent: Double = 20.0,
    val sessionTimeoutMinutes: Int = 30,
    val fraudVelocityThreshold: Int = 3,
    val updatedAt: Long = System.currentTimeMillis()
)
