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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.OverdueAccountEntity
import com.example.data.local.entity.UserEntity
import com.example.domain.LoanCalculatorEngine
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatMetricCard
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalFintechColors
import com.example.ui.viewmodel.MainViewModel

@Composable
fun LoanOfficerDashboardScreen(viewModel: MainViewModel) {
    val users by viewModel.allUsers.collectAsState()
    val profiles by viewModel.allProfiles.collectAsState()
    val verifications by viewModel.allVerifications.collectAsState()
    val applications by viewModel.allApplications.collectAsState()
    val loans by viewModel.allLoans.collectAsState()
    val overdueAccounts by viewModel.allOverdueAccounts.collectAsState()
    val semantics = LocalFintechColors.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var followUpTarget by remember { mutableStateOf<OverdueAccountEntity?>(null) }
    var reportCustomer by remember { mutableStateOf<UserEntity?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val cust = reportCustomer ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val prof = profiles.firstOrNull { it.userId == cust.userId }
            val custLoans = loans.filter { it.userId == cust.userId }
            val lines = listOf(
                "Customer: ${cust.fullName} (ID: ${cust.nationalId})",
                "Phone: ${cust.phone} | Email: ${cust.email}",
                "Credit Score: ${prof?.creditScore ?: "-"} | Loan Limit: ${LoanCalculatorEngine.formatKes(prof?.loanLimitKes ?: 0.0)}",
                "Total Loans: ${custLoans.size}",
                "Total Outstanding: ${LoanCalculatorEngine.formatKes(custLoans.sumOf { it.outstandingBalanceKes })}",
                "--- Loan Accounts ---"
            ) + custLoans.map {
                "${it.accountNumber} (${it.productName}) | ${it.status} | Bal: ${LoanCalculatorEngine.formatKes(it.outstandingBalanceKes)}"
            }
            viewModel.exportPdfReport(
                uri = uri,
                title = "Customer Credit & Performance Report",
                subtitle = "${cust.fullName} • Prepared by Loan Officer",
                lines = lines
            )
        }
    }

    followUpTarget?.let { ov ->
        var promiseAmt by remember { mutableStateOf(ov.overdueAmountKes.toInt().toString()) }
        var promiseDays by remember { mutableStateOf("3") }
        var notes by remember { mutableStateOf(ov.arrangementNotes) }
        var recStatus by remember { mutableStateOf("PROMISE_RECORDED") }

        AlertDialog(
            onDismissRequest = { followUpTarget = null },
            title = { Text("Record Collection Follow-Up") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Respectful, compliant follow-up for loan ${ov.loanId} (${ov.daysPastDue} days past due).", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = promiseAmt,
                        onValueChange = { promiseAmt = it.filter { c -> c.isDigit() } },
                        label = { Text("Promise-to-Pay Amount (KES)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = promiseDays,
                        onValueChange = { promiseDays = it.filter { c -> c.isDigit() } },
                        label = { Text("Promise Window (Days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PROMISE_RECORDED", "ARRANGEMENT_ACTIVE").forEach { st ->
                            FilterChip(selected = recStatus == st, onClick = { recStatus = st }, label = { Text(st.replace('_', ' ')) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Communication Notes") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.recordFollowUp(ov, promiseAmt.toDoubleOrNull(), promiseDays.toIntOrNull(), notes, recStatus)
                    followUpTarget = null
                }) { Text("Save Follow-Up") }
            },
            dismissButton = { TextButton(onClick = { followUpTarget = null }) { Text("Cancel") } }
        )
    }

    val customers = users.filter { it.role == "CUSTOMER" }
    val pendingReviewApps = applications.filter { it.status in listOf("PENDING", "UNDER_REVIEW", "MORE_INFO_REQUIRED") }
    val pendingKyc = verifications.filter { it.kycStatus == "PENDING" }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Reviews (${pendingReviewApps.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Overdue (${overdueAccounts.size})") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Customers") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Text("Loan Officer Operations", style = MaterialTheme.typography.headlineSmall)
                        Text("Underwriting verification, assigned portfolio monitoring & ethical recovery", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatMetricCard("Assigned Borrowers", "${customers.size}", Icons.Default.People, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            StatMetricCard("Pending Review", "${pendingReviewApps.size}", Icons.Default.RateReview, semantics.warning, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatMetricCard("Overdue Accounts", "${overdueAccounts.size}", Icons.Default.Warning, semantics.danger, Modifier.weight(1f))
                            StatMetricCard("KYC Pending", "${pendingKyc.size}", Icons.Default.VerifiedUser, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        }
                    }
                    item {
                        Text("KYC Verifications Queue", style = MaterialTheme.typography.titleMedium)
                    }
                    if (pendingKyc.isEmpty()) {
                        item { EmptyStateCard("All KYC Verified", "No pending National ID verifications right now.") }
                    } else {
                        items(pendingKyc) { kyc ->
                            val u = customers.firstOrNull { it.userId == kyc.userId }
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${u?.fullName ?: kyc.userId} • ID: ${kyc.nationalIdNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Phone Verified: ${if (kyc.phoneVerified) "Yes" else "No"}", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { viewModel.verifyCustomerKyc(kyc.userId, "VERIFIED", "Verified by Loan Officer") }) {
                                            Text("Verify KYC")
                                        }
                                        OutlinedButton(onClick = { viewModel.verifyCustomerKyc(kyc.userId, "MORE_INFO_REQUIRED", "Re-upload clearer ID photo") }) {
                                            Text("Request Info")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item { Text("Applications Requiring Officer Review", style = MaterialTheme.typography.titleMedium) }
                    if (pendingReviewApps.isEmpty()) {
                        item { EmptyStateCard("Queue Clear", "No applications awaiting officer recommendation.") }
                    } else {
                        items(pendingReviewApps) { app ->
                            val u = users.firstOrNull { it.userId == app.userId }
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${u?.fullName ?: app.userId} • ${app.productName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        StatusBadgeChip(app.status)
                                    }
                                    Text("Amount: ${LoanCalculatorEngine.formatKes(app.requestedAmountKes)} • Score: ${app.assessmentScore} (${app.riskTier})", style = MaterialTheme.typography.bodySmall)
                                    Text(app.decisionReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            viewModel.reviewApplication(app.applicationId, "APPROVED", null, "Recommended & approved by Loan Officer", disburseNow = false)
                                        }) { Text("Recommend Approve") }
                                        OutlinedButton(onClick = {
                                            viewModel.reviewApplication(app.applicationId, "REJECTED", null, "Declined after officer review", disburseNow = false)
                                        }) { Text("Decline") }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Text("Overdue Follow-Up & Recovery Queue", style = MaterialTheme.typography.titleMedium)
                        Text("Compliance: Respectful borrower outreach only. Never contact unrelated third parties.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(overdueAccounts) { ov ->
                        val u = users.firstOrNull { it.userId == ov.userId }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${u?.fullName ?: ov.userId} (${ov.daysPastDue} DPD)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusBadgeChip(ov.recoveryStatus)
                                }
                                Text("Overdue: ${LoanCalculatorEngine.formatKes(ov.overdueAmountKes)} • Stage: ${ov.escalationStage}", style = MaterialTheme.typography.bodySmall)
                                Text("Notes: ${ov.arrangementNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(onClick = { followUpTarget = ov }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Record Follow-Up / Promise")
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item { Text("Assigned Customers & Individual Reports", style = MaterialTheme.typography.titleMedium) }
                    items(customers) { cust ->
                        val prof = profiles.firstOrNull { it.userId == cust.userId }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cust.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${cust.phone} • Score: ${prof?.creditScore ?: 650}", style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedButton(onClick = {
                                    reportCustomer = cust
                                    pdfLauncher.launch("Customer_Report_${cust.nationalId}.pdf")
                                }) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF")
                                    Spacer(Modifier.width(4.dp))
                                    Text("Report")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
