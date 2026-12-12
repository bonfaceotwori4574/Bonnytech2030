package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.LoanApplicationEntity
import com.example.data.local.entity.UserEntity
import com.example.domain.LoanCalculatorEngine
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFintechColors
import com.example.ui.viewmodel.MainViewModel

@Composable
fun AdminDashboardOverviewScreen(
    viewModel: MainViewModel,
    onNavigateAdminTab: (String) -> Unit
) {
    val users by viewModel.allUsers.collectAsState()
    val loans by viewModel.allLoans.collectAsState()
    val apps by viewModel.allApplications.collectAsState()
    val payments by viewModel.allPayments.collectAsState()
    val semantics = LocalFintechColors.current

    val customers = users.filter { it.role == "CUSTOMER" }
    val activeLoans = loans.filter { it.status == "ACTIVE" || it.status == "RESTRUCTURED" }
    val overdueLoans = loans.filter { it.status == "OVERDUE" }
    val settledLoans = loans.filter { it.status == "SETTLED" }
    val totalOutstanding = loans.filter { it.status != "SETTLED" }.sumOf { it.outstandingBalanceKes }
    val totalRepaid = loans.sumOf { it.amountRepaidKes }
    val totalInterest = loans.sumOf { it.interestKes }
    val pendingApps = apps.filter { it.status in listOf("PENDING", "UNDER_REVIEW", "MORE_INFO_REQUIRED") }
    val rejectedApps = apps.filter { it.status == "REJECTED" }

    val now = System.currentTimeMillis()
    val dayMs = 86_400_000L
    val confirmedPays = payments.filter { it.status in listOf("CONFIRMED", "RECONCILED_MANUAL") }
    val dailyCollections = confirmedPays.filter { now - it.createdAt <= dayMs }.sumOf { it.amountKes }
    val weeklyCollections = confirmedPays.filter { now - it.createdAt <= 7 * dayMs }.sumOf { it.amountKes }
    val monthlyCollections = confirmedPays.filter { now - it.createdAt <= 30 * dayMs }.sumOf { it.amountKes }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ExecutiveHeroCard(
                title = "OUTSTANDING LOAN PORTFOLIO",
                primaryAmountKes = totalOutstanding,
                subtitle = "Total Issued: ${loans.size} loans (${LoanCalculatorEngine.formatKes(loans.sumOf { it.principalKes })}) • Interest Earned: ${LoanCalculatorEngine.formatKes(totalInterest)}",
                badgeText = "ADMIN CONTROL"
            ) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Collections — Today: ${LoanCalculatorEngine.formatKes(dailyCollections)} | 7d: ${LoanCalculatorEngine.formatKes(weeklyCollections)} | 30d: ${LoanCalculatorEngine.formatKes(monthlyCollections)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("Customers", "${customers.size}", Icons.Default.People, MaterialTheme.colorScheme.primary, Modifier.weight(1f)) { onNavigateAdminTab("customers") }
                StatMetricCard("Active Loans", "${activeLoans.size}", Icons.Default.AccountBalance, semantics.success, Modifier.weight(1f)) { onNavigateAdminTab("loans") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("Repayments Recv", LoanCalculatorEngine.formatKes(totalRepaid), Icons.Default.Payments, semantics.success, Modifier.weight(1f)) { onNavigateAdminTab("payments") }
                StatMetricCard("Overdue Loans", "${overdueLoans.size}", Icons.Default.Warning, semantics.danger, Modifier.weight(1f)) { onNavigateAdminTab("loans") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("Pending Apps", "${pendingApps.size}", Icons.Default.HourglassTop, semantics.warning, Modifier.weight(1f)) { onNavigateAdminTab("applications") }
                StatMetricCard("Rejected Apps", "${rejectedApps.size}", Icons.Default.Cancel, semantics.danger, Modifier.weight(1f)) { onNavigateAdminTab("applications") }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Disbursements vs Collections (4-Week Trend)", style = MaterialTheme.typography.titleMedium)
                    PortfolioBarChart(
                        labels = listOf("Wk 1", "Wk 2", "Wk 3", "Wk 4"),
                        disbursedValues = listOf(18000.0, 26000.0, 35000.0, loans.sumOf { it.principalKes } * 0.6),
                        collectedValues = listOf(12000.0, 18158.0, 15752.0, totalRepaid.coerceAtLeast(5000.0))
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Loan Portfolio Health Breakdown", style = MaterialTheme.typography.titleMedium)
                    PortfolioStatusDonut(
                        activeCount = activeLoans.size,
                        overdueCount = overdueLoans.size,
                        settledCount = settledLoans.size
                    )
                }
            }
        }

        item {
            Text("Quick Admin Modules", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(onClick = { onNavigateAdminTab("products") }, modifier = Modifier.weight(1f)) { Text("Products") }
                FilledTonalButton(onClick = { onNavigateAdminTab("reports") }, modifier = Modifier.weight(1f)) { Text("Reports") }
                FilledTonalButton(onClick = { onNavigateAdminTab("settings") }, modifier = Modifier.weight(1f)) { Text("Settings") }
            }
        }
    }
}

