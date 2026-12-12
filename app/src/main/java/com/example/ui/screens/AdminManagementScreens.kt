package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.example.data.local.entity.LoanProductEntity
import com.example.domain.LoanCalculatorEngine
import com.example.ui.components.StatusBadgeChip
import com.example.ui.viewmodel.MainViewModel
import java.util.UUID

@Composable
fun AdminProductsAndOfficersScreen(viewModel: MainViewModel) {
    val products by viewModel.allProducts.collectAsState()
    val officers by viewModel.allOfficers.collectAsState()
    val users by viewModel.allUsers.collectAsState()
    var editingProduct by remember { mutableStateOf<LoanProductEntity?>(null) }

    editingProduct?.let { prod ->
        var name by remember { mutableStateOf(prod.name) }
        var rate by remember { mutableStateOf(prod.annualInterestRatePercent.toString()) }
        var fee by remember { mutableStateOf(prod.processingFeePercent.toString()) }
        var maxAmt by remember { mutableStateOf(prod.maxAmountKes.toInt().toString()) }
        var maxDays by remember { mutableStateOf(prod.maxDurationDays.toString()) }
        var method by remember { mutableStateOf(prod.interestMethod) }

        AlertDialog(
            onDismissRequest = { editingProduct = null },
            title = { Text("Configure Loan Product") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Rate %") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        OutlinedTextField(value = fee, onValueChange = { fee = it }, label = { Text("Fee %") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = maxAmt, onValueChange = { maxAmt = it }, label = { Text("Max KES") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        OutlinedTextField(value = maxDays, onValueChange = { maxDays = it }, label = { Text("Max Days") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("FLAT_RATE", "REDUCING_BALANCE").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.replace('_', ' ')) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveProduct(
                        prod.copy(
                            name = name,
                            annualInterestRatePercent = rate.toDoubleOrNull() ?: prod.annualInterestRatePercent,
                            processingFeePercent = fee.toDoubleOrNull() ?: prod.processingFeePercent,
                            maxAmountKes = maxAmt.toDoubleOrNull() ?: prod.maxAmountKes,
                            maxDurationDays = maxDays.toIntOrNull() ?: prod.maxDurationDays,
                            interestMethod = method
                        )
                    )
                    editingProduct = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingProduct = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Loan Products (${products.size})", style = MaterialTheme.typography.headlineSmall)
                Button(onClick = {
                    editingProduct = LoanProductEntity(
                        productId = "prod_${UUID.randomUUID().toString().take(8)}",
                        name = "Agri-Business Loan",
                        description = "Seasonal farm input & dairy financing",
                        minAmountKes = 5000.0,
                        maxAmountKes = 250000.0,
                        minDurationDays = 30,
                        maxDurationDays = 360,
                        annualInterestRatePercent = 13.5,
                        processingFeePercent = 2.0,
                        interestMethod = "REDUCING_BALANCE",
                        allowedFrequencies = "MONTHLY",
                        minCreditScore = 620,
                        minMonthlyIncomeKes = 20000.0,
                        latePenaltyPercentPerDay = 0.4
                    )
                }) { Text("+ Add") }
            }
        }

        items(products) { p ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${p.annualInterestRatePercent}% p.a. • Fee ${p.processingFeePercent}% • ${p.interestMethod}", style = MaterialTheme.typography.bodySmall)
                        Text("Max ${LoanCalculatorEngine.formatKes(p.maxAmountKes)} • ${p.minDurationDays}-${p.maxDurationDays} days", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = { editingProduct = p }) { Text("Edit") }
                }
            }
        }

        item { Text("Loan Officers & Branches (${officers.size})", style = MaterialTheme.typography.titleMedium) }

        items(officers) { off ->
            val u = users.firstOrNull { it.userId == off.userId }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("${u?.fullName ?: off.userId} (${off.employeeCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Branch: ${off.branchName} • Assigned: ${off.assignedCustomersCount} • Recovered: ${LoanCalculatorEngine.formatKes(off.recoveredAmountKes)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun AdminNotificationsAndReportsScreen(viewModel: MainViewModel) {
    val loans by viewModel.allLoans.collectAsState()
    val payments by viewModel.allPayments.collectAsState()
    val users by viewModel.allUsers.collectAsState()
    val smsLogs by viewModel.smsLogs.collectAsState()
    val emailLogs by viewModel.emailLogs.collectAsState()
    val tickets by viewModel.allTickets.collectAsState()

    var bulkTitle by remember { mutableStateOf("Upcoming Repayment Reminder") }
    var bulkMessage by remember { mutableStateOf("Hello, kindly ensure your KopaSwift loan instalment is settled on time via M-Pesa Paybill 174379. Thank you.") }
    var selectedReport by remember { mutableStateOf("Loan Portfolio Performance") }
    var statusFilter by remember { mutableStateOf("ALL") }

    val reportTypes = listOf(
        "Daily Loan Disbursement Report",
        "Monthly Loan Disbursement Report",
        "Repayment Report",
        "Outstanding Loan Report",
        "Overdue Loan Report",
        "Customer Registration Report",
        "Interest Income Report",
        "Loan Officer Performance Report",
        "Loan Portfolio Performance"
    )

    val filteredLoans = loans.filter { statusFilter == "ALL" || it.status == statusFilter }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val lines = listOf(
                "Report Type: $selectedReport",
                "Status Filter: $statusFilter",
                "Total Customers: ${users.count { it.role == "CUSTOMER" }}",
                "Total Loans Listed: ${filteredLoans.size}",
                "Total Principal: ${LoanCalculatorEngine.formatKes(filteredLoans.sumOf { it.principalKes })}",
                "Total Repaid: ${LoanCalculatorEngine.formatKes(filteredLoans.sumOf { it.amountRepaidKes })}",
                "Total Outstanding: ${LoanCalculatorEngine.formatKes(filteredLoans.sumOf { it.outstandingBalanceKes })}",
                "Total Interest Earned: ${LoanCalculatorEngine.formatKes(filteredLoans.sumOf { it.interestKes })}",
                "--- Records ---"
            ) + filteredLoans.map {
                "${it.accountNumber} | ${it.productName} | ${it.status} | Prin: ${it.principalKes.toInt()} | Bal: ${it.outstandingBalanceKes.toInt()}"
            }
            viewModel.exportPdfReport(uri, "KopaSwift $selectedReport", "Generated ${LoanCalculatorEngine.formatDateTime(System.currentTimeMillis())}", lines)
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val headers = listOf("Account", "Product", "Status", "Principal_KES", "Interest_KES", "Repaid_KES", "Outstanding_KES", "Next_Due")
            val rows = filteredLoans.map {
                listOf(
                    it.accountNumber, it.productName, it.status,
                    it.principalKes.toString(), it.interestKes.toString(),
                    it.amountRepaidKes.toString(), it.outstandingBalanceKes.toString(),
                    LoanCalculatorEngine.formatDate(it.nextDueDate)
                )
            }
            viewModel.exportCsvReport(uri, headers, rows)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Automated Collection & Reminder Engine", style = MaterialTheme.typography.titleMedium)
                    Button(
                        onClick = { viewModel.triggerAutomatedRemindersNow() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("run_collection_cycle_btn")
                    ) {
                        Icon(Icons.Default.ScheduleSend, contentDescription = "Run Reminders")
                        Spacer(Modifier.width(8.dp))
                        Text("Run Automated Reminder & Overdue Cycle Now")
                    }
                    Text("Logs: ${smsLogs.size} SMS • ${emailLogs.size} Emails", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Send Bulk Reminder to Active Borrowers", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = bulkTitle, onValueChange = { bulkTitle = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bulkMessage, onValueChange = { bulkMessage = it }, label = { Text("Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = { viewModel.sendReminderBroadcast(null, bulkTitle, bulkMessage) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Send Bulk Notification & SMS") }
                }
            }
        }

        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Financial Reports (PDF & Excel/CSV)", style = MaterialTheme.typography.titleMedium)
                    Text("Selected: $selectedReport", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL", "ACTIVE", "OVERDUE", "SETTLED").forEach { st ->
                            FilterChip(selected = statusFilter == st, onClick = { statusFilter = st }, label = { Text(st) })
                        }
                    }
                    reportTypes.take(5).forEach { rt ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selectedReport == rt, onClick = { selectedReport = rt })
                            Text(rt, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { pdfLauncher.launch("KopaSwift_Financial_Report.pdf") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Export PDF") }
                        OutlinedButton(
                            onClick = { csvLauncher.launch("KopaSwift_Financial_Report.csv") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Export Excel/CSV") }
                    }
                }
            }
        }

        if (tickets.isNotEmpty()) {
            item { Text("Support & Dispute Queue (${tickets.size})", style = MaterialTheme.typography.titleMedium) }
            items(tickets) { t ->
                var reply by remember { mutableStateOf(t.adminResponse ?: "") }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusBadgeChip(t.status)
                        }
                        Text(t.description, style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(value = reply, onValueChange = { reply = it }, label = { Text("Admin Response") }, modifier = Modifier.fillMaxWidth())
                        Button(onClick = { viewModel.respondToSupportTicket(t, reply, "RESOLVED") }) { Text("Resolve Ticket") }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSettingsAndAuditScreen(viewModel: MainViewModel) {
    val settings by viewModel.systemSettings.collectAsState()
    val auditLogs by viewModel.auditLogs.collectAsState()

    var paybill by remember(settings) { mutableStateOf(settings.paybillNumber) }
    var autoApprove by remember(settings) { mutableStateOf(settings.autoApprovalEnabled) }
    var minScore by remember(settings) { mutableStateOf(settings.autoApproveMinScore.toString()) }
    var maxAutoAmt by remember(settings) { mutableStateOf(settings.autoApproveMaxAmountKes.toInt().toString()) }
    var remindersOn by remember(settings) { mutableStateOf(settings.remindersEnabled) }
    var scheduleDays by remember(settings) { mutableStateOf(settings.reminderScheduleDays) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("System Settings & Auto-Approval Rules", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = paybill, onValueChange = { paybill = it }, label = { Text("M-Pesa Paybill Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable Automated Loan Approval")
                        Switch(checked = autoApprove, onCheckedChange = { autoApprove = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = minScore, onValueChange = { minScore = it.filter { c -> c.isDigit() } }, label = { Text("Min Auto Score") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxAutoAmt, onValueChange = { maxAutoAmt = it.filter { c -> c.isDigit() } }, label = { Text("Max Auto KES") }, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable Automated Repayment Reminders")
                        Switch(checked = remindersOn, onCheckedChange = { remindersOn = it })
                    }
                    OutlinedTextField(value = scheduleDays, onValueChange = { scheduleDays = it }, label = { Text("Reminder Offsets (days from due)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            viewModel.updateSettings(
                                settings.copy(
                                    paybillNumber = paybill,
                                    autoApprovalEnabled = autoApprove,
                                    autoApproveMinScore = minScore.toIntOrNull() ?: 640,
                                    autoApproveMaxAmountKes = maxAutoAmt.toDoubleOrNull() ?: 50000.0,
                                    remindersEnabled = remindersOn,
                                    reminderScheduleDays = scheduleDays
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Save System Settings") }
                }
            }
        }

        item { Text("System Security & Activity Audit Logs (${auditLogs.size})", style = MaterialTheme.typography.titleMedium) }

        items(auditLogs) { log ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(log.actorRole, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(log.details, style = MaterialTheme.typography.bodySmall)
                    Text("${LoanCalculatorEngine.formatDateTime(log.createdAt)} • Actor: ${log.actorUserId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
