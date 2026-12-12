package com.example.domain

import com.example.data.local.entity.CustomerProfileEntity
import com.example.data.local.entity.IdentityVerificationEntity
import com.example.data.local.entity.LoanProductEntity
import com.example.data.local.entity.SystemSettingsEntity

data class AssessmentInput(
    val profile: CustomerProfileEntity?,
    val kyc: IdentityVerificationEntity?,
    val product: LoanProductEntity,
    val requestedAmountKes: Double,
    val estimatedMonthlyInstalmentKes: Double,
    val monthlyIncomeKes: Double,
    val existingObligationsKes: Double,
    val settledLoansCount: Int,
    val activeOverdueLoansCount: Int,
    val recentApplications24h: Int,
    val settings: SystemSettingsEntity
)

data class AssessmentResult(
    val score: Int,
    val riskTier: String, // LOW, MEDIUM, HIGH
    val status: String, // APPROVED, UNDER_REVIEW, PENDING, MORE_INFO_REQUIRED, REJECTED
    val decisionType: String, // AUTO, MANUAL, PENDING
    val reason: String,
    val fraudAlertTriggered: Boolean
)

object LoanAssessmentEngine {
    fun evaluate(input: AssessmentInput): AssessmentResult {
        val kycStatus = input.kyc?.kycStatus ?: "PENDING"
        val phoneVerified = input.kyc?.phoneVerified ?: false
        val baseScore = input.profile?.creditScore ?: 600
        val customerLimit = input.profile?.loanLimitKes ?: 15000.0

        // Fraud velocity check
        if (input.recentApplications24h >= input.settings.fraudVelocityThreshold) {
            return AssessmentResult(
                score = maxOf(300, baseScore - 90),
                riskTier = "HIGH",
                status = "UNDER_REVIEW",
                decisionType = "PENDING",
                reason = "Velocity alert: ${input.recentApplications24h} loan applications submitted within 24 hours. Flagged for compliance review.",
                fraudAlertTriggered = true
            )
        }

        // Active overdue default blocks automatic approval
        if (input.activeOverdueLoansCount > 0) {
            return AssessmentResult(
                score = maxOf(300, baseScore - 110),
                riskTier = "HIGH",
                status = "REJECTED",
                decisionType = "AUTO",
                reason = "Rejected: Customer has ${input.activeOverdueLoansCount} unresolved overdue loan account(s). Clear overdue balance to qualify.",
                fraudAlertTriggered = false
            )
        }

        // KYC & phone verification check
        if (kycStatus == "REJECTED") {
            return AssessmentResult(
                score = maxOf(300, baseScore - 80),
                riskTier = "HIGH",
                status = "REJECTED",
                decisionType = "AUTO",
                reason = "Rejected: National ID verification was declined. Contact support to re-verify KYC documents.",
                fraudAlertTriggered = false
            )
        }
        if (!phoneVerified) {
            return AssessmentResult(
                score = baseScore,
                riskTier = "MEDIUM",
                status = "MORE_INFO_REQUIRED",
                decisionType = "PENDING",
                reason = "More info required: Please verify your phone number via OTP before final approval.",
                fraudAlertTriggered = false
            )
        }

        // Product boundaries check
        if (input.requestedAmountKes < input.product.minAmountKes ||
            input.requestedAmountKes > input.product.maxAmountKes
        ) {
            return AssessmentResult(
                score = baseScore,
                riskTier = "HIGH",
                status = "REJECTED",
                decisionType = "AUTO",
                reason = "Rejected: Requested amount is outside ${input.product.name} limits (${LoanCalculatorEngine.formatKes(input.product.minAmountKes)} - ${LoanCalculatorEngine.formatKes(input.product.maxAmountKes)}).",
                fraudAlertTriggered = false
            )
        }

        // Affordability / Debt-to-Income ratio
        val totalMonthlyObligation = input.existingObligationsKes + input.estimatedMonthlyInstalmentKes
        val dtiRatio = if (input.monthlyIncomeKes > 0.0) {
            totalMonthlyObligation / input.monthlyIncomeKes
        } else {
            1.0
        }

        // Compute dynamic credit assessment score
        var computedScore = baseScore
        computedScore += minOf(60, input.settledLoansCount * 20)
        if (kycStatus == "VERIFIED") computedScore += 25 else computedScore -= 30
        if (dtiRatio <= 0.30) computedScore += 30
        else if (dtiRatio > input.settings.maxDebtToIncomeRatio) computedScore -= 70
        if (input.requestedAmountKes > customerLimit) computedScore -= 45
        computedScore = computedScore.coerceIn(300, 850)

        val riskTier = when {
            computedScore >= 680 && dtiRatio <= 0.38 -> "LOW"
            computedScore >= 580 && dtiRatio <= input.settings.maxDebtToIncomeRatio -> "MEDIUM"
            else -> "HIGH"
        }

        if (input.monthlyIncomeKes < input.product.minMonthlyIncomeKes) {
            return AssessmentResult(
                score = computedScore,
                riskTier = "HIGH",
                status = "REJECTED",
                decisionType = "AUTO",
                reason = "Rejected: Declared monthly income (${LoanCalculatorEngine.formatKes(input.monthlyIncomeKes)}) is below ${input.product.name} minimum (${LoanCalculatorEngine.formatKes(input.product.minMonthlyIncomeKes)}).",
                fraudAlertTriggered = false
            )
        }

        if (dtiRatio > input.settings.maxDebtToIncomeRatio + 0.15) {
            return AssessmentResult(
                score = computedScore,
                riskTier = "HIGH",
                status = "REJECTED",
                decisionType = "AUTO",
                reason = "Rejected: Debt-to-Income ratio (${(dtiRatio * 100).toInt()}%) exceeds affordability threshold.",
                fraudAlertTriggered = false
            )
        }

        if (kycStatus != "VERIFIED") {
            return AssessmentResult(
                score = computedScore,
                riskTier = riskTier,
                status = "UNDER_REVIEW",
                decisionType = "PENDING",
                reason = "Under Review: Identity KYC verification is pending officer sign-off.",
                fraudAlertTriggered = false
            )
        }

        if (input.settings.autoApprovalEnabled &&
            computedScore >= input.settings.autoApproveMinScore &&
            computedScore >= input.product.minCreditScore &&
            input.requestedAmountKes <= input.settings.autoApproveMaxAmountKes &&
            input.requestedAmountKes <= customerLimit &&
            dtiRatio <= input.settings.maxDebtToIncomeRatio
        ) {
            return AssessmentResult(
                score = computedScore,
                riskTier = riskTier,
                status = "APPROVED",
                decisionType = "AUTO",
                reason = "Auto-approved: Verified KYC, credit score $computedScore, affordable ${(dtiRatio * 100).toInt()}% DTI within KES ${input.settings.autoApproveMaxAmountKes.toInt()} auto-limit.",
                fraudAlertTriggered = false
            )
        }

        return AssessmentResult(
            score = computedScore,
            riskTier = riskTier,
            status = "UNDER_REVIEW",
            decisionType = "PENDING",
            reason = "Routed to Loan Officer review: Amount or risk profile requires manual underwriting approval.",
            fraudAlertTriggered = false
        )
    }
}
