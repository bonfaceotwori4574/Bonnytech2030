package com.example.domain

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.round

enum class InterestMethod(val label: String) {
    FLAT_RATE("Flat Rate"),
    REDUCING_BALANCE("Reducing Balance")
}

enum class RepaymentFrequency(val label: String, val periodDays: Int) {
    WEEKLY("Weekly", 7),
    BIWEEKLY("Bi-Weekly", 14),
    MONTHLY("Monthly", 30)
}

data class ScheduleLine(
    val instalmentNumber: Int,
    val dueDateMillis: Long,
    val principalDueKes: Double,
    val interestDueKes: Double,
    val feeDueKes: Double,
    val totalDueKes: Double,
    val remainingPrincipalKes: Double
)

data class LoanCalculationResult(
    val principalKes: Double,
    val interestKes: Double,
    val processingFeeKes: Double,
    val totalRepayableKes: Double,
    val instalmentAmountKes: Double,
    val instalmentCount: Int,
    val effectiveAprPercent: Double,
    val method: InterestMethod,
    val frequency: RepaymentFrequency,
    val schedule: List<ScheduleLine>
)

data class EarlySettlementQuote(
    val remainingPrincipalAndFeesKes: Double,
    val unearnedInterestDiscountKes: Double,
    val netPayoffKes: Double
)

object LoanCalculatorEngine {
    private const val DAY_MS = 86_400_000L

    fun calculate(
        principalKes: Double,
        annualInterestRatePercent: Double,
        processingFeePercent: Double,
        durationDays: Int,
        method: InterestMethod,
        frequency: RepaymentFrequency,
        startMillis: Long = System.currentTimeMillis()
    ): LoanCalculationResult {
        val safePrincipal = max(100.0, principalKes)
        val safeDays = max(1, durationDays)
        val periodDays = frequency.periodDays
        val instalmentCount = max(1, ceil(safeDays.toDouble() / periodDays.toDouble()).toInt())

        val processingFee = round2(safePrincipal * (processingFeePercent / 100.0))
        val annualRate = max(0.0, annualInterestRatePercent) / 100.0
        val years = safeDays / 365.0
        val periodsPerYear = 365.0 / periodDays.toDouble()
        val periodicRate = annualRate / periodsPerYear

        val lines = mutableListOf<ScheduleLine>()
        var totalInterest = 0.0

        when (method) {
            InterestMethod.FLAT_RATE -> {
                totalInterest = round2(safePrincipal * annualRate * years)
                val basePrincipalPerPeriod = round2(safePrincipal / instalmentCount)
                val baseInterestPerPeriod = round2(totalInterest / instalmentCount)
                val baseFeePerPeriod = round2(processingFee / instalmentCount)

                var remainingPrincipal = safePrincipal
                var accPrincipal = 0.0
                var accInterest = 0.0
                var accFee = 0.0

                for (i in 1..instalmentCount) {
                    val isLast = i == instalmentCount
                    val p = if (isLast) round2(safePrincipal - accPrincipal) else basePrincipalPerPeriod
                    val intr = if (isLast) round2(totalInterest - accInterest) else baseInterestPerPeriod
                    val fee = if (isLast) round2(processingFee - accFee) else baseFeePerPeriod
                    accPrincipal += p
                    accInterest += intr
                    accFee += fee
                    remainingPrincipal = max(0.0, round2(remainingPrincipal - p))

                    lines += ScheduleLine(
                        instalmentNumber = i,
                        dueDateMillis = startMillis + (i.toLong() * periodDays * DAY_MS),
                        principalDueKes = p,
                        interestDueKes = intr,
                        feeDueKes = fee,
                        totalDueKes = round2(p + intr + fee),
                        remainingPrincipalKes = remainingPrincipal
                    )
                }
            }

            InterestMethod.REDUCING_BALANCE -> {
                val baseFeePerPeriod = round2(processingFee / instalmentCount)
                var remainingPrincipal = safePrincipal
                var accFee = 0.0

                val pmt = if (periodicRate <= 0.0) {
                    safePrincipal / instalmentCount
                } else {
                    val factor = (1.0 + periodicRate).pow(instalmentCount)
                    safePrincipal * (periodicRate * factor) / (factor - 1.0)
                }

                for (i in 1..instalmentCount) {
                    val isLast = i == instalmentCount
                    val intr = round2(remainingPrincipal * periodicRate)
                    val p = if (isLast) {
                        round2(remainingPrincipal)
                    } else {
                        round2(minOf(remainingPrincipal, pmt - intr))
                    }
                    val fee = if (isLast) round2(processingFee - accFee) else baseFeePerPeriod
                    accFee += fee
                    totalInterest = round2(totalInterest + intr)
                    remainingPrincipal = max(0.0, round2(remainingPrincipal - p))

                    lines += ScheduleLine(
                        instalmentNumber = i,
                        dueDateMillis = startMillis + (i.toLong() * periodDays * DAY_MS),
                        principalDueKes = p,
                        interestDueKes = intr,
                        feeDueKes = fee,
                        totalDueKes = round2(p + intr + fee),
                        remainingPrincipalKes = remainingPrincipal
                    )
                }
            }
        }

        val totalRepayable = round2(safePrincipal + totalInterest + processingFee)
        val firstInstalment = lines.firstOrNull()?.totalDueKes ?: totalRepayable
        val effectiveApr = if (safePrincipal > 0.0 && years > 0.0) {
            round2(((totalInterest + processingFee) / safePrincipal) / years * 100.0)
        } else {
            annualInterestRatePercent
        }

        return LoanCalculationResult(
            principalKes = round2(safePrincipal),
            interestKes = round2(totalInterest),
            processingFeeKes = processingFee,
            totalRepayableKes = totalRepayable,
            instalmentAmountKes = firstInstalment,
            instalmentCount = instalmentCount,
            effectiveAprPercent = effectiveApr,
            method = method,
            frequency = frequency,
            schedule = lines
        )
    }

    fun calculateEarlySettlement(
        outstandingBalanceKes: Double,
        totalInterestKes: Double,
        totalPayableKes: Double,
        amountRepaidKes: Double,
        discountPercentOnRemainingInterest: Double
    ): EarlySettlementQuote {
        if (outstandingBalanceKes <= 0.0) {
            return EarlySettlementQuote(0.0, 0.0, 0.0)
        }
        val unpaidRatio = (outstandingBalanceKes / max(1.0, totalPayableKes)).coerceIn(0.0, 1.0)
        val estimatedRemainingInterest = totalInterestKes * unpaidRatio
        val discount = round2(estimatedRemainingInterest * (discountPercentOnRemainingInterest / 100.0))
        val netPayoff = max(0.0, round2(outstandingBalanceKes - discount))
        return EarlySettlementQuote(
            remainingPrincipalAndFeesKes = round2(outstandingBalanceKes),
            unearnedInterestDiscountKes = discount,
            netPayoffKes = netPayoff
        )
    }

    fun round2(value: Double): Double = round(value * 100.0) / 100.0

    fun formatKes(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
        }
        return "KES ${nf.format(round2(amount))}"
    }

    fun formatDate(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))

    fun formatDateTime(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(millis))
}
