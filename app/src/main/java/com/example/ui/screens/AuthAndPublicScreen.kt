package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.ui.theme.LocalFintechColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

private enum class PublicSection(val label: String) {
    HOME("Home"),
    PRODUCTS("Products"),
    CALCULATOR("Calculator"),
    HOW_IT_WORKS("How It Works"),
    FAQ("FAQ"),
    LEGAL("About & Legal")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthAndPublicPortalScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var section by remember { mutableStateOf(PublicSection.HOME) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = "KopaSwift", tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("KopaSwift", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Digital Lending & M-Pesa Credit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = {
                            isLoading = true
                            authError = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = { isLoading = false; onAuthSuccess() },
                                onAuthError = { msg -> isLoading = false; authError = msg },
                                scope = scope,
                                onAuthCancelled = { isLoading = false }
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier.padding(end = 8.dp).testTag("topbar_google_signin")
                    ) {
                        Text(if (isLoading) "Signing in..." else "Sign In")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(PublicSection.entries) { item ->
                    FilterChip(
                        selected = section == item,
                        onClick = { section = item },
                        label = { Text(item.label) }
                    )
                }
            }

            authError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            when (section) {
                PublicSection.HOME -> PublicHomeContent(
                    isLoading = isLoading,
                    onSignInClick = {
                        isLoading = true
                        authError = null
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = { isLoading = false; onAuthSuccess() },
                            onAuthError = { msg -> isLoading = false; authError = msg },
                            scope = scope,
                            onAuthCancelled = { isLoading = false }
                        )
                    },
                    onOpenCalculator = { section = PublicSection.CALCULATOR },
                    onOpenProducts = { section = PublicSection.PRODUCTS }
                )
                PublicSection.PRODUCTS -> PublicProductsContent()
                PublicSection.CALCULATOR -> LoanCalculatorScreen()
                PublicSection.HOW_IT_WORKS -> PublicHowItWorksContent()
                PublicSection.FAQ -> PublicFaqContent()
                PublicSection.LEGAL -> PublicAboutAndLegalContent()
            }
        }
    }
}

