package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ThemeMode
import com.example.domain.LoanCalculatorEngine
import com.example.domain.RepaymentFrequency
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadgeChip
import com.example.ui.screens.*
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.WorkspaceRole

private data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KopaSwiftAuthenticatedShell(viewModel: MainViewModel) {
    val user by viewModel.currentUser.collectAsState()
    val profile by viewModel.currentProfile.collectAsState()
    val kyc by viewModel.currentKyc.collectAsState()
    val workspace by viewModel.activeWorkspace.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val notifications by viewModel.userNotifications.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearBanner()
        }
    }

    val userRole = user?.role ?: "CUSTOMER"
    val allowedWorkspaces = remember(userRole) {
        when (userRole) {
            "SUPER_ADMIN" -> listOf(WorkspaceRole.CUSTOMER, WorkspaceRole.LOAN_OFFICER, WorkspaceRole.SUPER_ADMIN)
            "ADMIN" -> listOf(WorkspaceRole.CUSTOMER, WorkspaceRole.LOAN_OFFICER, WorkspaceRole.ADMIN)
            "LOAN_OFFICER" -> listOf(WorkspaceRole.CUSTOMER, WorkspaceRole.LOAN_OFFICER)
            else -> listOf(WorkspaceRole.CUSTOMER)
        }
    }

    val homeRoute = when (workspace) {
        WorkspaceRole.CUSTOMER -> "dashboard"
        WorkspaceRole.LOAN_OFFICER -> "officer"
        WorkspaceRole.ADMIN, WorkspaceRole.SUPER_ADMIN -> "admin_overview"
    }

    var currentRoute by remember { mutableStateOf(homeRoute) }
    LaunchedEffect(workspace) {
        currentRoute = when (workspace) {
            WorkspaceRole.CUSTOMER -> "dashboard"
            WorkspaceRole.LOAN_OFFICER -> "officer"
            WorkspaceRole.ADMIN, WorkspaceRole.SUPER_ADMIN -> "admin_overview"
        }
    }

    var calcPrefillAmount by remember { mutableStateOf<Double?>(null) }
    var calcPrefillDays by remember { mutableStateOf<Int?>(null) }
    var calcPrefillFreq by remember { mutableStateOf<RepaymentFrequency?>(null) }
    var preselectedLoanId by remember { mutableStateOf<String?>(null) }
    var adminToolsTab by remember { mutableIntStateOf(0) }
    var roleMenuExpanded by remember { mutableStateOf(false) }

    val unreadCount = notifications.count { !it.readStatus }

    BackHandler(enabled = currentRoute != homeRoute) {
        currentRoute = homeRoute
    }

    val navItems = remember(workspace) {
        when (workspace) {
            WorkspaceRole.CUSTOMER -> listOf(
                NavDestination("dashboard", "Home", Icons.Default.Home),
                NavDestination("apply", "Apply", Icons.Default.AddCard),
                NavDestination("loans", "Loans", Icons.Default.AccountBalanceWallet),
                NavDestination("repay", "Repay", Icons.Default.Payments),
                NavDestination("profile", "Profile", Icons.Default.Person)
            )
            WorkspaceRole.LOAN_OFFICER -> listOf(
                NavDestination("officer", "Officer", Icons.Default.Badge),
                NavDestination("loans", "Loans", Icons.Default.AccountBalanceWallet),
                NavDestination("notifications", "Alerts", Icons.Default.Notifications),
                NavDestination("profile", "Profile", Icons.Default.Person)
            )
            WorkspaceRole.ADMIN, WorkspaceRole.SUPER_ADMIN -> listOf(
                NavDestination("admin_overview", "Overview", Icons.Default.Dashboard),
                NavDestination("admin_customers", "Clients", Icons.Default.People),
                NavDestination("admin_apps", "Loans", Icons.Default.AssignmentTurnedIn),
                NavDestination("admin_payments", "M-Pesa", Icons.Default.Payments),
                NavDestination("admin_tools", "Manage", Icons.Default.Tune)
            )
        }
    }

    val isSubRoute = currentRoute !in navItems.map { it.route }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (isSubRoute) {
                            IconButton(
                                onClick = { currentRoute = homeRoute },
                                modifier = Modifier.testTag("nav_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        } else {
                            Icon(
                                Icons.Default.Shield,
                                contentDescription = "KopaSwift",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp)
                            )
                        }
                    },
                    title = {
                        Column {
                            Text("KopaSwift", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = workspace.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        if (allowedWorkspaces.size > 1) {
                            Box {
                                FilledTonalButton(
                                    onClick = { roleMenuExpanded = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("workspace_switcher_btn")
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Switch workspace", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(workspace.label.split(" ").first(), style = MaterialTheme.typography.labelMedium)
                                }
                                DropdownMenu(expanded = roleMenuExpanded, onDismissRequest = { roleMenuExpanded = false }) {
                                    allowedWorkspaces.forEach { roleOption ->
                                        DropdownMenuItem(
                                            text = { Text(roleOption.label) },
                                            leadingIcon = {
                                                if (roleOption == workspace) Icon(Icons.Default.Check, contentDescription = null)
                                            },
                                            onClick = {
                                                roleMenuExpanded = false
                                                viewModel.switchWorkspace(roleOption)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = { currentRoute = "notifications" },
                            modifier = Modifier.testTag("topbar_notifications_btn")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge { Text(unreadCount.coerceAtMost(99).toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                            }
                        }

                        IconButton(
                            onClick = {
                                val nextTheme = when (prefs.themeMode) {
                                    ThemeMode.SYSTEM -> ThemeMode.DARK
                                    ThemeMode.DARK -> ThemeMode.LIGHT
                                    ThemeMode.LIGHT -> ThemeMode.SYSTEM
                                }
                                viewModel.setThemeMode(nextTheme)
                            },
                            modifier = Modifier.testTag("topbar_theme_toggle")
                        ) {
                            Icon(
                                imageVector = when (prefs.themeMode) {
                                    ThemeMode.DARK -> Icons.Default.DarkMode
                                    ThemeMode.LIGHT -> Icons.Default.LightMode
                                    ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                                },
                                contentDescription = "Toggle Light or Dark Theme"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = { currentRoute = item.route },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { currentRoute = item.route },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("rail_${item.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 960.dp).fillMaxSize()) {
                        when (currentRoute) {
                            "dashboard" -> CustomerDashboardScreen(
                                viewModel = viewModel,
                                onNavigate = { target -> currentRoute = target }
                            )
                            "kyc" -> KycOnboardingAndProfileForm(
                                user = user,
                                profile = profile,
                                kyc = kyc,
                                viewModel = viewModel,
                                onSaved = { currentRoute = "dashboard" }
                            )
                            "apply" -> ApplyLoanScreen(
                                viewModel = viewModel,
                                initialAmount = calcPrefillAmount,
                                initialDays = calcPrefillDays,
                                initialFreq = calcPrefillFreq,
                                onApplied = {
                                    calcPrefillAmount = null
                                    calcPrefillDays = null
                                    calcPrefillFreq = null
                                    currentRoute = "loans"
                                }
                            )
                            "loans" -> MyLoansAndDetailsScreen(
                                viewModel = viewModel,
                                onRepayLoan = { loanId ->
                                    preselectedLoanId = loanId
                                    currentRoute = "repay"
                                }
                            )
                            "repay" -> RepayLoanMpesaScreen(
                                viewModel = viewModel,
                                preselectedLoanId = preselectedLoanId
                            )
                            "history" -> TransactionHistoryScreen(viewModel = viewModel)
                            "calculator" -> LoanCalculatorScreen(
                                onApplyWithEstimate = { amount, days, freq ->
                                    calcPrefillAmount = amount
                                    calcPrefillDays = days
                                    calcPrefillFreq = freq
                                    currentRoute = "apply"
                                }
                            )
                            "notifications" -> NotificationsScreen(viewModel = viewModel)
                            "support" -> SupportCenterScreen(viewModel = viewModel)
                            "profile" -> ProfileAndSettingsScreen(
                                viewModel = viewModel,
                                onOpenKyc = { currentRoute = "kyc" }
                            )
                            "officer" -> if (userRole in listOf("LOAN_OFFICER", "ADMIN", "SUPER_ADMIN")) {
                                LoanOfficerDashboardScreen(viewModel = viewModel)
                            } else {
                                CustomerDashboardScreen(viewModel = viewModel, onNavigate = { currentRoute = it })
                            }
                            "admin_overview" -> if (userRole in listOf("ADMIN", "SUPER_ADMIN")) {
                                AdminDashboardOverviewScreen(
                                    viewModel = viewModel,
                                    onNavigateAdminTab = { tab ->
                                        when (tab) {
                                            "customers" -> currentRoute = "admin_customers"
                                            "loans", "applications" -> currentRoute = "admin_apps"
                                            "payments" -> currentRoute = "admin_payments"
                                            "products" -> {
                                                adminToolsTab = 0
                                                currentRoute = "admin_tools"
                                            }
                                            "reports" -> {
                                                adminToolsTab = 1
                                                currentRoute = "admin_tools"
                                            }
                                            "settings" -> {
                                                adminToolsTab = 2
                                                currentRoute = "admin_tools"
                                            }
                                        }
                                    }
                                )
                            } else {
                                CustomerDashboardScreen(viewModel = viewModel, onNavigate = { currentRoute = it })
                            }
                            "admin_customers" -> if (userRole in listOf("ADMIN", "SUPER_ADMIN")) {
                                AdminCustomersScreen(viewModel = viewModel)
                            }
                            "admin_apps" -> if (userRole in listOf("ADMIN", "SUPER_ADMIN")) {
                                AdminApplicationsAndLoansScreen(viewModel = viewModel)
                            }
                            "admin_payments" -> if (userRole in listOf("ADMIN", "SUPER_ADMIN")) {
                                AdminPaymentsScreen(viewModel = viewModel)
                            }
                            "admin_tools" -> if (userRole in listOf("ADMIN", "SUPER_ADMIN")) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    TabRow(selectedTabIndex = adminToolsTab) {
                                        Tab(selected = adminToolsTab == 0, onClick = { adminToolsTab = 0 }, text = { Text("Products") })
                                        Tab(selected = adminToolsTab == 1, onClick = { adminToolsTab = 1 }, text = { Text("Reports") })
                                        Tab(selected = adminToolsTab == 2, onClick = { adminToolsTab = 2 }, text = { Text("Settings") })
                                    }
                                    when (adminToolsTab) {
                                        0 -> AdminProductsAndOfficersScreen(viewModel = viewModel)
                                        1 -> AdminNotificationsAndReportsScreen(viewModel = viewModel)
                                        else -> AdminSettingsAndAuditScreen(viewModel = viewModel)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionHistoryScreen(viewModel: MainViewModel) {
    val transactions by viewModel.userTransactions.collectAsState()
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Transaction History", style = MaterialTheme.typography.headlineSmall)
            Text("Complete ledger of loan disbursements, repayments, and adjustments", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (transactions.isEmpty()) {
            item { EmptyStateCard("No Transactions Recorded", "Disbursements and M-Pesa repayment entries will appear here.") }
        } else {
            items(transactions) { tx ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(tx.reference, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                                StatusBadgeChip(tx.type)
                            }
                            Text(tx.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${tx.channel} • ${LoanCalculatorEngine.formatDateTime(tx.createdAt)}", style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                LoanCalculatorEngine.formatKes(tx.amountKes),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Bal ${LoanCalculatorEngine.formatKes(tx.balanceAfterKes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
