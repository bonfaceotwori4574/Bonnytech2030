package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FsUserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val nationalId: String = "",
    val role: String = "CUSTOMER",
    val accountStatus: String = "ACTIVE",
    val suspensionReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "userId" to userId,
            "fullName" to fullName,
            "email" to email,
            "phone" to phone,
            "nationalId" to nationalId,
            "role" to role,
            "accountStatus" to accountStatus,
            "suspensionReason" to suspensionReason,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FsCustomerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val residentialAddress: String = "",
    val employmentStatus: String = "",
    val employerOrBusinessName: String = "",
    val monthlyIncomeKes: Double = 0.0,
    val existingObligationsKes: Double = 0.0,
    val nextOfKinName: String = "",
    val nextOfKinPhone: String = "",
    val nextOfKinRelationship: String = "",
    val creditScore: Long = 650L,
    val loanLimitKes: Double = 35000.0,
    val loyaltyPoints: Long = 50L,
    val referralCode: String = "",
    val kycStatus: String = "PENDING",
    val phoneVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "residentialAddress" to residentialAddress,
        "employmentStatus" to employmentStatus,
        "employerOrBusinessName" to employerOrBusinessName,
        "monthlyIncomeKes" to monthlyIncomeKes,
        "existingObligationsKes" to existingObligationsKes,
        "nextOfKinName" to nextOfKinName,
        "nextOfKinPhone" to nextOfKinPhone,
        "nextOfKinRelationship" to nextOfKinRelationship,
        "creditScore" to creditScore,
        "loanLimitKes" to loanLimitKes,
        "loyaltyPoints" to loyaltyPoints,
        "referralCode" to referralCode,
        "kycStatus" to kycStatus,
        "phoneVerified" to phoneVerified,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FsLoanApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val requestedAmountKes: Double = 0.0,
    val approvedAmountKes: Double? = null,
    val durationDays: Long = 30L,
    val repaymentFrequency: String = "MONTHLY",
    val interestMethod: String = "REDUCING_BALANCE",
    val purpose: String = "",
    val calculatedTotalRepayableKes: Double = 0.0,
    val assessmentScore: Long = 0L,
    val status: String = "PENDING",
    val decisionType: String = "PENDING",
    val decisionReason: String = "",
    val agreementAccepted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "userId" to userId,
            "productId" to productId,
            "productName" to productName,
            "requestedAmountKes" to requestedAmountKes,
            "approvedAmountKes" to approvedAmountKes,
            "durationDays" to durationDays,
            "repaymentFrequency" to repaymentFrequency,
            "interestMethod" to interestMethod,
            "purpose" to purpose,
            "calculatedTotalRepayableKes" to calculatedTotalRepayableKes,
            "assessmentScore" to assessmentScore,
            "status" to status,
            "decisionType" to decisionType,
            "decisionReason" to decisionReason,
            "agreementAccepted" to agreementAccepted,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FsApprovedLoan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val applicationId: String = "",
    val accountNumber: String = "",
    val productName: String = "",
    val principalKes: Double = 0.0,
    val totalPayableKes: Double = 0.0,
    val amountRepaidKes: Double = 0.0,
    val outstandingBalanceKes: Double = 0.0,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "applicationId" to applicationId,
        "accountNumber" to accountNumber,
        "productName" to productName,
        "principalKes" to principalKes,
        "totalPayableKes" to totalPayableKes,
        "amountRepaidKes" to amountRepaidKes,
        "outstandingBalanceKes" to outstandingBalanceKes,
        "status" to status,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FsMpesaPayment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val loanId: String = "",
    val phoneNumber: String = "",
    val amountKes: Double = 0.0,
    val checkoutRequestId: String = "",
    val mpesaReceiptNumber: String? = null,
    val status: String = "STK_INITIATED",
    val paymentType: String = "INSTALMENT",
    val reconciled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "userId" to userId,
            "loanId" to loanId,
            "phoneNumber" to phoneNumber,
            "amountKes" to amountKes,
            "checkoutRequestId" to checkoutRequestId,
            "mpesaReceiptNumber" to mpesaReceiptNumber,
            "status" to status,
            "paymentType" to paymentType,
            "reconciled" to reconciled,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FsNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val title: String = "",
    val message: String = "",
    val readStatus: Boolean = false,
    val dedupKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "category" to category,
        "title" to title,
        "message" to message,
        "readStatus" to readStatus,
        "dedupKey" to dedupKey,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FsSupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val subject: String = "",
    val description: String = "",
    val status: String = "OPEN",
    val adminResponse: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "userId" to userId,
            "category" to category,
            "subject" to subject,
            "description" to description,
            "status" to status,
            "adminResponse" to adminResponse,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}