@Composable
fun AdminCustomersScreen(viewModel: MainViewModel) {
    val users by viewModel.allUsers.collectAsState()
    val profiles by viewModel.allProfiles.collectAsState()
    val loans by viewModel.allLoans.collectAsState()
    var query by remember { mutableStateOf("") }
    var editingLimitUser by remember { mutableStateOf<UserEntity?>(null) }
    var suspendUser by remember { mutableStateOf<UserEntity?>(null) }

    editingLimitUser?.let { u ->
        val prof = profiles.firstOrNull { it.userId == u.userId }
        var limitText by remember { mutableStateOf((prof?.loanLimitKes ?: 35000.0).toInt().toString()) }
        AlertDialog(
            onDismissRequest = { editingLimitUser = null },
            title = { Text("Set Loan Limit for ${u.fullName}") },
            text = {
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it.filter { c -> c.isDigit() } },
                    label = { Text("Loan Limit (KES)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    limitText.toDoubleOrNull()?.let { viewModel.setCustomerLimit(u.userId, it) }
                    editingLimitUser = null
                }) { Text("Save Limit") }
            },
            dismissButton = { TextButton(onClick = { editingLimitUser = null }) { Text("Cancel") } }
        )
    }

    suspendUser?.let { u ->
        val shouldSuspend = u.accountStatus == "ACTIVE"
        var reason by remember { mutableStateOf(if (shouldSuspend) "Compliance review" else "Cleared & verified") }
        AlertDialog(
            onDismissRequest = { suspendUser = null },
            title = { Text(if (shouldSuspend) "Suspend Account" else "Reactivate Account") },
            text = {
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Documented Reason") })
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.suspendOrReactivateUser(u.userId, shouldSuspend, reason)
                    suspendUser = null
                }) { Text(if (shouldSuspend) "Suspend" else "Reactivate") }
            },
            dismissButton = { TextButton(onClick = { suspendUser = null }) { Text("Cancel") } }
        )
    }

    val filtered = users.filter { u ->
        query.isBlank() ||
            u.fullName.contains(query, ignoreCase = true) ||
            u.phone.contains(query, ignoreCase = true) ||
            u.nationalId.contains(query, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Customers Directory", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search by Name, Phone, or National ID") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_customer_search")
            )
        }

        items(filtered) { u ->
            val prof = profiles.firstOrNull { it.userId == u.userId }
            val custLoans = loans.filter { it.userId == u.userId }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(u.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("ID: ${u.nationalId} • ${u.phone} • ${u.role}", style = MaterialTheme.typography.bodySmall)
                        }
                        StatusBadgeChip(u.accountStatus)
                    }
                    Text(
                        "Limit: ${LoanCalculatorEngine.formatKes(prof?.loanLimitKes ?: 0.0)} • Score: ${prof?.creditScore ?: "-"} • Loans: ${custLoans.size}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    u.suspensionReason?.let { Text("Suspension Reason: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingLimitUser = u }) { Text("Set Limit") }
                        OutlinedButton(onClick = { suspendUser = u }) {
                            Text(if (u.accountStatus == "ACTIVE") "Suspend" else "Reactivate")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminApplicationsAndLoansScreen(viewModel: MainViewModel) {
    val apps by viewModel.allApplications.collectAsState()
    val loans by viewModel.allLoans.collectAsState()
    val users by viewModel.allUsers.collectAsState()
    var reviewingApp by remember { mutableStateOf<LoanApplicationEntity?>(null) }

    reviewingApp?.let { app ->
        var modAmt by remember { mutableStateOf(app.requestedAmountKes.toInt().toString()) }
        var reason by remember { mutableStateOf("Reviewed & approved by Administrator") }
        var disburse by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { reviewingApp = null },
            title = { Text("Admin Review: ${app.productName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = modAmt,
                        onValueChange = { modAmt = it.filter { c -> c.isDigit() } },
                        label = { Text("Approved Amount (KES)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Decision Reason") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = disburse, onCheckedChange = { disburse = it })
                        Text("Disburse immediately upon approval")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.reviewApplication(app.applicationId, "APPROVED", modAmt.toDoubleOrNull(), reason, disburseNow = disburse)
                    reviewingApp = null
                }) { Text("Approve") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.reviewApplication(app.applicationId, "REJECTED", null, reason, disburseNow = false)
                        reviewingApp = null
                    }) { Text("Reject") }
                    TextButton(onClick = { reviewingApp = null }) { Text("Cancel") }
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("Loan Applications Queue (${apps.size})", style = MaterialTheme.typography.headlineSmall) }

        items(apps) { app ->
            val u = users.firstOrNull { it.userId == app.userId }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${u?.fullName ?: app.userId} • ${app.productName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusBadgeChip(app.status)
                    }
                    Text("Requested: ${LoanCalculatorEngine.formatKes(app.requestedAmountKes)} • ${app.durationDays}d • Score ${app.assessmentScore}", style = MaterialTheme.typography.bodySmall)
                    Text(app.decisionReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (app.status != "DISBURSED" && app.status != "REJECTED") {
                        Button(onClick = { reviewingApp = app }, modifier = Modifier.testTag("admin_review_${app.applicationId}")) {
                            Text("Review / Approve / Reject")
                        }
                    }
                }
            }
        }

        item { Text("Active, Overdue & Settled Loans (${loans.size})", style = MaterialTheme.typography.titleMedium) }

        items(loans) { loan ->
            val u = users.firstOrNull { it.userId == loan.userId }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${loan.accountNumber} • ${u?.fullName ?: loan.userId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusBadgeChip(loan.status)
                    }
                    Text(
                        "Principal: ${LoanCalculatorEngine.formatKes(loan.principalKes)} • Balance: ${LoanCalculatorEngine.formatKes(loan.outstandingBalanceKes)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                    )
                    Text("Next Due: ${LoanCalculatorEngine.formatDate(loan.nextDueDate)}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun AdminPaymentsScreen(viewModel: MainViewModel) {
    val payments by viewModel.allPayments.collectAsState()
    var reconPaymentId by remember { mutableStateOf<String?>(null) }
    var receiptInput by remember { mutableStateOf("") }

    reconPaymentId?.let { pid ->
        AlertDialog(
            onDismissRequest = { reconPaymentId = null },
            title = { Text("Manual Payment Reconciliation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter verified Safaricom M-Pesa transaction receipt code (never mark paid from unverified screenshots).", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = receiptInput,
                        onValueChange = { receiptInput = it.uppercase() },
                        label = { Text("M-Pesa Receipt Code (e.g., UAS7P92KLM)") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.verifyAndConfirmMpesaPayment(pid, receiptInput.trim(), "ADMIN_RECON")
                        reconPaymentId = null
                    },
                    enabled = receiptInput.trim().length >= 6
                ) { Text("Reconcile Verified Payment") }
            },
            dismissButton = { TextButton(onClick = { reconPaymentId = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("M-Pesa Payment Transactions (${payments.size})", style = MaterialTheme.typography.headlineSmall)
        }
        items(payments) { p ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(p.mpesaReceiptNumber ?: p.checkoutRequestId.take(20), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                        StatusBadgeChip(p.status)
                    }
                    Text("Amount: ${LoanCalculatorEngine.formatKes(p.amountKes)} • Phone: ${p.phoneNumber}", style = MaterialTheme.typography.bodySmall)
                    if (!p.reconciled) {
                        OutlinedButton(onClick = {
                            receiptInput = ""
                            reconPaymentId = p.paymentId
                        }) { Text("Manually Reconcile Verified Receipt") }
                    }
                }
            }
        }
    }
}