@Composable
private fun PublicHomeContent(
    isLoading: Boolean,
    onSignInClick: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenProducts: () -> Unit
) {
    val semantics = LocalFintechColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(shape = MaterialTheme.shapes.large, elevation = CardDefaults.cardElevation(4.dp)) {
                Box {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_fintech),
                        contentDescription = "KopaSwift digital lending banner",
                        modifier = Modifier.fillMaxWidth().height(210.dp),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(semantics.navyHeroStart.copy(alpha = 0.35f), semantics.navyHeroStart.copy(alpha = 0.92f))
                                )
                            )
                            .padding(20.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Column {
                            Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(50)) {
                                Text(
                                    "TRANSPARENT DIGITAL CREDIT IN KENYA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Fast, Transparent Loans Delivered Straight to M-Pesa",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Borrow KES 1,000 to KES 500,000 with clear fees, instant scoring, and flexible STK Push repayments.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Access Your KopaSwift Account", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Sign in securely with Google to complete KYC registration, apply for loans, manage M-Pesa repayments, or open your Officer/Admin workspace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Button(
                        onClick = onSignInClick,
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Authenticating...")
                        } else {
                            Icon(Icons.Default.Login, contentDescription = "Google Sign In")
                            Spacer(Modifier.width(8.dp))
                            Text("Sign in with Google")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onOpenCalculator, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Icon(Icons.Default.Calculate, contentDescription = "Calculator")
                            Spacer(Modifier.width(6.dp))
                            Text("Calculator")
                        }
                        OutlinedButton(onClick = onOpenProducts, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Products")
                            Spacer(Modifier.width(6.dp))
                            Text("Products")
                        }
                    }
                }
            }
        }

        item {
            Card {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mpesa_trust),
                        contentDescription = "Secure M-Pesa verification",
                        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Safaricom Daraja STK Push", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Instant payment reconciliation & receipts. KopaSwift never collects or stores your M-Pesa PIN.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PublicProductsContent() {
    val products = listOf(
        Triple("Emergency Loan", "KES 1,000 - 30,000 • 7-60 days • 18% p.a. Flat", "Instant relief for urgent medical or utility bills."),
        Triple("Personal Loan", "KES 5,000 - 150,000 • 30-360 days • 15% p.a. Reducing", "Multi-month personal financing with transparent reducing interest."),
        Triple("Business Loan", "KES 10,000 - 500,000 • 30-365 days • 14% p.a. Reducing", "SME working capital & inventory expansion."),
        Triple("Salary Advance", "KES 2,000 - 80,000 • 14-30 days • 12% p.a. Flat", "Low-fee end-of-month bridge facility."),
        Triple("Short-Term Loan", "KES 1,500 - 40,000 • 7-45 days • 16% p.a. Flat", "Agile credit with zero early-settlement penalties.")
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("KopaSwift Loan Products", style = MaterialTheme.typography.headlineSmall) }
        items(products) { (name, terms, desc) ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(terms, style = MaterialTheme.typography.labelMedium)
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PublicHowItWorksContent() {
    val steps = listOf(
        "1. Sign In & Verify KYC" to "Sign in with Google, enter your National ID, verify your Safaricom number via OTP, and upload your ID images.",
        "2. Calculate & Apply" to "Choose a loan product, review the full fee disclosure and repayment schedule, and accept the digital agreement.",
        "3. Automated Assessment & M-Pesa Disbursement" to "Eligible requests are auto-approved within seconds; complex requests are reviewed by a Loan Officer.",
        "4. Repay via M-Pesa STK Push" to "Receive helpful reminders before due dates and settle instalments or early payoffs via Safaricom STK Push."
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("How KopaSwift Works", style = MaterialTheme.typography.headlineSmall) }
        items(steps) { (t, d) ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(t, style = MaterialTheme.typography.titleMedium)
                    Text(d, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PublicFaqContent() {
    val faqs = listOf(
        "How fast are loans disbursed?" to "Auto-approved loans disburse immediately to your registered M-Pesa number once you accept the loan agreement.",
        "How do you calculate interest?" to "Depending on the product, we use transparent Flat-Rate or Reducing-Balance methods with itemized fees shown upfront.",
        "Does KopaSwift ever ask for my M-Pesa PIN?" to "No. Never share your M-Pesa PIN. You only enter your PIN inside Safaricom's official STK Push prompt on your phone.",
        "Can I repay early or make partial payments?" to "Yes. Partial payments update your balance immediately, and early full settlements earn an interest discount."
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Frequently Asked Questions", style = MaterialTheme.typography.headlineSmall) }
        items(faqs) { (q, a) ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(q, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(a, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PublicAboutAndLegalContent() {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("About KopaSwift", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "KopaSwift is a Kenyan digital credit management platform engineered for responsible lending, clear cost disclosures, respectful collection practices, and reliable M-Pesa integration.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Contact Us", style = MaterialTheme.typography.titleMedium)
                    Text("Head Office: Kenyatta Avenue, Nairobi CBD, Kenya\nSupport Email: support@kopaswift.co.ke\nHelpline: +254 700 100 200\nBranches: Nairobi CBD, Mombasa Nyali, Kisumu Milimani", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Terms, Consumer Protection & Privacy Policy", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "• Regulated Compliance: Designed in alignment with Kenya's Data Protection Act (2019), Consumer Protection Act, and Central Bank of Kenya Digital Credit Providers (DCP) Regulations.\n" +
                            "• Ethical Collections: KopaSwift never contacts unrelated third parties or discloses borrower debt obligations to unauthorized contacts.\n" +
                            "• Data Security: Passwords/PINs use salted PBKDF2 hashing, documents are handled via zero-permission Android Photo Picker, and all access is role-gated and audit-logged.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
