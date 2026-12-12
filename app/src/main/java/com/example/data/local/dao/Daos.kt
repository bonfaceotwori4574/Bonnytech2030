package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE userId = :userId LIMIT 1")
    fun observeUser(userId: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE userId = :userId LIMIT 1")
    suspend fun getUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE role IN ('LOAN_OFFICER', 'ADMIN', 'SUPER_ADMIN')")
    fun observeStaffUsers(): Flow<List<UserEntity>>

    @Upsert
    suspend fun upsertUser(user: UserEntity)

    @Query("UPDATE users SET accountStatus = :status, suspensionReason = :reason WHERE userId = :userId")
    suspend fun updateAccountStatus(userId: String, status: String, reason: String?)

    @Query("UPDATE users SET role = :role WHERE userId = :userId")
    suspend fun updateUserRole(userId: String, role: String)

    @Query("UPDATE users SET passwordHash = :hash, passwordSalt = :salt WHERE userId = :userId")
    suspend fun updatePassword(userId: String, hash: String, salt: String)

    @Query("SELECT COUNT(*) FROM users WHERE role = 'CUSTOMER'")
    fun observeCustomerCount(): Flow<Int>
}

@Dao
interface CustomerProfileDao {
    @Query("SELECT * FROM customer_profiles")
    fun observeAllProfiles(): Flow<List<CustomerProfileEntity>>

