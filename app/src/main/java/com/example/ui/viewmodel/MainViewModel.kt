package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.KopaSwiftDatabase
import com.example.data.local.entity.*
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserAppPreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.FsLoanApplication
import com.example.data.remote.FsNotification
import com.example.data.repository.LoanPlatformRepository
import com.example.domain.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface CloudStreamState<out T> {
    data object Loading : CloudStreamState<Nothing>
    data class Success<T>(val data: T) : CloudStreamState<T>
    data class Error(val message: String) : CloudStreamState<Nothing>
}

enum class WorkspaceRole(val label: String) {
    CUSTOMER("Customer"),
    LOAN_OFFICER("Loan Officer"),
    ADMIN("Administrator"),
    SUPER_ADMIN("Super Admin")
}

class MainViewModel(
    private val appContext: Context,
    private val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String?,
    private val repo: LoanPlatformRepository,
    private val firestoreSync: FirestoreSyncRepository,
    private val prefsRepo: AppPreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserAppPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserAppPreferences())

    val currentUser: StateFlow<UserEntity?> = repo.observeUser(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val currentProfile: StateFlow<CustomerProfileEntity?> = repo.observeProfile(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val currentKyc: StateFlow<IdentityVerificationEntity?> = repo.observeVerification(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeProducts: StateFlow<List<LoanProductEntity>> = repo.activeProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allProducts: StateFlow<List<LoanProductEntity>> = repo.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userApplications: StateFlow<List<LoanApplicationEntity>> = repo.observeUserApplications(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userLoans: StateFlow<List<ApprovedLoanEntity>> = repo.observeUserLoans(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userSchedules: StateFlow<List<RepaymentScheduleEntity>> = repo.observeUserSchedules(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userTransactions: StateFlow<List<LoanTransactionEntity>> = repo.observeUserTransactions(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userPayments: StateFlow<List<MpesaPaymentEntity>> = repo.observeUserPayments(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userNotifications: StateFlow<List<NotificationEntity>> = repo.observeUserNotifications(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userTickets: StateFlow<List<SupportTicketEntity>> = repo.observeUserTickets(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Cloud Firestore real-time streams with two-tier CancellationException unwrapping
    val cloudNotificationsState: StateFlow<CloudStreamState<List<FsNotification>>> =
        firestoreSync.observeUserNotifications(currentUserId)
            .map<List<FsNotification>, CloudStreamState<List<FsNotification>>> { CloudStreamState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val rootError = fsErr ?: error
                Log.w("MainVM", "Error observing cloud notifications", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Cloud notification sync unavailable"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudStreamState.Loading)

    val cloudApplicationsState: StateFlow<CloudStreamState<List<FsLoanApplication>>> =
        firestoreSync.observeUserLoanApplications(currentUserId)
            .map<List<FsLoanApplication>, CloudStreamState<List<FsLoanApplication>>> { CloudStreamState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val rootError = fsErr ?: error
                Log.w("MainVM", "Error observing cloud applications", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Cloud application sync unavailable"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudStreamState.Loading)

    // Admin & Officer streams
    val allUsers: StateFlow<List<UserEntity>> = repo.allUsers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allProfiles: StateFlow<List<CustomerProfileEntity>> = repo.allProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allVerifications: StateFlow<List<IdentityVerificationEntity>> = repo.allVerifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allApplications: StateFlow<List<LoanApplicationEntity>> = repo.allApplications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allLoans: StateFlow<List<ApprovedLoanEntity>> = repo.allLoans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allTransactions: StateFlow<List<LoanTransactionEntity>> = repo.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allPayments: StateFlow<List<MpesaPaymentEntity>> = repo.allPayments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allOverdueAccounts: StateFlow<List<OverdueAccountEntity>> = repo.allOverdueAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allOfficers: StateFlow<List<LoanOfficerEntity>> = repo.allOfficers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allTickets: StateFlow<List<SupportTicketEntity>> = repo.allTickets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val auditLogs: StateFlow<List<AuditLogEntity>> = repo.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val smsLogs: StateFlow<List<SmsLogEntity>> = repo.allSmsLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val emailLogs: StateFlow<List<EmailLogEntity>> = repo.allEmailLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val systemSettings: StateFlow<SystemSettingsEntity> = repo.systemSettings
        .map { it ?: SystemSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SystemSettingsEntity())

    private val _activeWorkspace = MutableStateFlow(WorkspaceRole.CUSTOMER)
    val activeWorkspace: StateFlow<WorkspaceRole> = _activeWorkspace.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastOtpPreview = MutableStateFlow<String?>(null)
    val lastOtpPreview: StateFlow<String?> = _lastOtpPreview.asStateFlow()

    init {
        viewModelScope.launch {
            val user = repo.ensureSignedInUserInitialized(currentUserId, userEmail, userDisplayName)
            _activeWorkspace.value = when (user.role) {
                "SUPER_ADMIN" -> WorkspaceRole.SUPER_ADMIN
                "ADMIN" -> WorkspaceRole.ADMIN
                "LOAN_OFFICER" -> WorkspaceRole.LOAN_OFFICER
                else -> WorkspaceRole.CUSTOMER
            }
            repo.runCollectionCycleNow()
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun switchWorkspace(role: WorkspaceRole) {
        val dbRole = currentUser.value?.role ?: "CUSTOMER"
        val allowed = when (dbRole) {
            "SUPER_ADMIN", "ADMIN" -> listOf(WorkspaceRole.CUSTOMER, WorkspaceRole.LOAN_OFFICER, WorkspaceRole.ADMIN, WorkspaceRole.SUPER_ADMIN)
            "LOAN_OFFICER" -> listOf(WorkspaceRole.CUSTOMER, WorkspaceRole.LOAN_OFFICER)
            else -> listOf(WorkspaceRole.CUSTOMER)
        }
        if (role in allowed) {
            _activeWorkspace.value = role
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setNotificationPrefs(sms: Boolean, email: Boolean, inApp: Boolean) {
        viewModelScope.launch { prefsRepo.setNotificationPreferences(sms, email, inApp) }
    }

    fun sendOtp(phone: String) {
        viewModelScope.launch {
            repo.sendPhoneOtp(currentUserId, phone)
                .onSuccess { otp ->
                    _lastOtpPreview.value = otp
                    _statusBanner.value = "OTP sent via SMS to $phone (Sandbox OTP: $otp)"
                }
                .onFailure { _statusBanner.value = it.message ?: "Failed to send OTP" }
        }
    }

    fun verifyOtp(phone: String, code: String, onVerified: () -> Unit = {}) {
        viewModelScope.launch {
            repo.verifyPhoneOtp(currentUserId, phone, code)
                .onSuccess {
                    _statusBanner.value = "Phone number verified successfully."
                    onVerified()
                }
                .onFailure { _statusBanner.value = it.message ?: "Invalid OTP" }
        }
    }

    fun saveKycProfile(
        fullName: String,
        phone: String,
        nationalId: String,
        pin: String?,
        address: String,
        employmentStatus: String,
        employer: String,
        monthlyIncome: Double,
        obligations: Double,
        kinName: String,
        kinPhone: String,
        kinRelation: String,
        idFrontUri: String?,
        idBackUri: String?,
        photoUri: String?,
        referralCode: String?,
        phoneVerified: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.saveCustomerKycAndProfile(
                userId = currentUserId,
                fullName = fullName,
                phone = phone,
                nationalId = nationalId,
                securityPinOrPassword = pin,
                residentialAddress = address,
                employmentStatus = employmentStatus,
                employerOrBusinessName = employer,
                monthlyIncomeKes = monthlyIncome,
                existingObligationsKes = obligations,
                nextOfKinName = kinName,
                nextOfKinPhone = kinPhone,
                nextOfKinRelationship = kinRelation,
                idFrontUri = idFrontUri,
                idBackUri = idBackUri,
                profilePhotoUri = photoUri,
                referredByCode = referralCode,
                markPhoneVerified = phoneVerified
            ).onSuccess {
                _statusBanner.value = "KYC & customer profile saved securely."
                onDone()
            }.onFailure {
                _statusBanner.value = it.message ?: "Could not save profile."
            }
            _isBusy.value = false
        }
    }

    fun resetSecurityPin(newPin: String) {
        viewModelScope.launch {
            repo.resetSecurityPin(currentUserId, newPin)
                .onSuccess { _statusBanner.value = "Account security PIN updated." }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun submitLoanApplication(
        product: LoanProductEntity,
        amount: Double,
        durationDays: Int,
        frequency: RepaymentFrequency,
        purpose: String,
        employmentStatus: String,
        monthlyIncome: Double,
        obligations: Double,
        supportingDocUri: String?,
        agreementAccepted: Boolean,
        isTopUp: Boolean = false,
        parentLoanId: String? = null,
        onSubmitted: (LoanApplicationEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.submitLoanApplication(
                userId = currentUserId,
                product = product,
                requestedAmountKes = amount,
                durationDays = durationDays,
                frequency = frequency,
                purpose = purpose,
                employmentStatus = employmentStatus,
                monthlyIncomeKes = monthlyIncome,
                existingObligationsKes = obligations,
                supportingDocUri = supportingDocUri,
                agreementAccepted = agreementAccepted,
                isTopUp = isTopUp,
                parentLoanId = parentLoanId
            ).onSuccess { app ->
                _statusBanner.value = "${app.productName}: ${app.status} — ${app.decisionReason}"
                onSubmitted(app)
            }.onFailure {
                _statusBanner.value = it.message ?: "Failed to submit application."
            }
            _isBusy.value = false
        }
    }

    fun initiateMpesaPayment(
        loanId: String,
        phone: String,
        amount: Double,
        paymentType: String,
        onInitiated: (MpesaPaymentEntity) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.initiateMpesaStkPush(currentUserId, loanId, phone, amount, paymentType)
                .onSuccess { pay ->
                    _statusBanner.value = pay.resultDesc
                    onInitiated(pay)
                }
                .onFailure { _statusBanner.value = it.message ?: "Failed to initiate STK Push." }
            _isBusy.value = false
        }
    }

    fun verifyAndConfirmMpesaPayment(
        paymentId: String,
        receiptOverride: String? = null,
        channel: String = "MPESA_STK",
        onConfirmed: (MpesaPaymentEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.confirmVerifiedMpesaPayment(paymentId, receiptOverride, channel)
                .onSuccess { confirmed ->
                    _statusBanner.value = "Payment confirmed! Receipt: ${confirmed.mpesaReceiptNumber}"
                    onConfirmed(confirmed)
                }
                .onFailure { _statusBanner.value = it.message ?: "Payment verification failed." }
            _isBusy.value = false
        }
    }

    fun requestRestructure(loanId: String, extraDays: Int, reason: String) {
        viewModelScope.launch {
            repo.requestLoanRestructure(loanId, currentUserId, extraDays, reason)
                .onSuccess { _statusBanner.value = "Flexible repayment plan (+${extraDays} days) applied." }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repo.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repo.markAllNotificationsRead(currentUserId) }
    }

    fun submitTicket(category: String, subject: String, description: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.submitSupportTicket(currentUserId, category, subject, description)
                .onSuccess {
                    _statusBanner.value = "Support ticket submitted. Our team will respond shortly."
                    onDone()
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    // Officer & Admin actions
    fun reviewApplication(
        appId: String,
        newStatus: String,
        modifiedAmount: Double?,
        reason: String,
        disburseNow: Boolean
    ) {
        viewModelScope.launch {
            val role = effectiveStaffRole()
            repo.reviewApplicationManually(appId, currentUserId, role, newStatus, modifiedAmount, reason, disburseNow)
                .onSuccess { _statusBanner.value = "Application updated to $newStatus." }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun verifyCustomerKyc(targetUserId: String, status: String, notes: String) {
        viewModelScope.launch {
            repo.updateKycStatus(targetUserId, status, currentUserId, notes)
            _statusBanner.value = "Customer KYC marked $status."
        }
    }

    fun recordFollowUp(
        overdue: OverdueAccountEntity,
        promiseAmount: Double?,
        promiseDays: Int?,
        notes: String,
        status: String
    ) {
        viewModelScope.launch {
            repo.recordOverdueFollowUp(overdue, currentUserId, promiseAmount, promiseDays, notes, status)
            _statusBanner.value = "Recovery follow-up recorded."
        }
    }

    fun saveProduct(product: LoanProductEntity) {
        viewModelScope.launch {
            repo.saveLoanProduct(product, currentUserId)
            _statusBanner.value = "Saved loan product ${product.name}."
        }
    }

    fun suspendOrReactivateUser(targetUserId: String, suspend: Boolean, reason: String) {
        viewModelScope.launch {
            repo.toggleCustomerSuspension(targetUserId, suspend, reason, currentUserId)
            _statusBanner.value = if (suspend) "Account suspended." else "Account reactivated."
        }
    }

    fun setCustomerLimit(targetUserId: String, limitKes: Double) {
        viewModelScope.launch {
            repo.updateCustomerLimit(targetUserId, limitKes, currentUserId)
            _statusBanner.value = "Loan limit updated to ${LoanCalculatorEngine.formatKes(limitKes)}."
        }
    }

    fun assignOfficer(targetUserId: String, branch: String, code: String) {
        viewModelScope.launch {
            repo.assignLoanOfficer(targetUserId, branch, code, currentUserId)
            _statusBanner.value = "Loan Officer $code assigned to $branch."
        }
    }

    fun sendReminderBroadcast(targetUserId: String?, title: String, message: String) {
        viewModelScope.launch {
            val count = repo.sendBulkOrIndividualNotification(targetUserId, title, message, currentUserId)
            _statusBanner.value = "Dispatched notification to $count customer(s)."
        }
    }

    fun triggerAutomatedRemindersNow() {
        viewModelScope.launch {
            _isBusy.value = true
            val summary = repo.runCollectionCycleNow()
            _statusBanner.value = "Collection cycle complete: scanned ${summary.loansScanned} loans, dispatched ${summary.remindersDispatched} reminders, flagged ${summary.overdueFlagged} overdue."
            _isBusy.value = false
        }
    }

    fun updateSettings(settings: SystemSettingsEntity) {
        viewModelScope.launch {
            repo.updateSystemSettings(settings, currentUserId)
            _statusBanner.value = "System settings saved."
        }
    }

    fun respondToSupportTicket(ticket: SupportTicketEntity, response: String, status: String) {
        viewModelScope.launch {
            repo.respondToTicket(ticket, currentUserId, response, status)
            _statusBanner.value = "Ticket response saved."
        }
    }

    fun exportPdfReport(uri: Uri, title: String, subtitle: String, lines: List<String>) {
        viewModelScope.launch {
            ReportExporter.writePdfReport(appContext, uri, title, subtitle, lines)
                .onSuccess { _statusBanner.value = "PDF report exported successfully." }
                .onFailure { _statusBanner.value = it.message ?: "PDF export failed." }
        }
    }

    fun exportCsvReport(uri: Uri, headers: List<String>, rows: List<List<String>>) {
        viewModelScope.launch {
            ReportExporter.writeCsvReport(appContext, uri, headers, rows)
                .onSuccess { _statusBanner.value = "Excel/CSV report exported successfully." }
                .onFailure { _statusBanner.value = it.message ?: "CSV export failed." }
        }
    }

    private fun effectiveStaffRole(): String {
        return currentUser.value?.role ?: "CUSTOMER"
    }

    fun observeSchedulesForLoan(loanId: String) = repo.observeLoanSchedules(loanId)

    class Factory(
        private val application: Application,
        private val currentUserId: String,
        private val email: String,
        private val displayName: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = KopaSwiftDatabase.getInstance(application)
            val firestoreSync = FirestoreSyncRepository(application)
            val repo = LoanPlatformRepository(application, db, firestoreSync)
            val prefs = AppPreferencesRepository(application)
            return MainViewModel(
                appContext = application.applicationContext,
                currentUserId = currentUserId,
                userEmail = email,
                userDisplayName = displayName,
                repo = repo,
                firestoreSync = firestoreSync,
                prefsRepo = prefs
            ) as T
        }
    }
}
