package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserNotifications(userId: String): Flow<List<FsNotification>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FsNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserLoanApplications(userId: String): Flow<List<FsLoanApplication>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "loan_applications"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FsLoanApplication::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserAccount(account: FsUserAccount): Result<Unit> {
        val path = "users/${account.userId}"
        return try {
            val uid = requireUserId()
            check(uid == account.userId) { "Refusing cross-user account write." }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(account.copy(role = "CUSTOMER", accountStatus = "ACTIVE").toCreateMap()).await()
            } else {
                ref.update(
                    mapOf(
                        "fullName" to account.fullName,
                        "phone" to account.phone,
                        "nationalId" to account.nationalId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertCustomerProfile(profile: FsCustomerProfile): Result<Unit> {
        val path = "users/${profile.userId}/profiles/default"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId) { "Refusing cross-user profile write." }
            val ref = db.collection("users").document(uid).collection("profiles").document("default")
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(profile.copy(kycStatus = "PENDING").toCreateMap()).await()
            } else {
                ref.update(
                    mapOf(
                        "residentialAddress" to profile.residentialAddress,
                        "employmentStatus" to profile.employmentStatus,
                        "employerOrBusinessName" to profile.employerOrBusinessName,
                        "monthlyIncomeKes" to profile.monthlyIncomeKes,
                        "existingObligationsKes" to profile.existingObligationsKes,
                        "nextOfKinName" to profile.nextOfKinName,
                        "nextOfKinPhone" to profile.nextOfKinPhone,
                        "nextOfKinRelationship" to profile.nextOfKinRelationship,
                        "phoneVerified" to profile.phoneVerified,
                        "loyaltyPoints" to profile.loyaltyPoints,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncLoanApplication(appId: String, app: FsLoanApplication): Result<Unit> {
        val path = "loan_applications/$appId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("loan_applications").document(appId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                check(uid == app.userId) { "Refusing cross-user loan application write." }
                ref.set(app.toCreateMap()).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "status" to app.status,
                    "agreementAccepted" to app.agreementAccepted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncApprovedLoan(loanId: String, loan: FsApprovedLoan): Result<Unit> {
        val path = "approved_loans/$loanId"
        return try {
            requireUserId()
            val ref = db.collection("approved_loans").document(loanId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(loan.toCreateMap()).await()
            } else {
                ref.update(
                    mapOf(
                        "amountRepaidKes" to loan.amountRepaidKes,
                        "outstandingBalanceKes" to loan.outstandingBalanceKes,
                        "status" to loan.status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncMpesaPayment(paymentId: String, payment: FsMpesaPayment): Result<Unit> {
        val path = "mpesa_payments/$paymentId"
        return try {
            requireUserId()
            val ref = db.collection("mpesa_payments").document(paymentId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(payment.toCreateMap()).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "status" to payment.status,
                    "reconciled" to payment.reconciled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                payment.mpesaReceiptNumber?.let { updates["mpesaReceiptNumber"] = it }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncNotification(notifId: String, notif: FsNotification): Result<Unit> {
        val path = "users/${notif.userId}/notifications/$notifId"
        return try {
            val uid = requireUserId()
            if (uid != notif.userId) return Result.success(Unit)
            val ref = db.collection("users").document(uid).collection("notifications").document(notifId)
            ref.set(notif.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncSupportTicket(ticketId: String, ticket: FsSupportTicket): Result<Unit> {
        val path = "support_tickets/$ticketId"
        return try {
            requireUserId()
            val ref = db.collection("support_tickets").document(ticketId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(ticket.toCreateMap()).await()
            } else {
                ref.update(
                    mapOf(
                        "description" to ticket.description,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
