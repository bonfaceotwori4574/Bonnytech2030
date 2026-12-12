package com.example.data.repository

import android.content.Context
import com.example.BuildConfig
import com.example.data.local.KopaSwiftDatabase
import com.example.data.local.entity.*
import com.example.data.remote.*
import com.example.domain.*
import com.example.security.PasswordHasher
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.max

class LoanPlatformRepository(
    private val context: Context,
    private val db: KopaSwiftDatabase,
    private val firestoreSync: FirestoreSyncRepository
) {
    companion object {
        const val BOOTSTRAP_SUPER_ADMIN_EMAIL = "bonfaceotwori1999@gmail.com"
    }

    // Reactive streams
    val allUsers: Flow<List<UserEntity>> = db.userDao().observeAllUsers()
    val allProfiles: Flow<List<CustomerProfileEntity>> = db.customerProfileDao().observeAllProfiles()
    val allVerifications: Flow<List<IdentityVerificationEntity>> = db.identityVerificationDao().observeAllVerifications()
    val allProducts: Flow<List<LoanProductEntity>> = db.loanProductDao().observeAllProducts()
    val activeProducts: Flow<List<LoanProductEntity>> = db.loanProductDao().observeActiveProducts()
    val allApplications: Flow<List<LoanApplicationEntity>> = db.loanApplicationDao().observeAllApplications()
    val allLoans: Flow<List<ApprovedLoanEntity>> = db.approvedLoanDao().observeAllLoans()
    val allTransactions: Flow<List<LoanTransactionEntity>> = db.loanTransactionDao().observeAllTransactions()
    val allPayments: Flow<List<MpesaPaymentEntity>> = db.mpesaPaymentDao().observeAllPayments()
    val allNotifications: Flow<List<NotificationEntity>> = db.notificationDao().observeAllNotifications()
    val allSmsLogs: Flow<List<SmsLogEntity>> = db.smsLogDao().observeAllSmsLogs()
    val allEmailLogs: Flow<List<EmailLogEntity>> = db.emailLogDao().observeAllEmailLogs()
    val allOverdueAccounts: Flow<List<OverdueAccountEntity>> = db.overdueAccountDao().observeAllOverdue()
    val allOfficers: Flow<List<LoanOfficerEntity>> = db.loanOfficerDao().observeAllOfficers()
    val allTickets: Flow<List<SupportTicketEntity>> = db.supportTicketDao().observeAllTickets()
    val auditLogs: Flow<List<AuditLogEntity>> = db.auditLogDao().observeRecentAuditLogs()
    val systemSettings: Flow<SystemSettingsEntity?> = db.systemSettingsDao().observeSettings()

    fun observeUser(userId: String) = db.userDao().observeUser(userId)
    fun observeProfile(userId: String) = db.customerProfileDao().observeProfile(userId)
    fun observeVerification(userId: String) = db.identityVerificationDao().observeVerification(userId)
    fun observeUserApplications(userId: String) = db.loanApplicationDao().observeUserApplications(userId)
    fun observeUserLoans(userId: String) = db.approvedLoanDao().observeUserLoans(userId)
    fun observeUserTransactions(userId: String) = db.loanTransactionDao().observeUserTransactions(userId)
    fun observeUserPayments(userId: String) = db.mpesaPaymentDao().observeUserPayments(userId)
    fun observeUserNotifications(userId: String) = db.notificationDao().observeUserNotifications(userId)
    fun observeUserTickets(userId: String) = db.supportTicketDao().observeUserTickets(userId)
    fun observeLoanSchedules(loanId: String) = db.repaymentScheduleDao().observeSchedulesForLoan(loanId)
    fun observeUserSchedules(userId: String) = db.repaymentScheduleDao().observeUserSchedules(userId)
    fun observeOfficerLoans(officerId: String) = db.approvedLoanDao().observeOfficerLoans(officerId)
    fun observeOfficerOverdue(officerId: String) = db.overdueAccountDao().observeOfficerOverdue(officerId)

    suspend fun ensureSignedInUserInitialized(
        uid: String,
        email: String,
        displayName: String?
    ): UserEntity {
        val existing = db.userDao().getUserById(uid)
        val isSuperAdmin = email.equals(BOOTSTRAP_SUPER_ADMIN_EMAIL, ignoreCase = true)
        if (existing != null) {
            val updated = existing.copy(
                lastLoginAt = System.currentTimeMillis(),
                sessionExpiresAt = System.currentTimeMillis() + 30 * 60_000L,
                role = if (isSuperAdmin) "SUPER_ADMIN" else existing.role
            )
            db.userDao().upsertUser(updated)
            return updated
        }

        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword(UUID.randomUUID().toString(), salt)
        val role = if (isSuperAdmin) "SUPER_ADMIN" else "CUSTOMER"
        val user = UserEntity(
            userId = uid,
            fullName = displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@"),
            email = email,
            phone = "254700000000",
            nationalId = "PENDING",
            passwordHash = hash,
            passwordSalt = salt,
            role = role,
            accountStatus = "ACTIVE"
        )
        db.userDao().upsertUser(user)
        db.auditLogDao().insertAuditLog(
            AuditLogEntity(
                auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                actorUserId = uid,
                actorRole = role,
                action = "USER_GOOGLE_SIGN_IN",
                entityType = "USER",
                entityId = uid,
                details = "Authenticated via Google Credential Manager ($email)"
            )
        )
        firestoreSync.upsertUserAccount(
            FsUserAccount(
                userId = uid,
                fullName = user.fullName,
                email = user.email,
                phone = user.phone,
                nationalId = user.nationalId,
                role = "CUSTOMER",
                accountStatus = "ACTIVE"
            )
        )
        return user
    }

    suspend fun sendPhoneOtp(userId: String, phone: String): Result<String> {
        return try {
            val normalized = DarajaClient.normalizeKenyanPhone(phone)
            require(normalized.length >= 10) { "Enter a valid Kenyan phone number (e.g., 0712345678)." }
            val otp = PasswordHasher.generateOtpCode()
            val otpHash = PasswordHasher.hashOtp(otp, normalized)
            val existingKyc = db.identityVerificationDao().getByUserId(userId)
            val user = db.userDao().getUserById(userId)
            db.identityVerificationDao().upsertVerification(
                IdentityVerificationEntity(
                    verificationId = existingKyc?.verificationId ?: "kyc_$userId",
                    userId = userId,
                    nationalIdNumber = existingKyc?.nationalIdNumber ?: (user?.nationalId ?: ""),
                    idFrontUri = existingKyc?.idFrontUri,
                    idBackUri = existingKyc?.idBackUri,
                    selfieUri = existingKyc?.selfieUri,
                    phoneVerified = false,
                    otpLastCodeHash = otpHash,
                    otpExpiresAt = System.currentTimeMillis() + 5 * 60_000L,
                    kycStatus = existingKyc?.kycStatus ?: "PENDING"
                )
            )
            db.smsLogDao().insertIgnore(
                SmsLogEntity(
                    smsId = "sms_otp_${UUID.randomUUID().toString().take(10)}",
                    userId = userId,
                    phoneNumber = normalized,
                    templateKey = "OTP",
                    messageBody = "Your KopaSwift verification code is $otp. Valid for 5 minutes.",
                    status = "DELIVERED",
                    dedupKey = "otp_${userId}_${System.currentTimeMillis()}"
                )
            )
            Result.success(otp)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyPhoneOtp(userId: String, phone: String, code: String): Result<Unit> {
        return try {
            val normalized = DarajaClient.normalizeKenyanPhone(phone)
            val kyc = db.identityVerificationDao().getByUserId(userId)
                ?: error("Request an OTP code first.")
            if (System.currentTimeMillis() > kyc.otpExpiresAt) {
                error("OTP code expired. Please request a new code.")
            }
            val candidateHash = PasswordHasher.hashOtp(code.trim(), normalized)
            if (candidateHash != kyc.otpLastCodeHash) {
                error("Invalid OTP code. Please check and try again.")
            }
            db.identityVerificationDao().upsertVerification(
                kyc.copy(phoneVerified = true)
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveCustomerKycAndProfile(
        userId: String,
        fullName: String,
        phone: String,
        nationalId: String,
        securityPinOrPassword: String?,
        residentialAddress: String,
        employmentStatus: String,
        employerOrBusinessName: String,
        monthlyIncomeKes: Double,
        existingObligationsKes: Double,
        nextOfKinName: String,
        nextOfKinPhone: String,
        nextOfKinRelationship: String,
        idFrontUri: String?,
        idBackUri: String?,
        profilePhotoUri: String?,
        referredByCode: String?,
        markPhoneVerified: Boolean
    ): Result<Unit> {
        return try {
            require(fullName.trim().length >= 2) { "Enter your full legal name." }
            require(nationalId.trim().length >= 5) { "Enter a valid National ID number." }
            val normPhone = DarajaClient.normalizeKenyanPhone(phone)
            require(normPhone.length >= 10) { "Enter a valid Kenyan mobile number." }

            val existingUser = db.userDao().getUserById(userId)
                ?: error("User record missing.")
            val salt = if (!securityPinOrPassword.isNullOrBlank()) PasswordHasher.generateSalt() else existingUser.passwordSalt
            val hash = if (!securityPinOrPassword.isNullOrBlank()) {
                PasswordHasher.hashPassword(securityPinOrPassword, salt)
            } else {
                existingUser.passwordHash
            }

            val updatedUser = existingUser.copy(
                fullName = fullName.trim(),
                phone = normPhone,
                nationalId = nationalId.trim(),
                passwordHash = hash,
                passwordSalt = salt
            )
            db.userDao().upsertUser(updatedUser)

            val existingProfile = db.customerProfileDao().getProfileByUserId(userId)
            val initialLimit = max(15000.0, minOf(150000.0, monthlyIncomeKes * 0.8))
            val initialScore = when {
                monthlyIncomeKes >= 70000.0 && !idFrontUri.isNullOrBlank() -> 700
                monthlyIncomeKes >= 30000.0 -> 660
                else -> 620
            }
            val bonusPoints = if (!referredByCode.isNullOrBlank()) 100 else 50
            val refCode = existingProfile?.referralCode ?: "KOPA-${userId.take(6).uppercase()}"

            val profile = CustomerProfileEntity(
                customerId = existingProfile?.customerId ?: "prof_$userId",
                userId = userId,
                residentialAddress = residentialAddress.trim(),
                employmentStatus = employmentStatus,
                employerOrBusinessName = employerOrBusinessName.trim(),
                monthlyIncomeKes = monthlyIncomeKes,
                existingObligationsKes = existingObligationsKes,
                nextOfKinName = nextOfKinName.trim(),
                nextOfKinPhone = DarajaClient.normalizeKenyanPhone(nextOfKinPhone),
                nextOfKinRelationship = nextOfKinRelationship.trim(),
                creditScore = existingProfile?.creditScore ?: initialScore,
                loanLimitKes = existingProfile?.loanLimitKes ?: initialLimit,
                loyaltyPoints = existingProfile?.loyaltyPoints ?: bonusPoints,
                referralCode = refCode,
                referredByCode = referredByCode?.trim()?.takeIf { it.isNotBlank() },
                profilePhotoUri = profilePhotoUri ?: existingProfile?.profilePhotoUri,
                updatedAt = System.currentTimeMillis()
            )
            db.customerProfileDao().upsertProfile(profile)

            val existingKyc = db.identityVerificationDao().getByUserId(userId)
            val autoKycVerified = !idFrontUri.isNullOrBlank() && markPhoneVerified
            val kycStatus = existingKyc?.kycStatus?.takeIf { it == "VERIFIED" }
                ?: if (autoKycVerified) "VERIFIED" else "PENDING"
            db.identityVerificationDao().upsertVerification(
                IdentityVerificationEntity(
                    verificationId = existingKyc?.verificationId ?: "kyc_$userId",
                    userId = userId,
                    nationalIdNumber = nationalId.trim(),
                    idFrontUri = idFrontUri ?: existingKyc?.idFrontUri,
                    idBackUri = idBackUri ?: existingKyc?.idBackUri,
                    selfieUri = profilePhotoUri ?: existingKyc?.selfieUri,
                    phoneVerified = (existingKyc?.phoneVerified == true) || markPhoneVerified,
                    otpLastCodeHash = existingKyc?.otpLastCodeHash,
                    otpExpiresAt = existingKyc?.otpExpiresAt ?: 0L,
                    kycStatus = kycStatus,
                    verifiedAt = if (kycStatus == "VERIFIED") System.currentTimeMillis() else null
                )
            )

            db.auditLogDao().insertAuditLog(
                AuditLogEntity(
                    auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                    actorUserId = userId,
                    actorRole = updatedUser.role,
                    action = "KYC_PROFILE_SAVED",
                    entityType = "CUSTOMER_PROFILE",
                    entityId = profile.customerId,
                    details = "Saved KYC & customer financial profile (ID: ${nationalId.trim()})."
                )
            )

            // Cloud sync
            firestoreSync.upsertUserAccount(
                FsUserAccount(
                    userId = userId,
                    fullName = updatedUser.fullName,
                    email = updatedUser.email,
                    phone = updatedUser.phone,
                    nationalId = updatedUser.nationalId,
                    role = "CUSTOMER",
                    accountStatus = "ACTIVE"
                )
            )
            firestoreSync.upsertCustomerProfile(
                FsCustomerProfile(
                    userId = userId,
                    residentialAddress = profile.residentialAddress,
                    employmentStatus = profile.employmentStatus,
                    employerOrBusinessName = profile.employerOrBusinessName,
                    monthlyIncomeKes = profile.monthlyIncomeKes,
                    existingObligationsKes = profile.existingObligationsKes,
                    nextOfKinName = profile.nextOfKinName,
                    nextOfKinPhone = profile.nextOfKinPhone,
                    nextOfKinRelationship = profile.nextOfKinRelationship,
                    creditScore = profile.creditScore.toLong(),
                    loanLimitKes = profile.loanLimitKes,
                    loyaltyPoints = profile.loyaltyPoints.toLong(),
                    referralCode = profile.referralCode,
                    kycStatus = if (existingKyc?.kycStatus == "VERIFIED") "VERIFIED" else "PENDING",
                    phoneVerified = (existingKyc?.phoneVerified == true) || markPhoneVerified
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetSecurityPin(userId: String, newPinOrPassword: String): Result<Unit> {
        return try {
            require(newPinOrPassword.length >= 6) { "Security PIN/password must be at least 6 characters." }
            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hashPassword(newPinOrPassword, salt)
            db.userDao().updatePassword(userId, hash, salt)
            db.notificationDao().insertIgnore(
                NotificationEntity(
                    notificationId = "notif_${UUID.randomUUID().toString().take(12)}",
                    userId = userId,
                    category = "SECURITY_ALERT",
                    title = "Security Credential Updated",
                    message = "Your KopaSwift account password/PIN was reset successfully.",
                    channel = "IN_APP",
                    dedupKey = "pin_reset_${userId}_${System.currentTimeMillis()}"
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitLoanApplication(
        userId: String,
        product: LoanProductEntity,
        requestedAmountKes: Double,
        durationDays: Int,
        frequency: RepaymentFrequency,
        purpose: String,
        employmentStatus: String,
        monthlyIncomeKes: Double,
        existingObligationsKes: Double,
        supportingDocUri: String?,
        agreementAccepted: Boolean,
        isTopUp: Boolean = false,
        parentLoanId: String? = null
    ): Result<LoanApplicationEntity> {
        return try {
            val user = db.userDao().getUserById(userId) ?: error("User account not found.")
            if (user.accountStatus != "ACTIVE") {
                error("Account is ${user.accountStatus}: ${user.suspensionReason ?: "Contact support."}")
            }
            require(agreementAccepted) { "Please accept the Loan Agreement & Repayment Schedule." }
            require(purpose.trim().length >= 3) { "Please specify the purpose of the loan." }

            val method = InterestMethod.entries.firstOrNull { it.name == product.interestMethod }
                ?: InterestMethod.REDUCING_BALANCE
            val calc = LoanCalculatorEngine.calculate(
                principalKes = requestedAmountKes,
                annualInterestRatePercent = product.annualInterestRatePercent,
                processingFeePercent = product.processingFeePercent,
                durationDays = durationDays,
                method = method,
                frequency = frequency
            )

            val profile = db.customerProfileDao().getProfileByUserId(userId)
            val kyc = db.identityVerificationDao().getByUserId(userId)
            val settings = db.systemSettingsDao().getSettings() ?: SystemSettingsEntity()
            val userLoans = db.approvedLoanDao().getAllOpenLoans().filter { it.userId == userId }
            val overdueCount = userLoans.count { it.status == "OVERDUE" }
            val recent24h = db.loanApplicationDao()
                .countRecentApplications(userId, System.currentTimeMillis() - 86_400_000L)

            val monthlyEquivalentInstalment = when (frequency) {
                RepaymentFrequency.WEEKLY -> calc.instalmentAmountKes * 4.0
                RepaymentFrequency.BIWEEKLY -> calc.instalmentAmountKes * 2.0
                RepaymentFrequency.MONTHLY -> calc.instalmentAmountKes
            }

            val assessment = LoanAssessmentEngine.evaluate(
                AssessmentInput(
                    profile = profile,
                    kyc = kyc,
                    product = product,
                    requestedAmountKes = requestedAmountKes,
                    estimatedMonthlyInstalmentKes = monthlyEquivalentInstalment,
                    monthlyIncomeKes = monthlyIncomeKes,
                    existingObligationsKes = existingObligationsKes,
                    settledLoansCount = 0,
                    activeOverdueLoansCount = overdueCount,
                    recentApplications24h = recent24h,
                    settings = settings
                )
            )

            val appId = "app_${UUID.randomUUID().toString().take(12)}"
            val now = System.currentTimeMillis()
            val app = LoanApplicationEntity(
                applicationId = appId,
                userId = userId,
                productId = product.productId,
                productName = product.name,
                requestedAmountKes = requestedAmountKes,
                approvedAmountKes = if (assessment.status == "APPROVED") requestedAmountKes else null,
                durationDays = durationDays,
                repaymentFrequency = frequency.name,
                interestMethod = method.name,
                purpose = purpose.trim(),
                employmentStatus = employmentStatus,
                monthlyIncomeKes = monthlyIncomeKes,
                existingObligationsKes = existingObligationsKes,
                supportingDocUri = supportingDocUri,
                calculatedInterestKes = calc.interestKes,
                calculatedFeeKes = calc.processingFeeKes,
                calculatedTotalRepayableKes = calc.totalRepayableKes,
                calculatedInstalmentKes = calc.instalmentAmountKes,
                instalmentCount = calc.instalmentCount,
                assessmentScore = assessment.score,
                riskTier = assessment.riskTier,
                status = assessment.status,
                decisionType = assessment.decisionType,
                decisionReason = assessment.reason,
                reviewedBy = if (assessment.decisionType == "AUTO") "SYSTEM_ENGINE" else null,
                agreementAccepted = agreementAccepted,
                isTopUp = isTopUp,
                parentLoanId = parentLoanId,
                createdAt = now,
                updatedAt = now
            )
            db.loanApplicationDao().upsertApplication(app)
            db.interestCalculationDao().insertCalculation(
                InterestCalculationEntity(
                    calculationId = "calc_${UUID.randomUUID().toString().take(12)}",
                    applicationId = appId,
                    principalKes = calc.principalKes,
                    annualRatePercent = product.annualInterestRatePercent,
                    durationDays = durationDays,
                    method = method.name,
                    frequency = frequency.name,
                    interestKes = calc.interestKes,
                    processingFeeKes = calc.processingFeeKes,
                    totalPayableKes = calc.totalRepayableKes,
                    effectiveAprPercent = calc.effectiveAprPercent
                )
            )

            // Notification for application received / decision
            val notifCat = when (app.status) {
                "APPROVED" -> "LOAN_APPROVED"
                "REJECTED" -> "LOAN_REJECTED"
                else -> "APPLICATION_RECEIVED"
            }
            val notifTitle = when (app.status) {
                "APPROVED" -> "Loan Auto-Approved!"
                "REJECTED" -> "Loan Application Declined"
                "MORE_INFO_REQUIRED" -> "Action Needed on Application"
                else -> "Loan Application Received"
            }
            val notifId = "notif_${UUID.randomUUID().toString().take(12)}"
            db.notificationDao().insertIgnore(
                NotificationEntity(
                    notificationId = notifId,
                    userId = userId,
                    category = notifCat,
                    title = notifTitle,
                    message = "${product.name} (${LoanCalculatorEngine.formatKes(requestedAmountKes)}): ${assessment.reason}",
                    channel = "IN_APP",
                    dedupKey = "app_status_${appId}_${app.status}"
                )
            )
            if (assessment.fraudAlertTriggered) {
                db.auditLogDao().insertAuditLog(
                    AuditLogEntity(
                        auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                        actorUserId = userId,
                        actorRole = user.role,
                        action = "FRAUD_VELOCITY_ALERT",
                        entityType = "LOAN_APPLICATION",
                        entityId = appId,
                        details = assessment.reason
                    )
                )
            }

            // Sync application to Firestore
            firestoreSync.syncLoanApplication(
                appId,
                FsLoanApplication(
                    userId = userId,
                    productId = product.productId,
                    productName = product.name,
                    requestedAmountKes = requestedAmountKes,
                    approvedAmountKes = app.approvedAmountKes,
                    durationDays = durationDays.toLong(),
                    repaymentFrequency = frequency.name,
                    interestMethod = method.name,
                    purpose = purpose.trim(),
                    calculatedTotalRepayableKes = calc.totalRepayableKes,
                    assessmentScore = assessment.score.toLong(),
                    status = app.status,
                    decisionType = app.decisionType,
                    decisionReason = app.decisionReason,
                    agreementAccepted = agreementAccepted
                )
            )

            // Auto-disburse immediately when auto-approved
            if (app.status == "APPROVED") {
                disburseApprovedApplication(app, "SYSTEM_ENGINE")
            }

            Result.success(app)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reviewApplicationManually(
        applicationId: String,
        reviewerUserId: String,
        reviewerRole: String,
        newStatus: String, // APPROVED, REJECTED, MORE_INFO_REQUIRED
        modifiedAmountKes: Double?,
        reason: String,
        disburseImmediately: Boolean
    ): Result<Unit> {
        return try {
            require(reviewerRole in listOf("LOAN_OFFICER", "ADMIN", "SUPER_ADMIN")) {
                "Unauthorized: Only Loan Officers or Administrators may review loan applications."
            }
            if (newStatus == "APPROVED" && disburseImmediately && reviewerRole == "LOAN_OFFICER") {
                error("Loan Officers can recommend/approve underwriting, while final disbursement requires Administrator authorization.")
            }
            val app = db.loanApplicationDao().getById(applicationId)
                ?: error("Loan application not found.")
            val product = db.loanProductDao().getById(app.productId)
                ?: error("Loan product not found.")
            val approvedAmt = modifiedAmountKes ?: app.requestedAmountKes
            val method = InterestMethod.entries.firstOrNull { it.name == app.interestMethod } ?: InterestMethod.REDUCING_BALANCE
            val freq = RepaymentFrequency.entries.firstOrNull { it.name == app.repaymentFrequency } ?: RepaymentFrequency.MONTHLY
            val calc = LoanCalculatorEngine.calculate(
                principalKes = approvedAmt,
                annualInterestRatePercent = product.annualInterestRatePercent,
                processingFeePercent = product.processingFeePercent,
                durationDays = app.durationDays,
                method = method,
                frequency = freq
            )
            val updated = app.copy(
                approvedAmountKes = if (newStatus == "APPROVED") approvedAmt else null,
                calculatedInterestKes = calc.interestKes,
                calculatedFeeKes = calc.processingFeeKes,
                calculatedTotalRepayableKes = calc.totalRepayableKes,
                calculatedInstalmentKes = calc.instalmentAmountKes,
                instalmentCount = calc.instalmentCount,
                status = newStatus,
                decisionType = "MANUAL",
                decisionReason = reason.ifBlank { "Reviewed by $reviewerRole" },
                reviewedBy = reviewerUserId,
                updatedAt = System.currentTimeMillis()
            )
            db.loanApplicationDao().upsertApplication(updated)
            db.auditLogDao().insertAuditLog(
                AuditLogEntity(
                    auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                    actorUserId = reviewerUserId,
                    actorRole = reviewerRole,
                    action = "LOAN_APPLICATION_$newStatus",
                    entityType = "LOAN_APPLICATION",
                    entityId = applicationId,
                    details = "Decision: $newStatus | Amount: ${LoanCalculatorEngine.formatKes(approvedAmt)} | $reason"
                )
            )
            db.notificationDao().insertIgnore(
                NotificationEntity(
                    notificationId = "notif_${UUID.randomUUID().toString().take(12)}",
                    userId = app.userId,
                    category = if (newStatus == "APPROVED") "LOAN_APPROVED" else "LOAN_REJECTED",
                    title = "Loan Application $newStatus",
                    message = "${app.productName}: ${updated.decisionReason}",
                    channel = "ALL",
                    dedupKey = "manual_${applicationId}_${newStatus}_${System.currentTimeMillis()}"
                )
            )
            if (newStatus == "APPROVED" && disburseImmediately) {
                disburseApprovedApplication(updated, reviewerUserId)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun disburseApprovedApplication(
        app: LoanApplicationEntity,
        actorId: String
    ): Result<ApprovedLoanEntity> {
        return try {
            val product = db.loanProductDao().getById(app.productId) ?: error("Product missing")
            val principal = app.approvedAmountKes ?: app.requestedAmountKes
            val method = InterestMethod.entries.firstOrNull { it.name == app.interestMethod } ?: InterestMethod.REDUCING_BALANCE
            val freq = RepaymentFrequency.entries.firstOrNull { it.name == app.repaymentFrequency } ?: RepaymentFrequency.MONTHLY
            val now = System.currentTimeMillis()
            val calc = LoanCalculatorEngine.calculate(
                principalKes = principal,
                annualInterestRatePercent = product.annualInterestRatePercent,
                processingFeePercent = product.processingFeePercent,
                durationDays = app.durationDays,
                method = method,
                frequency = freq,
                startMillis = now
            )

            val loanId = "loan_${UUID.randomUUID().toString().take(10)}"
            val accountNum = "KS-${(100000..999999).random()}"
            val officerId = db.loanOfficerDao().getFirstActiveOfficer()?.userId
            val nextDue = calc.schedule.firstOrNull()?.dueDateMillis ?: (now + 30 * 86_400_000L)
            val maturity = calc.schedule.lastOrNull()?.dueDateMillis ?: nextDue

            val loan = ApprovedLoanEntity(
                loanId = loanId,
                applicationId = app.applicationId,
                userId = app.userId,
                accountNumber = accountNum,
                productName = app.productName,
                principalKes = calc.principalKes,
                interestKes = calc.interestKes,
                processingFeeKes = calc.processingFeeKes,
                penaltyKes = 0.0,
                totalPayableKes = calc.totalRepayableKes,
                amountRepaidKes = 0.0,
                outstandingBalanceKes = calc.totalRepayableKes,
                instalmentAmountKes = calc.instalmentAmountKes,
                interestMethod = method.name,
                repaymentFrequency = freq.name,
                status = "ACTIVE",
                assignedOfficerId = officerId,
                disbursedAt = now,
                nextDueDate = nextDue,
                maturityDate = maturity
            )
            db.approvedLoanDao().upsertLoan(loan)
            db.loanApplicationDao().upsertApplication(app.copy(status = "DISBURSED", updatedAt = now))

            val schedules = calc.schedule.map { line ->
                RepaymentScheduleEntity(
                    scheduleId = "sch_${loanId}_${line.instalmentNumber}",
                    loanId = loanId,
                    userId = app.userId,
                    instalmentNumber = line.instalmentNumber,
                    dueDateMillis = line.dueDateMillis,
                    principalDueKes = line.principalDueKes,
                    interestDueKes = line.interestDueKes,
                    feeDueKes = line.feeDueKes,
                    totalDueKes = line.totalDueKes,
                    amountPaidKes = 0.0,
                    status = "UPCOMING"
                )
            }
            db.repaymentScheduleDao().upsertSchedules(schedules)

            val user = db.userDao().getUserById(app.userId)
            db.loanTransactionDao().insertTransaction(
                LoanTransactionEntity(
                    transactionId = "tx_${UUID.randomUUID().toString().take(12)}",
                    loanId = loanId,
                    userId = app.userId,
                    type = "DISBURSEMENT",
                    amountKes = calc.principalKes,
                    balanceAfterKes = calc.totalRepayableKes,
                    reference = "KS-DISB-$accountNum",
                    channel = "MPESA_B2C",
                    notes = "Disbursed ${LoanCalculatorEngine.formatKes(calc.principalKes)} to ${user?.phone ?: "M-Pesa"}",
                    createdAt = now
                )
            )
            db.notificationDao().insertIgnore(
                NotificationEntity(
                    notificationId = "notif_${UUID.randomUUID().toString().take(12)}",
                    userId = app.userId,
                    loanId = loanId,
                    category = "LOAN_DISBURSED",
                    title = "Loan Disbursed to M-Pesa",
                    message = "${LoanCalculatorEngine.formatKes(calc.principalKes)} has been disbursed for $accountNum. First instalment of ${LoanCalculatorEngine.formatKes(calc.instalmentAmountKes)} is due on ${LoanCalculatorEngine.formatDate(nextDue)}.",
                    channel = "ALL",
                    dedupKey = "disb_$loanId"
                )
            )
            db.auditLogDao().insertAuditLog(
                AuditLogEntity(
                    auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                    actorUserId = actorId,
                    actorRole = "SYSTEM",
                    action = "LOAN_DISBURSED",
                    entityType = "APPROVED_LOAN",
                    entityId = loanId,
                    details = "Disbursed ${LoanCalculatorEngine.formatKes(calc.principalKes)} ($accountNum)"
                )
            )

            firestoreSync.syncApprovedLoan(
                loanId,
                FsApprovedLoan(
                    userId = app.userId,
                    applicationId = app.applicationId,
                    accountNumber = accountNum,
                    productName = app.productName,
                    principalKes = calc.principalKes,
                    totalPayableKes = calc.totalRepayableKes,
                    amountRepaidKes = 0.0,
                    outstandingBalanceKes = calc.totalRepayableKes,
                    status = "ACTIVE"
                )
            )
            Result.success(loan)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Step 1 of M-Pesa STK Push: Initiates STK Push request via Safaricom Daraja API (or sandbox
     * protocol when placeholder keys are active). Never marks a loan paid until callback/query confirms!
     */
    suspend fun initiateMpesaStkPush(
        userId: String,
        loanId: String,
        phoneNumber: String,
        amountKes: Double,
        paymentType: String
    ): Result<MpesaPaymentEntity> {
        return try {
            val loan = db.approvedLoanDao().getById(loanId) ?: error("Loan account not found.")
            require(loan.status != "SETTLED") { "This loan is already fully settled." }
            require(amountKes >= 10.0) { "Minimum M-Pesa repayment is KES 10." }
            val normalizedPhone = DarajaClient.normalizeKenyanPhone(phoneNumber)
            require(normalizedPhone.length == 12) { "Enter a valid Safaricom number (e.g., 254712345678)." }

            val settings = db.systemSettingsDao().getSettings() ?: SystemSettingsEntity()
            val shortCode = BuildConfig.DARAJA_SHORTCODE.ifBlank { settings.paybillNumber }
            val timestamp = DarajaClient.buildTimestamp()

            var merchantReqId = "KS-MR-${UUID.randomUUID().toString().take(8).uppercase()}"
            var checkoutReqId = "ws_CO_${timestamp}_${UUID.randomUUID().toString().take(6)}"
            var resultDesc = "STK Push sent to $normalizedPhone. Enter your M-Pesa PIN on your phone."

            if (DarajaClient.hasLiveCredentials()) {
                val basicAuth = DarajaClient.buildBasicAuthHeader(
                    BuildConfig.DARAJA_CONSUMER_KEY,
                    BuildConfig.DARAJA_CONSUMER_SECRET
                )
                val tokenResp = DarajaClient.api.getAccessToken(basicAuth)
                val token = tokenResp.accessToken ?: error("Daraja OAuth did not return an access token.")
                val password = DarajaClient.buildStkPassword(shortCode, BuildConfig.DARAJA_PASSKEY, timestamp)
                val pushResp = DarajaClient.api.initiateStkPush(
                    bearerAuth = "Bearer $token",
                    request = StkPushRequest(
                        businessShortCode = shortCode,
                        password = password,
                        timestamp = timestamp,
                        amount = amountKes.toInt(),
                        partyA = normalizedPhone,
                        partyB = shortCode,
                        phoneNumber = normalizedPhone,
                        callBackUrl = BuildConfig.DARAJA_CALLBACK_URL,
                        accountReference = loan.accountNumber,
                        transactionDesc = "KopaSwift Loan Repayment"
                    )
                )
                merchantReqId = pushResp.merchantRequestId ?: merchantReqId
                checkoutReqId = pushResp.checkoutRequestId ?: checkoutReqId
                resultDesc = pushResp.customerMessage ?: pushResp.responseDescription ?: resultDesc
            }

            val paymentId = "mpesa_${UUID.randomUUID().toString().take(12)}"
            val payment = MpesaPaymentEntity(
                paymentId = paymentId,
                loanId = loanId,
                userId = userId,
                phoneNumber = normalizedPhone,
                amountKes = LoanCalculatorEngine.round2(amountKes),
                merchantRequestId = merchantReqId,
                checkoutRequestId = checkoutReqId,
                mpesaReceiptNumber = null,
                resultCode = null,
                resultDesc = resultDesc,
                status = "STK_INITIATED",
                paymentType = paymentType,
                reconciled = false
            )
            db.mpesaPaymentDao().upsertPayment(payment)

            firestoreSync.syncMpesaPayment(
                paymentId,
                FsMpesaPayment(
                    userId = userId,
                    loanId = loanId,
                    phoneNumber = normalizedPhone,
                    amountKes = payment.amountKes,
                    checkoutRequestId = checkoutReqId,
                    status = "STK_INITIATED",
                    paymentType = paymentType,
                    reconciled = false
                )
            )
            Result.success(payment)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Step 2 of M-Pesa Payment: Confirms payment strictly via verified Daraja STK Query /
     * Callback verification (or Sandbox Callback simulation when sandbox credentials are not set).
     * Automatically reconciles loan balance, schedule waterfall, overdue queue, and loyalty rewards.
     */
    suspend fun confirmVerifiedMpesaPayment(
        paymentId: String,
        mpesaReceiptCode: String? = null,
        channel: String = "MPESA_STK"
    ): Result<MpesaPaymentEntity> {
        return try {
            val payment = db.mpesaPaymentDao().getById(paymentId) ?: error("Payment record not found.")
            if (payment.status == "CONFIRMED" && payment.reconciled) {
                return Result.success(payment) // Idempotent!
            }

            val receipt = mpesaReceiptCode?.trim()?.takeIf { it.isNotBlank() }
                ?: "UA${(100000..999999).random()}KS"

            if (DarajaClient.hasLiveCredentials()) {
                val basicAuth = DarajaClient.buildBasicAuthHeader(
                    BuildConfig.DARAJA_CONSUMER_KEY,
                    BuildConfig.DARAJA_CONSUMER_SECRET
                )
                val token = DarajaClient.api.getAccessToken(basicAuth).accessToken
                    ?: error("Unable to obtain Daraja token for STK query.")
                val ts = DarajaClient.buildTimestamp()
                val shortCode = BuildConfig.DARAJA_SHORTCODE.ifBlank { "174379" }
                val password = DarajaClient.buildStkPassword(shortCode, BuildConfig.DARAJA_PASSKEY, ts)
                val queryResp = DarajaClient.api.queryStkStatus(
                    bearerAuth = "Bearer $token",
                    request = StkQueryRequest(
                        businessShortCode = shortCode,
                        password = password,
                        timestamp = ts,
                        checkoutRequestId = payment.checkoutRequestId
                    )
                )
                if (queryResp.resultCode != "0") {
                    val failed = payment.copy(
                        status = "FAILED",
                        resultCode = queryResp.resultCode?.toIntOrNull(),
                        resultDesc = queryResp.resultDesc ?: "M-Pesa transaction was not completed."
                    )
                    db.mpesaPaymentDao().upsertPayment(failed)
                    error(failed.resultDesc)
                }
            }

            val loan = db.approvedLoanDao().getById(payment.loanId) ?: error("Loan not found.")
            val settings = db.systemSettingsDao().getSettings() ?: SystemSettingsEntity()
            val now = System.currentTimeMillis()

            // Early settlement discount if settling entire balance early
            var effectiveCreditAmount = payment.amountKes
            if (payment.paymentType == "EARLY_SETTLEMENT") {
                val quote = LoanCalculatorEngine.calculateEarlySettlement(
                    outstandingBalanceKes = loan.outstandingBalanceKes,
                    totalInterestKes = loan.interestKes,
                    totalPayableKes = loan.totalPayableKes,
                    amountRepaidKes = loan.amountRepaidKes,
                    discountPercentOnRemainingInterest = settings.earlySettlementDiscountPercent
                )
                if (payment.amountKes + 1.0 >= quote.netPayoffKes) {
                    effectiveCreditAmount = loan.outstandingBalanceKes
                }
            }

            val newRepaid = LoanCalculatorEngine.round2(loan.amountRepaidKes + payment.amountKes)
            val newOutstanding = max(0.0, LoanCalculatorEngine.round2(loan.outstandingBalanceKes - effectiveCreditAmount))
            val isSettled = newOutstanding <= 0.5

            // Waterfall update on repayment schedules
            var remainingToAllocate = effectiveCreditAmount
            val schedules = db.repaymentScheduleDao().getSchedulesForLoan(loan.loanId).toMutableList()
            for (i in schedules.indices) {
                val sch = schedules[i]
                if (sch.status == "PAID" || remainingToAllocate <= 0.0) continue
                val dueRemaining = max(0.0, sch.totalDueKes - sch.amountPaidKes)
                val apply = minOf(dueRemaining, remainingToAllocate)
                val updatedPaid = LoanCalculatorEngine.round2(sch.amountPaidKes + apply)
                val fullyPaid = updatedPaid + 0.5 >= sch.totalDueKes
                schedules[i] = sch.copy(
                    amountPaidKes = updatedPaid,
                    status = if (fullyPaid) "PAID" else "PARTIAL",
                    paidAt = if (fullyPaid) now else sch.paidAt
                )
                remainingToAllocate = LoanCalculatorEngine.round2(remainingToAllocate - apply)
            }
            db.repaymentScheduleDao().upsertSchedules(schedules)

            val nextUnpaidDue = schedules.firstOrNull { it.status != "PAID" }?.dueDateMillis ?: loan.nextDueDate
            val updatedLoanStatus = when {
                isSettled -> "SETTLED"
                nextUnpaidDue < now -> "OVERDUE"
                else -> "ACTIVE"
            }

            val updatedLoan = loan.copy(
                amountRepaidKes = newRepaid,
                outstandingBalanceKes = if (isSettled) 0.0 else newOutstanding,
                status = updatedLoanStatus,
                nextDueDate = nextUnpaidDue,
                settledAt = if (isSettled) now else null
            )
            db.approvedLoanDao().upsertLoan(updatedLoan)

            if (isSettled) {
                db.overdueAccountDao().getByLoanId(loan.loanId)?.let { ov ->
                    db.overdueAccountDao().upsertOverdue(
                        ov.copy(overdueAmountKes = 0.0, recoveryStatus = "RESOLVED", updatedAt = now)
                    )
                }
                // Reward repeat borrower loyalty & credit score
                db.customerProfileDao().getProfileByUserId(loan.userId)?.let { prof ->
                    val newScore = (prof.creditScore + 25).coerceAtMost(850)
                    val newPoints = prof.loyaltyPoints + 100
                    val newTier = when {
                        newPoints >= 600 -> "PLATINUM"
                        newPoints >= 350 -> "GOLD"
                        newPoints >= 150 -> "SILVER"
                        else -> "BRONZE"
                    }
                    db.customerProfileDao().updateScoreAndRewards(loan.userId, newScore, newPoints, newTier, now)
                    db.customerProfileDao().updateLoanLimit(loan.userId, minOf(500000.0, prof.loanLimitKes * 1.25), now)
                }
            }

            val confirmedPayment = payment.copy(
                mpesaReceiptNumber = receipt,
                resultCode = 0,
                resultDesc = "Payment confirmed and reconciled automatically.",
                status = if (channel == "ADMIN_RECON") "RECONCILED_MANUAL" else "CONFIRMED",
                reconciled = true,
                confirmedAt = now
            )
            db.mpesaPaymentDao().upsertPayment(confirmedPayment)

            db.loanTransactionDao().insertTransaction(
                LoanTransactionEntity(
                    transactionId = "tx_${UUID.randomUUID().toString().take(12)}",
                    loanId = loan.loanId,
                    userId = loan.userId,
                    type = if (payment.paymentType == "EARLY_SETTLEMENT") "EARLY_SETTLEMENT" else "REPAYMENT",
                    amountKes = payment.amountKes,
                    balanceAfterKes = updatedLoan.outstandingBalanceKes,
                    reference = receipt,
                    channel = channel,
                    notes = "M-Pesa repayment confirmed ($receipt) for ${loan.accountNumber}",
                    createdAt = now
                )
            )

            AutomatedCollectionEngine.sendPaymentConfirmation(
                context = context,
                db = db,
                firestoreSync = firestoreSync,
                userId = loan.userId,
                loanId = loan.loanId,
                paidAmountKes = payment.amountKes,
                remainingBalanceKes = updatedLoan.outstandingBalanceKes,
                mpesaRef = receipt
            )

            firestoreSync.syncMpesaPayment(
                payment.paymentId,
                FsMpesaPayment(
                    userId = payment.userId,
                    loanId = payment.loanId,
                    phoneNumber = payment.phoneNumber,
                    amountKes = payment.amountKes,
                    checkoutRequestId = payment.checkoutRequestId,
                    mpesaReceiptNumber = receipt,
                    status = confirmedPayment.status,
                    paymentType = payment.paymentType,
                    reconciled = true
                )
            )
            firestoreSync.syncApprovedLoan(
                loan.loanId,
                FsApprovedLoan(
                    userId = loan.userId,
                    applicationId = loan.applicationId,
                    accountNumber = loan.accountNumber,
                    productName = loan.productName,
                    principalKes = loan.principalKes,
                    totalPayableKes = loan.totalPayableKes,
                    amountRepaidKes = updatedLoan.amountRepaidKes,
                    outstandingBalanceKes = updatedLoan.outstandingBalanceKes,
                    status = updatedLoan.status
                )
            )
            Result.success(confirmedPayment)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestLoanRestructure(loanId: String, userId: String, extraDays: Int, reason: String): Result<Unit> {
        return try {
            val loan = db.approvedLoanDao().getById(loanId) ?: error("Loan not found.")
            require(loan.userId == userId) { "Unauthorized." }
            val now = System.currentTimeMillis()
            val extendedDue = loan.nextDueDate + extraDays * 86_400_000L
            db.approvedLoanDao().upsertLoan(
                loan.copy(
                    status = "RESTRUCTURED",
                    nextDueDate = extendedDue,
                    maturityDate = loan.maturityDate + extraDays * 86_400_000L
                )
            )
            db.supportTicketDao().upsertTicket(
                SupportTicketEntity(
                    ticketId = "tkt_${UUID.randomUUID().toString().take(12)}",
                    userId = userId,
                    category = "LOAN_RESTRUCTURE",
                    subject = "Flexible Repayment Plan (${loan.accountNumber})",
                    description = "Requested +$extraDays days extension. Reason: $reason",
                    status = "IN_PROGRESS",
                    adminResponse = "Flexible repayment schedule updated by $extraDays days.",
                    createdAt = now,
                    updatedAt = now
                )
            )
            db.auditLogDao().insertAuditLog(
                AuditLogEntity(
                    auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                    actorUserId = userId,
                    actorRole = "CUSTOMER",
                    action = "LOAN_RESTRUCTURED",
                    entityType = "APPROVED_LOAN",
                    entityId = loanId,
                    details = "Extended due date by $extraDays days. Reason: $reason"
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String) {
        db.notificationDao().markAsRead(notificationId)
    }

    suspend fun markAllNotificationsRead(userId: String) {
        db.notificationDao().markAllRead(userId)
    }

    suspend fun submitSupportTicket(
        userId: String,
        category: String,
        subject: String,
        description: String
    ): Result<Unit> {
        return try {
            require(subject.trim().length >= 3) { "Please enter a clear subject." }
            require(description.trim().length >= 5) { "Please describe your inquiry or dispute." }
            val id = "tkt_${UUID.randomUUID().toString().take(12)}"
            val now = System.currentTimeMillis()
            db.supportTicketDao().upsertTicket(
                SupportTicketEntity(
                    ticketId = id,
                    userId = userId,
                    category = category,
                    subject = subject.trim(),
                    description = description.trim(),
                    status = "OPEN",
                    createdAt = now,
                    updatedAt = now
                )
            )
            firestoreSync.syncSupportTicket(
                id,
                FsSupportTicket(
                    userId = userId,
                    category = category,
                    subject = subject.trim(),
                    description = description.trim(),
                    status = "OPEN"
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun respondToTicket(
        ticket: SupportTicketEntity,
        adminUserId: String,
        response: String,
        status: String
    ) {
        db.supportTicketDao().upsertTicket(
            ticket.copy(
                adminResponse = response,
                respondedBy = adminUserId,
                status = status,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordOverdueFollowUp(
        overdue: OverdueAccountEntity,
        officerUserId: String,
        promiseAmountKes: Double?,
        promiseDaysFromNow: Int?,
        notes: String,
        recoveryStatus: String
    ) {
        val now = System.currentTimeMillis()
        val promiseDate = promiseDaysFromNow?.let { now + it * 86_400_000L } ?: overdue.promiseToPayDate
        db.overdueAccountDao().upsertOverdue(
            overdue.copy(
                assignedOfficerId = officerUserId,
                promiseAmountKes = promiseAmountKes ?: overdue.promiseAmountKes,
                promiseToPayDate = promiseDate,
                arrangementNotes = notes,
                lastContactedAt = now,
                recoveryStatus = recoveryStatus,
                updatedAt = now
            )
        )
        db.auditLogDao().insertAuditLog(
            AuditLogEntity(
                auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                actorUserId = officerUserId,
                actorRole = "LOAN_OFFICER",
                action = "OVERDUE_FOLLOWUP_RECORDED",
                entityType = "OVERDUE_ACCOUNT",
                entityId = overdue.overdueId,
                details = "Status: $recoveryStatus | Notes: $notes"
            )
        )
    }

    suspend fun saveLoanProduct(product: LoanProductEntity, actorId: String) {
        db.loanProductDao().upsertProduct(product)
        db.auditLogDao().insertAuditLog(
            AuditLogEntity(
                auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                actorUserId = actorId,
                actorRole = "ADMIN",
                action = "LOAN_PRODUCT_SAVED",
                entityType = "LOAN_PRODUCT",
                entityId = product.productId,
                details = "Saved ${product.name} (${product.annualInterestRatePercent}% p.a., ${product.interestMethod})"
            )
        )
    }

    suspend fun toggleCustomerSuspension(
        targetUserId: String,
        suspend: Boolean,
        reason: String,
        actorId: String
    ) {
        val status = if (suspend) "SUSPENDED" else "ACTIVE"
        db.userDao().updateAccountStatus(targetUserId, status, if (suspend) reason else null)
        db.auditLogDao().insertAuditLog(
            AuditLogEntity(
                auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                actorUserId = actorId,
                actorRole = "ADMIN",
                action = if (suspend) "ACCOUNT_SUSPENDED" else "ACCOUNT_REACTIVATED",
                entityType = "USER",
                entityId = targetUserId,
                details = reason
            )
        )
    }

    suspend fun updateCustomerLimit(targetUserId: String, newLimitKes: Double, actorId: String) {
        db.customerProfileDao().updateLoanLimit(targetUserId, newLimitKes, System.currentTimeMillis())
        db.auditLogDao().insertAuditLog(
            AuditLogEntity(
                auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                actorUserId = actorId,
                actorRole = "ADMIN",
                action = "CUSTOMER_LIMIT_UPDATED",
                entityType = "CUSTOMER_PROFILE",
                entityId = targetUserId,
                details = "Set loan limit to ${LoanCalculatorEngine.formatKes(newLimitKes)}"
            )
        )
    }

    suspend fun updateKycStatus(targetUserId: String, newStatus: String, actorId: String, notes: String) {
        val existing = db.identityVerificationDao().getByUserId(targetUserId) ?: return
        db.identityVerificationDao().upsertVerification(
            existing.copy(
                kycStatus = newStatus,
                verifiedBy = actorId,
                verifiedAt = System.currentTimeMillis(),
                notes = notes
            )
        )
        db.auditLogDao().insertAuditLog(
            AuditLogEntity(
                auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                actorUserId = actorId,
                actorRole = "LOAN_OFFICER",
                action = "KYC_$newStatus",
                entityType = "IDENTITY_VERIFICATION",
                entityId = existing.verificationId,
                details = notes
            )
        )
    }

    suspend fun assignLoanOfficer(targetUserId: String, branchName: String, employeeCode: String, actorId: String) {
        db.userDao().updateUserRole(targetUserId, "LOAN_OFFICER")
        db.loanOfficerDao().upsertOfficer(
            LoanOfficerEntity(
                officerId = "off_${targetUserId.take(10)}",
                userId = targetUserId,
                employeeCode = employeeCode,
                branchName = branchName,
                active = true
            )
        )
        db.auditLogDao().insertAuditLog(
            AuditLogEntity(
                auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                actorUserId = actorId,
                actorRole = "ADMIN",
                action = "LOAN_OFFICER_ASSIGNED",
                entityType = "LOAN_OFFICER",
                entityId = targetUserId,
                details = "Assigned $employeeCode at $branchName"
            )
        )
    }

    suspend fun sendBulkOrIndividualNotification(
        targetUserId: String?, // null = all active customers
        title: String,
        message: String,
        actorId: String
    ): Int {
        val recipients = if (targetUserId != null) {
            listOfNotNull(db.userDao().getUserById(targetUserId))
        } else {
            val openLoans = db.approvedLoanDao().getAllOpenLoans().map { it.userId }.toSet()
            openLoans.mapNotNull { db.userDao().getUserById(it) }
        }
        val now = System.currentTimeMillis()
        var count = 0
        for (u in recipients) {
            val id = "notif_${UUID.randomUUID().toString().take(12)}"
            db.notificationDao().insertIgnore(
                NotificationEntity(
                    notificationId = id,
                    userId = u.userId,
                    category = "UPCOMING_REPAYMENT",
                    title = title,
                    message = message,
                    channel = "ALL",
                    dedupKey = "admin_msg_${u.userId}_$now"
                )
            )
            db.smsLogDao().insertIgnore(
                SmsLogEntity(
                    smsId = "sms_${UUID.randomUUID().toString().take(12)}",
                    userId = u.userId,
                    phoneNumber = u.phone,
                    templateKey = "ADMIN_CUSTOM",
                    messageBody = message,
                    status = "DELIVERED",
                    dedupKey = "sms_admin_${u.userId}_$now"
                )
            )
            count++
        }
        db.auditLogDao().insertAuditLog(
            AuditLogEntity(
                auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                actorUserId = actorId,
                actorRole = "ADMIN",
                action = "NOTIFICATION_BROADCAST",
                entityType = "NOTIFICATION",
                entityId = targetUserId ?: "ALL_ELIGIBLE",
                details = "Sent '$title' to $count recipient(s)."
            )
        )
        return count
    }

    suspend fun updateSystemSettings(settings: SystemSettingsEntity, actorId: String) {
        db.systemSettingsDao().upsertSettings(settings.copy(updatedAt = System.currentTimeMillis()))
        db.auditLogDao().insertAuditLog(
            AuditLogEntity(
                auditId = "aud_${UUID.randomUUID().toString().take(12)}",
                actorUserId = actorId,
                actorRole = "SUPER_ADMIN",
                action = "SYSTEM_SETTINGS_UPDATED",
                entityType = "SYSTEM_SETTINGS",
                entityId = "GLOBAL",
                details = "Paybill ${settings.paybillNumber}, AutoApprove=${settings.autoApprovalEnabled}, MinScore=${settings.autoApproveMinScore}"
            )
        )
    }

    suspend fun runCollectionCycleNow(): CollectionRunSummary =
        AutomatedCollectionEngine.runScheduledCycle(context, db, firestoreSync)
}
