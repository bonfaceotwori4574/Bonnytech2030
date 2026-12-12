package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.LoanProductEntity
import com.example.domain.InterestMethod
import com.example.domain.LoanCalculatorEngine
import com.example.domain.RepaymentFrequency
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFintechColors
import com.example.ui.viewmodel.MainViewModel

@Composable
fun CustomerDashboardScreen(
    viewModel: MainViewModel,
    onNavigate: (String) -> Unit
) {
    val user by viewModel.currentUser.collectAsState()
    val profile by viewModel.currentProfile.collectAsState()
    val kyc by viewModel.currentKyc.collectAsState()
    val loans by viewModel.userLoans.collectAsState()
    val apps by viewModel.userApplications.collectAsState()
    val payments by viewModel.userPayments.collectAsState()
    val notifications by viewModel.userNotifications.collectAsState()
    val semantics = LocalFintechColors.current

    val totalBorrowed = loans.sumOf { it.principalKes }
    val totalOutstanding = loans.filter { it.status != "SETTLED" }.sumOf { it.outstandingBalanceKes }
    val totalRepaid = loans.sumOf { it.amountRepaidKes }
    val availableLimit = maxOf(0.0, (profile?.loanLimitKes ?: 35000.0) - totalOutstanding)
    val nextLoan = loans.filter { it.status != "SETTLED" }.minByOrNull { it.nextDueDate }
    val overdueLoans = loans.filter { it.status == "OVERDUE" }
    val unreadCount = notifications.count { !it.readStatus }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (profile == null || kyc?.phoneVerified != true) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = semantics.warningContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Complete Customer Registration & KYC", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Verify your phone via OTP & upload National ID to unlock instant auto-approvals.", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = { onNavigate("kyc") }, modifier = Modifier.testTag("complete_kyc_cta")) {
                            Text("Verify")
                        }
                    }
                }
            }
        }

        if (overdueLoans.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = semantics.dangerContainer)) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Late Payment Alert (${overdueLoans.size} Loan)", style = MaterialTheme.typography.titleSmall, color = semantics.danger)
                            Text(
                                "Overdue balance: ${LoanCalculatorEngine.formatKes(overdueLoans.sumOf { it.outstandingBalanceKes })}. Clear via M-Pesa to protect your credit rating.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(onClick = { onNavigate("repay") }) {
                            Text("Pay Now")
                        }
                    }
                }
            }
        }

        item {
            ExecutiveHeroCard(
                title = "OUTSTANDING LOAN BALANCE",
                primaryAmountKes = totalOutstanding,
                subtitle = if (nextLoan != null) {
                    "Next Due: ${LoanCalculatorEngine.formatKes(minOf(nextLoan.instalmentAmountKes, nextLoan.outstandingBalanceKes))} on ${LoanCalculatorEngine.formatDate(nextLoan.nextDueDate)}"
                } else {
                    "No active debt • Available limit ${LoanCalculatorEngine.formatKes(availableLimit)}"
                },
                badgeText = "${profile?.repeatBorrowerTier ?: "BRONZE"} • ${profile?.loyaltyPoints ?: 50} PTS"
            ) {
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onNavigate("apply") },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dash_apply_btn")
                    ) {
                        Icon(Icons.Default.AddCard, contentDescription = "Apply")
                        Spacer(Modifier.width(6.dp))
                        Text("Apply")
                    }
                    OutlinedButton(
                        onClick = { onNavigate("repay") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dash_repay_btn")
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = "Repay")
                        Spacer(Modifier.width(6.dp))
                        Text("Repay M-Pesa")
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMetricCard("Available Limit", LoanCalculatorEngine.formatKes(availableLimit), Icons.Default.VerifiedUser, semantics.success, Modifier.weight(1f))
                StatMetricCard("Total Borrowed", LoanCalculatorEngine.formatKes(totalBorrowed), Icons.Default.AccountBalanceWallet, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMetricCard("Total Repaid", LoanCalculatorEngine.formatKes(totalRepaid), Icons.Default.CheckCircle, semantics.success, Modifier.weight(1f))
                StatMetricCard(
                    "Unread Alerts",
                    "$unreadCount",
                    Icons.Default.NotificationsActive,
                    if (unreadCount > 0) semantics.warning else MaterialTheme.colorScheme.primary,
                    Modifier.weight(1f),
                    onClick = { onNavigate("notifications") }
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CreditScoreGauge(
                        score = profile?.creditScore ?: 650,
                        tier = profile?.repeatBorrowerTier ?: "BRONZE"
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Internal Credit Rating", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Welcome, ${user?.fullName ?: "Customer"}. On-time M-Pesa repayments increase your limit and repeat borrower loyalty tier.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Latest Application: ${apps.firstOrNull()?.status ?: "None"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Text("Quick Shortcuts", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val shortcuts = listOf(
                Triple("Apply Loan", Icons.Default.RequestQuote, "apply"),
                Triple("Repay Loan", Icons.Default.PhoneAndroid, "repay"),
                Triple("My Loans", Icons.Default.CreditScore, "loans"),
                Triple("History", Icons.Default.ReceiptLong, "history"),
                Triple("Calculator", Icons.Default.Calculate, "calculator"),
                Triple("Alerts ($unreadCount)", Icons.Default.Notifications, "notifications"),
                Triple("Support", Icons.Default.SupportAgent, "support"),
                Triple("My Profile", Icons.Default.Person, "profile")
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shortcuts.chunked(4).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { (title, icon, route) ->
                            ShortcutTile(title, icon, Modifier.weight(1f)) { onNavigate(route) }
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Payment Activity", style = MaterialTheme.typography.titleMedium)
        }

        if (payments.isEmpty()) {
            item { EmptyStateCard("No Payments Yet", "Your M-Pesa STK Push repayments and receipts will appear here.") }
        } else {
            items(payments.take(4)) { pay ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(pay.mpesaReceiptNumber ?: pay.checkoutRequestId.take(16), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                            Text("${pay.phoneNumber} • ${LoanCalculatorEngine.formatDateTime(pay.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(LoanCalculatorEngine.formatKes(pay.amountKes), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                            StatusBadgeChip(pay.status)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .heightIn(min = 76.dp)
            .clickable(onClick = onClick)
            .testTag("shortcut_${label.lowercase().replace(' ', '_')}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(8.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
fun ApplyLoanScreen(
    viewModel: MainViewModel,
    initialAmount: Double? = null,
    initialDays: Int? = null,
    initialFreq: RepaymentFrequency? = null,
    onApplied: () -> Unit
) {
    val products by viewModel.activeProducts.collectAsState()
    val profile by viewModel.currentProfile.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()

    var selectedProduct by remember(products) { mutableStateOf<LoanProductEntity?>(products.firstOrNull()) }
    LaunchedEffect(products) { if (selectedProduct == null) selectedProduct = products.firstOrNull() }

    val prod = selectedProduct
    var amountText by remember(prod) {
        mutableStateOf((initialAmount ?: prod?.minAmountKes ?: 10000.0).toInt().toString())
    }
    var durationDays by remember(prod) {
        mutableIntStateOf((initialDays ?: prod?.minDurationDays ?: 30).coerceIn(prod?.minDurationDays ?: 7, prod?.maxDurationDays ?: 365))
    }
    var frequency by remember { mutableStateOf(initialFreq ?: RepaymentFrequency.MONTHLY) }
    var purpose by remember { mutableStateOf("Working capital & household needs") }
    var empStatus by remember(profile) { mutableStateOf(profile?.employmentStatus ?: "EMPLOYED") }
    var incomeText by remember(profile) { mutableStateOf((profile?.monthlyIncomeKes ?: 45000.0).toInt().toString()) }
    var obligationsText by remember(profile) { mutableStateOf((profile?.existingObligationsKes ?: 5000.0).toInt().toString()) }
    var docUri by remember { mutableStateOf<String?>(null) }
    var agreementAccepted by remember { mutableStateOf(false) }
    var showAgreementDialog by remember { mutableStateOf(false) }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let { docUri = it.toString() }
    }

    val amount = amountText.toDoubleOrNull() ?: 10000.0
    val method = InterestMethod.entries.firstOrNull { it.name == prod?.interestMethod } ?: InterestMethod.REDUCING_BALANCE
    val calc = remember(prod, amount, durationDays, frequency) {
        LoanCalculatorEngine.calculate(
            principalKes = amount,
            annualInterestRatePercent = prod?.annualInterestRatePercent ?: 15.0,
            processingFeePercent = prod?.processingFeePercent ?: 2.5,
            durationDays = durationDays,
            method = method,
            frequency = frequency
        )
    }

    if (showAgreementDialog && prod != null) {
        AlertDialog(
            onDismissRequest = { showAgreementDialog = false },
            title = { Text("KopaSwift Digital Loan Agreement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Product: ${prod.name} (${method.label})")
                    Text("Principal: ${LoanCalculatorEngine.formatKes(calc.principalKes)}")
                    Text("Interest (${prod.annualInterestRatePercent}% p.a.): ${LoanCalculatorEngine.formatKes(calc.interestKes)}")
                    Text("Processing Fee (${prod.processingFeePercent}%): ${LoanCalculatorEngine.formatKes(calc.processingFeeKes)}")
                    Text("Total Repayable: ${LoanCalculatorEngine.formatKes(calc.totalRepayableKes)}", fontWeight = FontWeight.Bold)
                    Text("Instalments: ${calc.instalmentCount} x ${LoanCalculatorEngine.formatKes(calc.instalmentAmountKes)} (${frequency.label})")
                    Text("First Due Date: ${calc.schedule.firstOrNull()?.let { LoanCalculatorEngine.formatDate(it.dueDateMillis) } ?: "-"}")
                    Text("Late Penalty: ${prod.latePenaltyPercentPerDay}% per day on overdue amount.")
                }
            },
            confirmButton = {
                Button(onClick = {
                    agreementAccepted = true
                    showAgreementDialog = false
                }) { Text("Accept Terms") }
            },
            dismissButton = {
                TextButton(onClick = { showAgreementDialog = false }) { Text("Close") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Apply for a Loan", style = MaterialTheme.typography.headlineSmall)
            Text("Select a configurable loan product and review your schedule", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                products.forEach { p ->
                    val selected = p.productId == prod?.productId
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selectedProduct = p },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${p.annualInterestRatePercent}% p.a.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                "${LoanCalculatorEngine.formatKes(p.minAmountKes)} - ${LoanCalculatorEngine.formatKes(p.maxAmountKes)} • ${p.minDurationDays}-${p.maxDurationDays} days",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        if (prod != null) {
            item {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                            label = { Text("Requested Amount (KES)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("apply_amount_input")
                        )

                        Text("Duration: $durationDays days (${prod.minDurationDays}-${prod.maxDurationDays} days)", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = durationDays.toFloat().coerceIn(prod.minDurationDays.toFloat(), prod.maxDurationDays.toFloat()),
                            onValueChange = { durationDays = it.toInt() },
                            valueRange = prod.minDurationDays.toFloat()..prod.maxDurationDays.toFloat().coerceAtLeast(prod.minDurationDays.toFloat() + 1f)
                        )

                        Text("Repayment Frequency", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RepaymentFrequency.entries.forEach { f ->
                                FilterChip(selected = frequency == f, onClick = { frequency = f }, label = { Text(f.label) })
                            }
                        }

                        OutlinedTextField(
                            value = purpose,
                            onValueChange = { purpose = it },
                            label = { Text("Purpose of Loan") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = incomeText,
                                onValueChange = { incomeText = it.filter { c -> c.isDigit() } },
                                label = { Text("Monthly Income") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = obligationsText,
                                onValueChange = { obligationsText = it.filter { c -> c.isDigit() } },
                                label = { Text("Existing Obligations") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedButton(
                            onClick = { docPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = "Supporting Doc")
                            Spacer(Modifier.width(6.dp))
                            Text(if (docUri != null) "Supporting Document Attached" else "Attach Supporting Document (Optional)")
                        }
                    }
                }
            }

            item {
                ExecutiveHeroCard(
                    title = "LOAN SUMMARY & SCHEDULE PREVIEW",
                    primaryAmountKes = calc.totalRepayableKes,
                    subtitle = "${calc.instalmentCount} ${frequency.label} instalments of ${LoanCalculatorEngine.formatKes(calc.instalmentAmountKes)}",
                    badgeText = method.label
                ) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Interest: ${LoanCalculatorEngine.formatKes(calc.interestKes)}  |  Fee: ${LoanCalculatorEngine.formatKes(calc.processingFeeKes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            item {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = agreementAccepted,
                                onCheckedChange = { agreementAccepted = it },
                                modifier = Modifier.testTag("accept_agreement_checkbox")
                            )
                            Text(
                                "I have reviewed and accept the Loan Agreement & Repayment Schedule.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f).clickable { showAgreementDialog = true }
                            )
                            TextButton(onClick = { showAgreementDialog = true }) { Text("View Terms") }
                        }

                        Button(
                            onClick = {
                                viewModel.submitLoanApplication(
                                    product = prod,
                                    amount = amount,
                                    durationDays = durationDays,
                                    frequency = frequency,
                                    purpose = purpose,
                                    employmentStatus = empStatus,
                                    monthlyIncome = incomeText.toDoubleOrNull() ?: 45000.0,
                                    obligations = obligationsText.toDoubleOrNull() ?: 0.0,
                                    supportingDocUri = docUri,
                                    agreementAccepted = agreementAccepted,
                                    onSubmitted = { onApplied() }
                                )
                            },
                            enabled = !isBusy && agreementAccepted,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("submit_loan_button")
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Submit Application")
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBusy) "Assessing..." else "Submit Loan Application")
                        }
                    }
                }
            }
        }
    }
}
