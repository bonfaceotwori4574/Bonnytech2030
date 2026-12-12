package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.InterestMethod
import com.example.domain.LoanCalculatorEngine
import com.example.domain.RepaymentFrequency
import com.example.ui.components.ExecutiveHeroCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFintechColors

@Composable
fun LoanCalculatorScreen(
    modifier: Modifier = Modifier,
    onApplyWithEstimate: ((amount: Double, days: Int, freq: RepaymentFrequency) -> Unit)? = null
) {
    var amountText by remember { mutableStateOf("25000") }
    var rateText by remember { mutableStateOf("15.0") }
    var feeText by remember { mutableStateOf("2.5") }
    var durationDays by remember { mutableIntStateOf(60) }
    var method by remember { mutableStateOf(InterestMethod.REDUCING_BALANCE) }
    var frequency by remember { mutableStateOf(RepaymentFrequency.MONTHLY) }

    val amount = amountText.toDoubleOrNull()?.coerceIn(500.0, 500000.0) ?: 25000.0
    val rate = rateText.toDoubleOrNull()?.coerceIn(0.0, 120.0) ?: 15.0
    val fee = feeText.toDoubleOrNull()?.coerceIn(0.0, 15.0) ?: 2.5

    val result = remember(amount, rate, fee, durationDays, method, frequency) {
        LoanCalculatorEngine.calculate(
            principalKes = amount,
            annualInterestRatePercent = rate,
            processingFeePercent = fee,
            durationDays = durationDays,
            method = method,
            frequency = frequency
        )
    }
    val semantics = LocalFintechColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ExecutiveHeroCard(
                title = "ESTIMATED ${frequency.label.uppercase()} INSTALMENT",
                primaryAmountKes = result.instalmentAmountKes,
                subtitle = "Total Repayable: ${LoanCalculatorEngine.formatKes(result.totalRepayableKes)} across ${result.instalmentCount} instalment(s)",
                badgeText = method.label
            ) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Principal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f))
                        Text(LoanCalculatorEngine.formatKes(result.principalKes), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = MaterialTheme.colorScheme.onPrimary)
                    }
                    Column {
                        Text("Interest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f))
                        Text(LoanCalculatorEngine.formatKes(result.interestKes), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = MaterialTheme.colorScheme.onPrimary)
                    }
                    Column {
                        Text("Processing Fee", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f))
                        Text(LoanCalculatorEngine.formatKes(result.processingFeeKes), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Calculate, contentDescription = "Calculator", tint = MaterialTheme.colorScheme.primary)
                        Text("Configure Loan Terms", style = MaterialTheme.typography.titleMedium)
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Loan Amount (KES)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("calc_amount_input")
                    )

                    Slider(
                        value = amount.toFloat(),
                        onValueChange = { amountText = it.toInt().toString() },
                        valueRange = 1000f..500000f
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Annual Rate (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = feeText,
                            onValueChange = { feeText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Fee (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Duration: $durationDays Days", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = durationDays.toFloat(),
                        onValueChange = { durationDays = it.toInt().coerceAtLeast(7) },
                        valueRange = 7f..365f
                    )

                    Text("Interest Method", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InterestMethod.entries.forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.label) },
                                modifier = Modifier.testTag("calc_method_${m.name.lowercase()}")
                            )
                        }
                    }

                    Text("Repayment Frequency", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RepaymentFrequency.entries.forEach { f ->
                            FilterChip(
                                selected = frequency == f,
                                onClick = { frequency = f },
                                label = { Text(f.label) }
                            )
                        }
                    }

                    Surface(
                        color = semantics.successContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = "Disclosure", tint = semantics.success)
                            Text(
                                text = "Full Fee Disclosure: Effective APR ${result.effectiveAprPercent}%. Zero hidden charges. Processing fee (${fee}%) & interest are itemized upfront per CBK Digital Credit Providers Regulations.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (onApplyWithEstimate != null) {
                        Button(
                            onClick = { onApplyWithEstimate(amount, durationDays, frequency) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calc_apply_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Apply")
                            Spacer(Modifier.width(8.dp))
                            Text("Apply with These Terms")
                        }
                    }
                }
            }
        }

        item {
            Text("Repayment Schedule Preview", style = MaterialTheme.typography.titleMedium)
        }

        items(result.schedule) { line ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Instalment #${line.instalmentNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Due: ${LoanCalculatorEngine.formatDate(line.dueDateMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Principal ${LoanCalculatorEngine.formatKes(line.principalDueKes)} • Int ${LoanCalculatorEngine.formatKes(line.interestDueKes)} • Fee ${LoanCalculatorEngine.formatKes(line.feeDueKes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = LoanCalculatorEngine.formatKes(line.totalDueKes),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
