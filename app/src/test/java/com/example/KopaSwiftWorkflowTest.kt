package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KopaSwiftDatabase
import com.example.data.local.entity.ApprovedLoanEntity
import com.example.data.local.entity.RepaymentScheduleEntity
import com.example.data.local.entity.SystemSettingsEntity
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.repository.LoanPlatformRepository
import com.example.domain.*
import com.example.security.PasswordHasher
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KopaSwiftWorkflowTest {

    private lateinit var context: Context
    private lateinit var db: KopaSwiftDatabase
    private lateinit var repo: LoanPlatformRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        db = Room.inMemoryDatabaseBuilder(context, KopaSwiftDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val syncRepo = FirestoreSyncRepository(context)
        repo = LoanPlatformRepository(context, db, syncRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `password hashing uses unique random salt and verifies accurately`() {
        val saltA = PasswordHasher.generateSalt()
        val saltB = PasswordHasher.generateSalt()
        assertNotEquals(saltA, saltB)

        val hashA = PasswordHasher.hashPassword("MySecurePin99", saltA)
        val hashB = PasswordHasher.hashPassword("MySecurePin99", saltB)
        assertNotEquals(hashA, hashB)
        assertTrue(PasswordHasher.verifyPassword("MySecurePin99", saltA, hashA))
        assertFalse(PasswordHasher.verifyPassword("WrongPin00", saltA, hashA))
    }

    @Test
    fun `loan calculator supports flat rate, reducing balance, and early settlement`() {
        val flat = LoanCalculatorEngine.calculate(
            principalKes = 10_000.0,
            annualInterestRatePercent = 18.0,
            processingFeePercent = 2.0,
            durationDays = 60,
            method = InterestMethod.FLAT_RATE,
            frequency = RepaymentFrequency.MONTHLY
        )
        assertEquals(2, flat.instalmentCount)
        assertEquals(200.0, flat.processingFeeKes, 0.01)
        assertTrue(flat.interestKes > 0.0)
        assertEquals(flat.principalKes + flat.interestKes + flat.processingFeeKes, flat.totalRepayableKes, 0.5)

        val reducing = LoanCalculatorEngine.calculate(
            principalKes = 10_000.0,
            annualInterestRatePercent = 18.0,
            processingFeePercent = 2.0,
            durationDays = 60,
            method = InterestMethod.REDUCING_BALANCE,
            frequency = RepaymentFrequency.MONTHLY
        )
        assertTrue(reducing.interestKes < flat.interestKes)

        val early = LoanCalculatorEngine.calculateEarlySettlement(
            outstandingBalanceKes = 8_000.0,
            totalInterestKes = 1_000.0,
            totalPayableKes = 11_000.0,
            amountRepaidKes = 3_000.0,
            discountPercentOnRemainingInterest = 30.0
        )
        assertTrue(early.unearnedInterestDiscountKes > 0.0)
        assertTrue(early.netPayoffKes < 8_000.0)
    }

    @Test
    fun `end to end customer registration, loan approval, disbursement, reminders, mpesa repayment, and settlement`() = runTest {
        // Seed products & settings into in-memory DB
        val now = System.currentTimeMillis()
        db.systemSettingsDao().upsertSettings(SystemSettingsEntity())
        val personalProduct = com.example.data.local.entity.LoanProductEntity(
            productId = "prod_personal",
            name = "Personal Loan",
            description = "Flexible personal credit",
            minAmountKes = 5_000.0,
            maxAmountKes = 150_000.0,
            minDurationDays = 30,
            maxDurationDays = 360,
            annualInterestRatePercent = 15.0,
            processingFeePercent = 2.5,
            interestMethod = "REDUCING_BALANCE",
            allowedFrequencies = "MONTHLY",
            minCreditScore = 580,
            minMonthlyIncomeKes = 15_000.0,
            latePenaltyPercentPerDay = 0.4
        )
        db.loanProductDao().upsertProduct(personalProduct)

        // 1. Customer Sign-In & Registration
        val customerId = "cust_e2e_001"
        val user = repo.ensureSignedInUserInitialized(customerId, "amina@example.co.ke", "Amina Njeri")
        assertEquals("CUSTOMER", user.role)

        // 2. OTP Send & Verification
        val otpResult = repo.sendPhoneOtp(customerId, "0712345678")
        assertTrue(otpResult.isSuccess)
        val otp = otpResult.getOrThrow()
        assertTrue(repo.verifyPhoneOtp(customerId, "0712345678", otp).isSuccess)

        // 3. Complete KYC Profile
        val profileRes = repo.saveCustomerKycAndProfile(
            userId = customerId,
            fullName = "Amina Njeri",
            phone = "0712345678",
            nationalId = "31234567",
            securityPinOrPassword = "Pin#2026!",
            residentialAddress = "Kilimani, Nairobi",
            employmentStatus = "EMPLOYED",
            employerOrBusinessName = "Nairobi Tech Hub",
            monthlyIncomeKes = 85_000.0,
            existingObligationsKes = 5_000.0,
            nextOfKinName = "Peter Kamau",
            nextOfKinPhone = "0722987654",
            nextOfKinRelationship = "Brother",
            idFrontUri = "content://media/picker/id_front.jpg",
            idBackUri = "content://media/picker/id_back.jpg",
            profilePhotoUri = "content://media/picker/avatar.jpg",
            referredByCode = null,
            markPhoneVerified = true
        )
        assertTrue(profileRes.isSuccess)

        // Verify RBAC: CUSTOMER cannot manually review/approve loans
        val unauthorizedReview = repo.reviewApplicationManually(
            applicationId = "any_app",
            reviewerUserId = customerId,
            reviewerRole = "CUSTOMER",
            newStatus = "APPROVED",
            modifiedAmountKes = null,
            reason = "Self-approve attempt",
            disburseImmediately = true
        )
        assertTrue(unauthorizedReview.isFailure)

        // 4. Loan Application -> Automated Assessment -> Auto-Approval -> Immediate Disbursement
        val appRes = repo.submitLoanApplication(
            userId = customerId,
            product = personalProduct,
            requestedAmountKes = 20_000.0,
            durationDays = 60,
            frequency = RepaymentFrequency.MONTHLY,
            purpose = "Inventory restocking",
            employmentStatus = "EMPLOYED",
            monthlyIncomeKes = 85_000.0,
            existingObligationsKes = 5_000.0,
            supportingDocUri = null,
            agreementAccepted = true
        )
        assertTrue(appRes.isSuccess)
        val app = appRes.getOrThrow()
        assertEquals("APPROVED", app.status)
        assertEquals("AUTO", app.decisionType)

        val loans = db.approvedLoanDao().observeUserLoans(customerId).first()
        assertEquals(1, loans.size)
        val disbursedLoan = loans.first()
        assertEquals("ACTIVE", disbursedLoan.status)
        assertTrue(disbursedLoan.outstandingBalanceKes > 20_000.0)

        // 5. Automated Repayment Reminder (simulate due date in 3 days -> offset -3)
        val threeDaysFromNow = System.currentTimeMillis() + 3L * 86_400_000L
        db.approvedLoanDao().upsertLoan(disbursedLoan.copy(nextDueDate = threeDaysFromNow))
        val schList = db.repaymentScheduleDao().getSchedulesForLoan(disbursedLoan.loanId)
        assertTrue(schList.isNotEmpty())
        db.repaymentScheduleDao().upsertSchedules(
            listOf(schList.first().copy(dueDateMillis = threeDaysFromNow)) + schList.drop(1)
        )

        val cycle1 = repo.runCollectionCycleNow()
        assertTrue(cycle1.remindersDispatched >= 1)
        val notifCountAfterCycle1 = db.notificationDao().observeUserNotifications(customerId).first().size

        // Idempotency check: running again same day must NOT duplicate reminder
        val cycle2 = repo.runCollectionCycleNow()
        assertEquals(0, cycle2.remindersDispatched)
        assertEquals(notifCountAfterCycle1, db.notificationDao().observeUserNotifications(customerId).first().size)

        // 6. M-Pesa STK Push Initiation + Partial Payment Confirmation
        val partialStk = repo.initiateMpesaStkPush(
            userId = customerId,
            loanId = disbursedLoan.loanId,
            phoneNumber = "0712345678",
            amountKes = 5_000.0,
            paymentType = "PARTIAL"
        ).getOrThrow()
        assertEquals("STK_INITIATED", partialStk.status)
        assertFalse(partialStk.reconciled)

        // Balance must NOT change before verified callback
        val beforeConfirm = db.approvedLoanDao().getById(disbursedLoan.loanId)!!
        assertEquals(0.0, beforeConfirm.amountRepaidKes, 0.01)

        val confirmedPartial = repo.confirmVerifiedMpesaPayment(partialStk.paymentId, "UA81PARTIAL").getOrThrow()
        assertEquals("CONFIRMED", confirmedPartial.status)
        assertTrue(confirmedPartial.reconciled)
        assertEquals("UA81PARTIAL", confirmedPartial.mpesaReceiptNumber)

        val afterPartialLoan = db.approvedLoanDao().getById(disbursedLoan.loanId)!!
        assertEquals(5_000.0, afterPartialLoan.amountRepaidKes, 0.01)
        assertEquals(beforeConfirm.outstandingBalanceKes - 5_000.0, afterPartialLoan.outstandingBalanceKes, 0.01)
        assertEquals("ACTIVE", afterPartialLoan.status)

        // 7. Full Loan Settlement via M-Pesa STK Push -> Balance 0, Status SETTLED, Zero further reminders
        val fullStk = repo.initiateMpesaStkPush(
            userId = customerId,
            loanId = disbursedLoan.loanId,
            phoneNumber = "0712345678",
            amountKes = afterPartialLoan.outstandingBalanceKes,
            paymentType = "FULL_SETTLEMENT"
        ).getOrThrow()
        val confirmedFull = repo.confirmVerifiedMpesaPayment(fullStk.paymentId, "UA99SETTLED").getOrThrow()
        assertEquals("CONFIRMED", confirmedFull.status)

        val settledLoan = db.approvedLoanDao().getById(disbursedLoan.loanId)!!
        assertEquals("SETTLED", settledLoan.status)
        assertEquals(0.0, settledLoan.outstandingBalanceKes, 0.01)

        // Running collection cycle after settlement must send ZERO reminders for settled loan
        val settledNotifCount = db.notificationDao().observeUserNotifications(customerId).first().size
        val cycleAfterSettled = repo.runCollectionCycleNow()
        assertEquals(0, cycleAfterSettled.remindersDispatched)
        assertEquals(settledNotifCount, db.notificationDao().observeUserNotifications(customerId).first().size)
    }

    @Test
    fun `bootstrap super admin email receives SUPER_ADMIN role automatically`() = runTest {
        val admin = repo.ensureSignedInUserInitialized(
            uid = "admin_001",
            email = LoanPlatformRepository.BOOTSTRAP_SUPER_ADMIN_EMAIL,
            displayName = "Bonface Otwori"
        )
        assertEquals("SUPER_ADMIN", admin.role)
    }
}
