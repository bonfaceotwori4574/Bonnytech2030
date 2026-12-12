package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.*
import com.example.data.local.entity.*
import com.example.security.PasswordHasher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        UserEntity::class,
        CustomerProfileEntity::class,
        IdentityVerificationEntity::class,
        LoanProductEntity::class,
        LoanApplicationEntity::class,
        ApprovedLoanEntity::class,
        RepaymentScheduleEntity::class,
        LoanTransactionEntity::class,
        MpesaPaymentEntity::class,
        InterestCalculationEntity::class,
        NotificationEntity::class,
        SmsLogEntity::class,
        EmailLogEntity::class,
        OverdueAccountEntity::class,
        LoanOfficerEntity::class,
        SupportTicketEntity::class,
        AuditLogEntity::class,
        SystemSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KopaSwiftDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun customerProfileDao(): CustomerProfileDao
    abstract fun identityVerificationDao(): IdentityVerificationDao
    abstract fun loanProductDao(): LoanProductDao
    abstract fun loanApplicationDao(): LoanApplicationDao
    abstract fun approvedLoanDao(): ApprovedLoanDao
    abstract fun repaymentScheduleDao(): RepaymentScheduleDao
    abstract fun loanTransactionDao(): LoanTransactionDao
    abstract fun mpesaPaymentDao(): MpesaPaymentDao
    abstract fun interestCalculationDao(): InterestCalculationDao
    abstract fun notificationDao(): NotificationDao
    abstract fun smsLogDao(): SmsLogDao
    abstract fun emailLogDao(): EmailLogDao
    abstract fun overdueAccountDao(): OverdueAccountDao
    abstract fun loanOfficerDao(): LoanOfficerDao
    abstract fun supportTicketDao(): SupportTicketDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun systemSettingsDao(): SystemSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: KopaSwiftDatabase? = null

        fun getInstance(context: Context): KopaSwiftDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KopaSwiftDatabase::class.java,
                    "kopaswift_ledger.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { db ->
                        INSTANCE = db
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialDataIfEmpty(db)
                        }
                    }
            }
        }

        suspend fun seedInitialDataIfEmpty(db: KopaSwiftDatabase) {
            val existingSettings = db.systemSettingsDao().getSettings()
            if (existingSettings != null) return

            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L

            db.systemSettingsDao().upsertSettings(
                SystemSettingsEntity(
                    settingsId = "GLOBAL",
                    appName = "KopaSwift",
                    paybillNumber = "174379",
                    autoApprovalEnabled = true,
                    autoApproveMinScore = 640,
                    autoApproveMaxAmountKes = 50000.0,
                    maxDebtToIncomeRatio = 0.45,
                    remindersEnabled = true,
                    reminderScheduleDays = "-7,-3,-1,0,1,3,7,14",
                    defaultInterestMethod = "REDUCING_BALANCE",
                    earlySettlementDiscountPercent = 20.0,
                    sessionTimeoutMinutes = 30,
                    fraudVelocityThreshold = 3,
                    updatedAt = now
                )
            )

            // Seed 5 Loan Products
            val products = listOf(
                LoanProductEntity(
                    productId = "prod_emergency",
                    name = "Emergency Loan",
                    description = "Instant mobile credit for urgent medical, family, or utility needs with rapid approval.",
                    minAmountKes = 1000.0,
                    maxAmountKes = 30000.0,
                    minDurationDays = 7,
                    maxDurationDays = 60,
                    annualInterestRatePercent = 18.0,
                    processingFeePercent = 3.0,
                    interestMethod = "FLAT_RATE",
                    allowedFrequencies = "WEEKLY,MONTHLY",
                    minCreditScore = 580,
                    minMonthlyIncomeKes = 12000.0,
                    latePenaltyPercentPerDay = 0.5,
                    active = true,
                    createdAt = now - 60 * dayMs
                ),
                LoanProductEntity(
                    productId = "prod_personal",
                    name = "Personal Loan",
                    description = "Flexible multi-month personal financing using transparent reducing-balance amortization.",
                    minAmountKes = 5000.0,
                    maxAmountKes = 150000.0,
                    minDurationDays = 30,
                    maxDurationDays = 360,
                    annualInterestRatePercent = 15.0,
                    processingFeePercent = 2.5,
                    interestMethod = "REDUCING_BALANCE",
                    allowedFrequencies = "BIWEEKLY,MONTHLY",
                    minCreditScore = 620,
                    minMonthlyIncomeKes = 25000.0,
                    latePenaltyPercentPerDay = 0.4,
                    active = true,
                    createdAt = now - 60 * dayMs
                ),
                LoanProductEntity(
                    productId = "prod_business",
                    name = "Business Loan",
                    description = "Working capital & inventory expansion for Kenyan SMEs and registered sole proprietors.",
                    minAmountKes = 10000.0,
                    maxAmountKes = 500000.0,
                    minDurationDays = 30,
                    maxDurationDays = 365,
                    annualInterestRatePercent = 14.0,
                    processingFeePercent = 2.0,
                    interestMethod = "REDUCING_BALANCE",
                    allowedFrequencies = "WEEKLY,BIWEEKLY,MONTHLY",
                    minCreditScore = 650,
                    minMonthlyIncomeKes = 45000.0,
                    latePenaltyPercentPerDay = 0.35,
                    active = true,
                    createdAt = now - 60 * dayMs
                ),
                LoanProductEntity(
                    productId = "prod_salary",
                    name = "Salary Advance",
                    description = "Bridge end-of-month expenses with low-fee salary-backed short credit.",
                    minAmountKes = 2000.0,
                    maxAmountKes = 80000.0,
                    minDurationDays = 14,
                    maxDurationDays = 30,
                    annualInterestRatePercent = 12.0,
                    processingFeePercent = 2.0,
                    interestMethod = "FLAT_RATE",
                    allowedFrequencies = "MONTHLY",
                    minCreditScore = 600,
                    minMonthlyIncomeKes = 20000.0,
                    latePenaltyPercentPerDay = 0.5,
                    active = true,
                    createdAt = now - 60 * dayMs
                ),
                LoanProductEntity(
                    productId = "prod_short_term",
                    name = "Short-Term Loan",
                    description = "7 to 45 day agile micro-facility with zero early-settlement penalties.",
                    minAmountKes = 1500.0,
                    maxAmountKes = 40000.0,
                    minDurationDays = 7,
                    maxDurationDays = 45,
                    annualInterestRatePercent = 16.0,
                    processingFeePercent = 2.5,
                    interestMethod = "FLAT_RATE",
                    allowedFrequencies = "WEEKLY,BIWEEKLY",
                    minCreditScore = 590,
                    minMonthlyIncomeKes = 15000.0,
                    latePenaltyPercentPerDay = 0.5,
                    active = true,
                    createdAt = now - 60 * dayMs
                )
            )
            db.loanProductDao().insertAllIgnore(products)

            // Seed Staff & Sample Customers
            val salt = PasswordHasher.generateSalt()
            val sampleHash = PasswordHasher.hashPassword("KopaSwift#2026", salt)

            val staffUsers = listOf(
                UserEntity(
                    userId = "super_admin_seed",
                    fullName = "Bonface Otwori (Super Admin)",
                    email = "bonfaceotwori1999@gmail.com",
                    phone = "254700100200",
                    nationalId = "30000001",
                    passwordHash = sampleHash,
                    passwordSalt = salt,
                    role = "SUPER_ADMIN",
                    accountStatus = "ACTIVE",
                    createdAt = now - 90 * dayMs
                ),
                UserEntity(
                    userId = "officer_wambui",
                    fullName = "Grace Wambui",
                    email = "grace.wambui@kopaswift.co.ke",
                    phone = "254711223344",
                    nationalId = "29456112",
                    passwordHash = sampleHash,
                    passwordSalt = salt,
                    role = "LOAN_OFFICER",
                    accountStatus = "ACTIVE",
                    createdAt = now - 80 * dayMs
                ),
                UserEntity(
                    userId = "cust_kamau",
                    fullName = "Daniel Kamau Njoroge",
                    email = "daniel.kamau@example.co.ke",
                    phone = "254722445566",
                    nationalId = "31884512",
                    passwordHash = sampleHash,
                    passwordSalt = salt,
                    role = "CUSTOMER",
                    accountStatus = "ACTIVE",
                    createdAt = now - 45 * dayMs
                ),
                UserEntity(
                    userId = "cust_akinyi",
                    fullName = "Faith Akinyi Otieno",
                    email = "faith.akinyi@example.co.ke",
                    phone = "254733556677",
                    nationalId = "34219876",
                    passwordHash = sampleHash,
                    passwordSalt = salt,
                    role = "CUSTOMER",
                    accountStatus = "ACTIVE",
                    createdAt = now - 35 * dayMs
                ),
                UserEntity(
                    userId = "cust_kiprop",
                    fullName = "Brian Kiprop Too",
                    email = "brian.kiprop@example.co.ke",
                    phone = "254744667788",
                    nationalId = "35112098",
                    passwordHash = sampleHash,
                    passwordSalt = salt,
                    role = "CUSTOMER",
                    accountStatus = "ACTIVE",
                    createdAt = now - 25 * dayMs
                )
            )
            staffUsers.forEach { db.userDao().upsertUser(it) }

            db.loanOfficerDao().upsertOfficer(
                LoanOfficerEntity(
                    officerId = "off_1",
                    userId = "officer_wambui",
                    employeeCode = "KS-LO-014",
                    branchName = "Nairobi CBD HQ",
                    assignedCustomersCount = 3,
                    recoveredAmountKes = 128500.0,
                    active = true,
                    createdAt = now - 80 * dayMs
                )
            )

            val profiles = listOf(
                CustomerProfileEntity(
                    customerId = "prof_kamau",
                    userId = "cust_kamau",
                    residentialAddress = "Kilimani, Ring Road, Nairobi",
                    employmentStatus = "EMPLOYED",
                    employerOrBusinessName = "East African Logistics Ltd",
                    monthlyIncomeKes = 92000.0,
                    existingObligationsKes = 15000.0,
                    nextOfKinName = "Lucy Njeri Kamau",
                    nextOfKinPhone = "254722111222",
                    nextOfKinRelationship = "Spouse",
                    creditScore = 735,
                    loanLimitKes = 120000.0,
                    loyaltyPoints = 420,
                    referralCode = "KOPA-DK73",
                    branchCode = "NBI-HQ",
                    repeatBorrowerTier = "GOLD",
                    updatedAt = now - 2 * dayMs
                ),
                CustomerProfileEntity(
                    customerId = "prof_akinyi",
                    userId = "cust_akinyi",
                    residentialAddress = "Milimani Estate, Kisumu",
                    employmentStatus = "BUSINESS_OWNER",
                    employerOrBusinessName = "Akinyi Fresh Mart",
                    monthlyIncomeKes = 64000.0,
                    existingObligationsKes = 8000.0,
                    nextOfKinName = "Peter Omondi Otieno",
                    nextOfKinPhone = "254733999000",
                    nextOfKinRelationship = "Brother",
                    creditScore = 665,
                    loanLimitKes = 65000.0,
                    loyaltyPoints = 190,
                    referralCode = "KOPA-FA66",
                    branchCode = "KSM-02",
                    repeatBorrowerTier = "SILVER",
                    updatedAt = now - 5 * dayMs
                ),
                CustomerProfileEntity(
                    customerId = "prof_kiprop",
                    userId = "cust_kiprop",
                    residentialAddress = "Nyali, Mombasa",
                    employmentStatus = "SELF_EMPLOYED",
                    employerOrBusinessName = "Coastal Auto Spares",
                    monthlyIncomeKes = 38000.0,
                    existingObligationsKes = 12000.0,
                    nextOfKinName = "Sarah Chebet Too",
                    nextOfKinPhone = "254744888111",
                    nextOfKinRelationship = "Mother",
                    creditScore = 595,
                    loanLimitKes = 30000.0,
                    loyaltyPoints = 60,
                    referralCode = "KOPA-BK59",
                    branchCode = "MSA-01",
                    repeatBorrowerTier = "BRONZE",
                    updatedAt = now - 1 * dayMs
                )
            )
            profiles.forEach { db.customerProfileDao().upsertProfile(it) }

            listOf("cust_kamau" to "31884512", "cust_akinyi" to "34219876", "cust_kiprop" to "35112098")
                .forEachIndexed { idx, (uid, nid) ->
                    db.identityVerificationDao().upsertVerification(
                        IdentityVerificationEntity(
                            verificationId = "kyc_$uid",
                            userId = uid,
                            nationalIdNumber = nid,
                            phoneVerified = true,
                            kycStatus = if (idx < 2) "VERIFIED" else "PENDING",
                            verifiedBy = if (idx < 2) "officer_wambui" else null,
                            verifiedAt = if (idx < 2) now - 20 * dayMs else null
                        )
                    )
                }

            // Sample Loan Applications
            val app1 = LoanApplicationEntity(
                applicationId = "app_seed_1",
                userId = "cust_kamau",
                productId = "prod_personal",
                productName = "Personal Loan",
                requestedAmountKes = 45000.0,
                approvedAmountKes = 45000.0,
                durationDays = 90,
                repaymentFrequency = "MONTHLY",
                interestMethod = "REDUCING_BALANCE",
                purpose = "Home solar backup installation",
                employmentStatus = "EMPLOYED",
                monthlyIncomeKes = 92000.0,
                existingObligationsKes = 15000.0,
                calculatedInterestKes = 1130.0,
                calculatedFeeKes = 1125.0,
                calculatedTotalRepayableKes = 47255.0,
                calculatedInstalmentKes = 15752.0,
                instalmentCount = 3,
                assessmentScore = 735,
                riskTier = "LOW",
                status = "DISBURSED",
                decisionType = "AUTO",
                decisionReason = "Auto-approved: Verified KYC, strong score (735), healthy 18% DTI.",
                reviewedBy = "SYSTEM_ENGINE",
                agreementAccepted = true,
                createdAt = now - 28 * dayMs,
                updatedAt = now - 28 * dayMs
            )
            val app2 = LoanApplicationEntity(
                applicationId = "app_seed_2",
                userId = "cust_akinyi",
                productId = "prod_business",
                productName = "Business Loan",
                requestedAmountKes = 35000.0,
                approvedAmountKes = 35000.0,
                durationDays = 60,
                repaymentFrequency = "MONTHLY",
                interestMethod = "REDUCING_BALANCE",
                purpose = "Supermarket cold-chain stock",
                employmentStatus = "BUSINESS_OWNER",
                monthlyIncomeKes = 64000.0,
                existingObligationsKes = 8000.0,
                calculatedInterestKes = 615.0,
                calculatedFeeKes = 700.0,
                calculatedTotalRepayableKes = 36315.0,
                calculatedInstalmentKes = 18158.0,
                instalmentCount = 2,
                assessmentScore = 665,
                riskTier = "LOW",
                status = "DISBURSED",
                decisionType = "AUTO",
                decisionReason = "Auto-approved: Verified business profile & strong affordability.",
                reviewedBy = "SYSTEM_ENGINE",
                agreementAccepted = true,
                createdAt = now - 38 * dayMs,
                updatedAt = now - 38 * dayMs
            )
            val app3 = LoanApplicationEntity(
                applicationId = "app_seed_3",
                userId = "cust_kiprop",
                productId = "prod_emergency",
                productName = "Emergency Loan",
                requestedAmountKes = 18000.0,
                approvedAmountKes = null,
                durationDays = 30,
                repaymentFrequency = "WEEKLY",
                interestMethod = "FLAT_RATE",
                purpose = "Workshop equipment repair",
                employmentStatus = "SELF_EMPLOYED",
                monthlyIncomeKes = 38000.0,
                existingObligationsKes = 12000.0,
                calculatedInterestKes = 266.0,
                calculatedFeeKes = 540.0,
                calculatedTotalRepayableKes = 18806.0,
                calculatedInstalmentKes = 4702.0,
                instalmentCount = 4,
                assessmentScore = 595,
                riskTier = "MEDIUM",
                status = "UNDER_REVIEW",
                decisionType = "PENDING",
                decisionReason = "Flagged for officer review: KYC verification pending.",
                reviewedBy = null,
                agreementAccepted = true,
                createdAt = now - 1 * dayMs,
                updatedAt = now - 1 * dayMs
            )
            listOf(app1, app2, app3).forEach { db.loanApplicationDao().upsertApplication(it) }

            // Active Loan (Kamau - due in 2 days)
            val loan1 = ApprovedLoanEntity(
                loanId = "loan_seed_1",
                applicationId = "app_seed_1",
                userId = "cust_kamau",
                accountNumber = "KS-104521",
                productName = "Personal Loan",
                principalKes = 45000.0,
                interestKes = 1130.0,
                processingFeeKes = 1125.0,
                penaltyKes = 0.0,
                totalPayableKes = 47255.0,
                amountRepaidKes = 15752.0,
                outstandingBalanceKes = 31503.0,
                instalmentAmountKes = 15752.0,
                interestMethod = "REDUCING_BALANCE",
                repaymentFrequency = "MONTHLY",
                status = "ACTIVE",
                assignedOfficerId = "officer_wambui",
                disbursedAt = now - 28 * dayMs,
                nextDueDate = now + 2 * dayMs,
                maturityDate = now + 62 * dayMs
            )
            // Overdue Loan (Akinyi - 5 days overdue)
            val loan2 = ApprovedLoanEntity(
                loanId = "loan_seed_2",
                applicationId = "app_seed_2",
                userId = "cust_akinyi",
                accountNumber = "KS-103892",
                productName = "Business Loan",
                principalKes = 35000.0,
                interestKes = 615.0,
                processingFeeKes = 700.0,
                penaltyKes = 320.0,
                totalPayableKes = 36635.0,
                amountRepaidKes = 18158.0,
                outstandingBalanceKes = 18477.0,
                instalmentAmountKes = 18477.0,
                interestMethod = "REDUCING_BALANCE",
                repaymentFrequency = "MONTHLY",
                status = "OVERDUE",
                assignedOfficerId = "officer_wambui",
                disbursedAt = now - 38 * dayMs,
                nextDueDate = now - 5 * dayMs,
                maturityDate = now + 22 * dayMs
            )
            db.approvedLoanDao().upsertLoan(loan1)
            db.approvedLoanDao().upsertLoan(loan2)

            db.repaymentScheduleDao().upsertSchedules(
                listOf(
                    RepaymentScheduleEntity("sch_1_1", "loan_seed_1", "cust_kamau", 1, now - 1 * dayMs, 15000.0, 377.0, 375.0, 15752.0, 15752.0, "PAID", now - 2 * dayMs),
                    RepaymentScheduleEntity("sch_1_2", "loan_seed_1", "cust_kamau", 2, now + 2 * dayMs, 15000.0, 377.0, 375.0, 15752.0, 0.0, "UPCOMING", null),
                    RepaymentScheduleEntity("sch_1_3", "loan_seed_1", "cust_kamau", 3, now + 32 * dayMs, 15000.0, 376.0, 375.0, 15751.0, 0.0, "UPCOMING", null),
                    RepaymentScheduleEntity("sch_2_1", "loan_seed_2", "cust_akinyi", 1, now - 8 * dayMs, 17500.0, 308.0, 350.0, 18158.0, 18158.0, "PAID", now - 9 * dayMs),
                    RepaymentScheduleEntity("sch_2_2", "loan_seed_2", "cust_akinyi", 2, now - 5 * dayMs, 17500.0, 307.0, 350.0, 18157.0, 0.0, "OVERDUE", null)
                )
            )

            db.overdueAccountDao().upsertOverdue(
                OverdueAccountEntity(
                    overdueId = "ov_seed_2",
                    loanId = "loan_seed_2",
                    userId = "cust_akinyi",
                    assignedOfficerId = "officer_wambui",
                    daysPastDue = 5,
                    overdueAmountKes = 18477.0,
                    escalationStage = "DAY_3_FOLLOWUP",
                    arrangementNotes = "Customer contacted via SMS & phone; promised partial settlement this week.",
                    lastContactedAt = now - 1 * dayMs,
                    recoveryStatus = "OPEN",
                    updatedAt = now - 1 * dayMs
                )
            )

            db.mpesaPaymentDao().upsertPayment(
                MpesaPaymentEntity(
                    paymentId = "mpesa_seed_1",
                    loanId = "loan_seed_1",
                    userId = "cust_kamau",
                    phoneNumber = "254722445566",
                    amountKes = 15752.0,
                    merchantRequestId = "MR-90812",
                    checkoutRequestId = "ws_CO_SEED_104521",
                    mpesaReceiptNumber = "UAS7P92KLM",
                    resultCode = 0,
                    resultDesc = "The service request is processed successfully.",
                    status = "CONFIRMED",
                    paymentType = "INSTALMENT",
                    reconciled = true,
                    createdAt = now - 2 * dayMs,
                    confirmedAt = now - 2 * dayMs
                )
            )
            db.mpesaPaymentDao().upsertPayment(
                MpesaPaymentEntity(
                    paymentId = "mpesa_seed_2",
                    loanId = "loan_seed_2",
                    userId = "cust_akinyi",
                    phoneNumber = "254733556677",
                    amountKes = 18158.0,
                    merchantRequestId = "MR-90510",
                    checkoutRequestId = "ws_CO_SEED_103892",
                    mpesaReceiptNumber = "UAR2M48XQP",
                    resultCode = 0,
                    resultDesc = "The service request is processed successfully.",
                    status = "CONFIRMED",
                    paymentType = "INSTALMENT",
                    reconciled = true,
                    createdAt = now - 9 * dayMs,
                    confirmedAt = now - 9 * dayMs
                )
            )

            db.loanTransactionDao().insertTransaction(
                LoanTransactionEntity("tx_1", "loan_seed_1", "cust_kamau", "DISBURSEMENT", 45000.0, 47255.0, "KS-DISB-104521", "SYSTEM", "Loan disbursed to M-Pesa 254722445566", now - 28 * dayMs)
            )
            db.loanTransactionDao().insertTransaction(
                LoanTransactionEntity("tx_2", "loan_seed_1", "cust_kamau", "REPAYMENT", 15752.0, 31503.0, "UAS7P92KLM", "MPESA_STK", "Instalment #1 confirmed via M-Pesa", now - 2 * dayMs)
            )
            db.loanTransactionDao().insertTransaction(
                LoanTransactionEntity("tx_3", "loan_seed_2", "cust_akinyi", "DISBURSEMENT", 35000.0, 36315.0, "KS-DISB-103892", "SYSTEM", "Loan disbursed to M-Pesa 254733556677", now - 38 * dayMs)
            )
            db.loanTransactionDao().insertTransaction(
                LoanTransactionEntity("tx_4", "loan_seed_2", "cust_akinyi", "REPAYMENT", 18158.0, 18157.0, "UAR2M48XQP", "MPESA_STK", "Instalment #1 confirmed via M-Pesa", now - 9 * dayMs)
            )

            db.supportTicketDao().upsertTicket(
                SupportTicketEntity(
                    ticketId = "tkt_seed_1",
                    userId = "cust_akinyi",
                    category = "LOAN_RESTRUCTURE",
                    subject = "Request 7-day extension on second instalment",
                    description = "Kindly grant a 7-day grace window while awaiting wholesale stock settlement.",
                    status = "IN_PROGRESS",
                    adminResponse = "Loan Officer Grace Wambui is reviewing your flexible arrangement request.",
                    respondedBy = "officer_wambui",
                    createdAt = now - 2 * dayMs,
                    updatedAt = now - 1 * dayMs
                )
            )

            db.auditLogDao().insertAuditLog(
                AuditLogEntity(
                    auditId = "aud_seed_1",
                    actorUserId = "SYSTEM",
                    actorRole = "SYSTEM",
                    action = "PLATFORM_SEED_INITIALIZED",
                    entityType = "SYSTEM_SETTINGS",
                    entityId = "GLOBAL",
                    details = "Initialized KopaSwift 18-table relational ledger and default Kenyan lending products.",
                    createdAt = now - 30 * dayMs
                )
            )
        }
    }
}