    @Query("SELECT * FROM customer_profiles WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<CustomerProfileEntity?>

    @Query("SELECT * FROM customer_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfileByUserId(userId: String): CustomerProfileEntity?

    @Upsert
    suspend fun upsertProfile(profile: CustomerProfileEntity)

    @Query("UPDATE customer_profiles SET loanLimitKes = :newLimit, updatedAt = :now WHERE userId = :userId")
    suspend fun updateLoanLimit(userId: String, newLimit: Double, now: Long)

    @Query("UPDATE customer_profiles SET creditScore = :score, loyaltyPoints = :points, repeatBorrowerTier = :tier, updatedAt = :now WHERE userId = :userId")
    suspend fun updateScoreAndRewards(userId: String, score: Int, points: Int, tier: String, now: Long)
}

@Dao
interface IdentityVerificationDao {
    @Query("SELECT * FROM identity_verifications")
    fun observeAllVerifications(): Flow<List<IdentityVerificationEntity>>

    @Query("SELECT * FROM identity_verifications WHERE userId = :userId LIMIT 1")
    fun observeVerification(userId: String): Flow<IdentityVerificationEntity?>

    @Query("SELECT * FROM identity_verifications WHERE userId = :userId LIMIT 1")
    suspend fun getByUserId(userId: String): IdentityVerificationEntity?

    @Upsert
    suspend fun upsertVerification(verification: IdentityVerificationEntity)
}

@Dao
interface LoanProductDao {
    @Query("SELECT * FROM loan_products ORDER BY minAmountKes ASC")
    fun observeAllProducts(): Flow<List<LoanProductEntity>>

    @Query("SELECT * FROM loan_products WHERE active = 1 ORDER BY minAmountKes ASC")
    fun observeActiveProducts(): Flow<List<LoanProductEntity>>

    @Query("SELECT * FROM loan_products WHERE productId = :productId LIMIT 1")
    suspend fun getById(productId: String): LoanProductEntity?

    @Upsert
    suspend fun upsertProduct(product: LoanProductEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(products: List<LoanProductEntity>)
}

@Dao
interface LoanApplicationDao {
    @Query("SELECT * FROM loan_applications ORDER BY createdAt DESC")
    fun observeAllApplications(): Flow<List<LoanApplicationEntity>>

    @Query("SELECT * FROM loan_applications WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserApplications(userId: String): Flow<List<LoanApplicationEntity>>

    @Query("SELECT * FROM loan_applications WHERE applicationId = :applicationId LIMIT 1")
    suspend fun getById(applicationId: String): LoanApplicationEntity?

    @Query("SELECT COUNT(*) FROM loan_applications WHERE userId = :userId AND createdAt >= :sinceMillis")
    suspend fun countRecentApplications(userId: String, sinceMillis: Long): Int

    @Upsert
    suspend fun upsertApplication(application: LoanApplicationEntity)
}

@Dao
interface ApprovedLoanDao {
    @Query("SELECT * FROM approved_loans ORDER BY disbursedAt DESC")
    fun observeAllLoans(): Flow<List<ApprovedLoanEntity>>

    @Query("SELECT * FROM approved_loans WHERE userId = :userId ORDER BY disbursedAt DESC")
    fun observeUserLoans(userId: String): Flow<List<ApprovedLoanEntity>>

    @Query("SELECT * FROM approved_loans WHERE assignedOfficerId = :officerId ORDER BY nextDueDate ASC")
    fun observeOfficerLoans(officerId: String): Flow<List<ApprovedLoanEntity>>

    @Query("SELECT * FROM approved_loans WHERE loanId = :loanId LIMIT 1")
    suspend fun getById(loanId: String): ApprovedLoanEntity?

    @Query("SELECT * FROM approved_loans WHERE status IN ('ACTIVE', 'OVERDUE')")
    suspend fun getAllOpenLoans(): List<ApprovedLoanEntity>

    @Query("SELECT * FROM approved_loans WHERE userId = :userId AND status = 'OVERDUE'")
    suspend fun getUserOverdueLoans(userId: String): List<ApprovedLoanEntity>

    @Upsert
    suspend fun upsertLoan(loan: ApprovedLoanEntity)
}

@Dao
interface RepaymentScheduleDao {
    @Query("SELECT * FROM repayment_schedules WHERE loanId = :loanId ORDER BY instalmentNumber ASC")
    fun observeSchedulesForLoan(loanId: String): Flow<List<RepaymentScheduleEntity>>

    @Query("SELECT * FROM repayment_schedules WHERE userId = :userId ORDER BY dueDateMillis ASC")
    fun observeUserSchedules(userId: String): Flow<List<RepaymentScheduleEntity>>

    @Query("SELECT * FROM repayment_schedules WHERE loanId = :loanId ORDER BY instalmentNumber ASC")
    suspend fun getSchedulesForLoan(loanId: String): List<RepaymentScheduleEntity>

    @Upsert
    suspend fun upsertSchedules(schedules: List<RepaymentScheduleEntity>)

    @Update
    suspend fun updateSchedule(schedule: RepaymentScheduleEntity)
}

@Dao
interface LoanTransactionDao {
    @Query("SELECT * FROM loan_transactions ORDER BY createdAt DESC")
    fun observeAllTransactions(): Flow<List<LoanTransactionEntity>>

    @Query("SELECT * FROM loan_transactions WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserTransactions(userId: String): Flow<List<LoanTransactionEntity>>

    @Query("SELECT * FROM loan_transactions WHERE loanId = :loanId ORDER BY createdAt DESC")
    fun observeLoanTransactions(loanId: String): Flow<List<LoanTransactionEntity>>

    @Upsert
    suspend fun insertTransaction(tx: LoanTransactionEntity)
}

@Dao
interface MpesaPaymentDao {
    @Query("SELECT * FROM mpesa_payments ORDER BY createdAt DESC")
    fun observeAllPayments(): Flow<List<MpesaPaymentEntity>>

    @Query("SELECT * FROM mpesa_payments WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserPayments(userId: String): Flow<List<MpesaPaymentEntity>>

    @Query("SELECT * FROM mpesa_payments WHERE checkoutRequestId = :checkoutRequestId LIMIT 1")
    suspend fun getByCheckoutRequestId(checkoutRequestId: String): MpesaPaymentEntity?

    @Query("SELECT * FROM mpesa_payments WHERE paymentId = :paymentId LIMIT 1")
    suspend fun getById(paymentId: String): MpesaPaymentEntity?

    @Upsert
    suspend fun upsertPayment(payment: MpesaPaymentEntity)
}

@Dao
interface InterestCalculationDao {
    @Query("SELECT * FROM interest_calculations ORDER BY createdAt DESC")
    fun observeAllCalculations(): Flow<List<InterestCalculationEntity>>

    @Upsert
    suspend fun insertCalculation(calc: InterestCalculationEntity)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
    fun observeAllNotifications(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserNotifications(userId: String): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE dedupKey = :dedupKey")
    suspend fun countByDedupKey(dedupKey: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(notification: NotificationEntity): Long

    @Query("UPDATE notifications SET readStatus = 1 WHERE notificationId = :notificationId")
    suspend fun markAsRead(notificationId: String)

    @Query("UPDATE notifications SET readStatus = 1 WHERE userId = :userId")
    suspend fun markAllRead(userId: String)
}

@Dao
interface SmsLogDao {
    @Query("SELECT * FROM sms_logs ORDER BY createdAt DESC")
    fun observeAllSmsLogs(): Flow<List<SmsLogEntity>>

    @Query("SELECT COUNT(*) FROM sms_logs WHERE dedupKey = :dedupKey")
    suspend fun countByDedupKey(dedupKey: String): Int

    @Query("SELECT * FROM sms_logs WHERE status = 'RETRY_PENDING' AND retryCount < 3")
    suspend fun getRetryPending(): List<SmsLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(sms: SmsLogEntity): Long

    @Update
    suspend fun updateSms(sms: SmsLogEntity)
}

@Dao
interface EmailLogDao {
    @Query("SELECT * FROM email_logs ORDER BY createdAt DESC")
    fun observeAllEmailLogs(): Flow<List<EmailLogEntity>>

    @Query("SELECT COUNT(*) FROM email_logs WHERE dedupKey = :dedupKey")
    suspend fun countByDedupKey(dedupKey: String): Int

    @Query("SELECT * FROM email_logs WHERE status = 'RETRY_PENDING' AND retryCount < 3")
    suspend fun getRetryPending(): List<EmailLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(email: EmailLogEntity): Long

    @Update
    suspend fun updateEmail(email: EmailLogEntity)
}

@Dao
interface OverdueAccountDao {
    @Query("SELECT * FROM overdue_accounts ORDER BY daysPastDue DESC")
    fun observeAllOverdue(): Flow<List<OverdueAccountEntity>>

    @Query("SELECT * FROM overdue_accounts WHERE assignedOfficerId = :officerId ORDER BY daysPastDue DESC")
    fun observeOfficerOverdue(officerId: String): Flow<List<OverdueAccountEntity>>

    @Query("SELECT * FROM overdue_accounts WHERE loanId = :loanId LIMIT 1")
    suspend fun getByLoanId(loanId: String): OverdueAccountEntity?

    @Upsert
    suspend fun upsertOverdue(overdue: OverdueAccountEntity)
}

@Dao
interface LoanOfficerDao {
    @Query("SELECT * FROM loan_officers ORDER BY createdAt DESC")
    fun observeAllOfficers(): Flow<List<LoanOfficerEntity>>

    @Query("SELECT * FROM loan_officers WHERE userId = :userId LIMIT 1")
    suspend fun getByUserId(userId: String): LoanOfficerEntity?

    @Query("SELECT * FROM loan_officers WHERE active = 1 LIMIT 1")
    suspend fun getFirstActiveOfficer(): LoanOfficerEntity?

    @Upsert
    suspend fun upsertOfficer(officer: LoanOfficerEntity)
}

@Dao
interface SupportTicketDao {
    @Query("SELECT * FROM support_tickets ORDER BY updatedAt DESC")
    fun observeAllTickets(): Flow<List<SupportTicketEntity>>

    @Query("SELECT * FROM support_tickets WHERE userId = :userId ORDER BY updatedAt DESC")
    fun observeUserTickets(userId: String): Flow<List<SupportTicketEntity>>

    @Upsert
    suspend fun upsertTicket(ticket: SupportTicketEntity)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 200")
    fun observeRecentAuditLogs(): Flow<List<AuditLogEntity>>

    @Upsert
    suspend fun insertAuditLog(log: AuditLogEntity)
}

@Dao
interface SystemSettingsDao {
    @Query("SELECT * FROM system_settings WHERE settingsId = 'GLOBAL' LIMIT 1")
    fun observeSettings(): Flow<SystemSettingsEntity?>

    @Query("SELECT * FROM system_settings WHERE settingsId = 'GLOBAL' LIMIT 1")
    suspend fun getSettings(): SystemSettingsEntity?

    @Upsert
    suspend fun upsertSettings(settings: SystemSettingsEntity)
}
