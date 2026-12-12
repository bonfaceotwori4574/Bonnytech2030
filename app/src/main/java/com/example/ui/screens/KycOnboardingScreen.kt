package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.entity.CustomerProfileEntity
import com.example.data.local.entity.IdentityVerificationEntity
import com.example.data.local.entity.UserEntity
import com.example.ui.components.StatusBadgeChip
import com.example.ui.viewmodel.MainViewModel

@Composable
fun KycOnboardingAndProfileForm(
    user: UserEntity?,
    profile: CustomerProfileEntity?,
    kyc: IdentityVerificationEntity?,
    viewModel: MainViewModel,
    onSaved: () -> Unit = {}
) {
    val lastOtp by viewModel.lastOtpPreview.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()

    var fullName by remember(user) { mutableStateOf(user?.fullName ?: "") }
    var phone by remember(user) { mutableStateOf(user?.phone?.takeIf { it != "254700000000" } ?: "0712345678") }
    var nationalId by remember(user) { mutableStateOf(user?.nationalId?.takeIf { it != "PENDING" } ?: "") }
    var securityPin by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var phoneVerified by remember(kyc) { mutableStateOf(kyc?.phoneVerified ?: false) }

    var address by remember(profile) { mutableStateOf(profile?.residentialAddress ?: "") }
    var employmentStatus by remember(profile) { mutableStateOf(profile?.employmentStatus ?: "EMPLOYED") }
    var employer by remember(profile) { mutableStateOf(profile?.employerOrBusinessName ?: "") }
    var incomeText by remember(profile) { mutableStateOf(profile?.monthlyIncomeKes?.toInt()?.toString() ?: "45000") }
    var obligationsText by remember(profile) { mutableStateOf(profile?.existingObligationsKes?.toInt()?.toString() ?: "5000") }
    var kinName by remember(profile) { mutableStateOf(profile?.nextOfKinName ?: "") }
    var kinPhone by remember(profile) { mutableStateOf(profile?.nextOfKinPhone ?: "") }
    var kinRelation by remember(profile) { mutableStateOf(profile?.nextOfKinRelationship ?: "Spouse") }
    var referralInput by remember { mutableStateOf("") }

    var idFrontUri by remember(kyc) { mutableStateOf(kyc?.idFrontUri) }
    var idBackUri by remember(kyc) { mutableStateOf(kyc?.idBackUri) }
    var photoUri by remember(profile) { mutableStateOf(profile?.profilePhotoUri) }

    val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let { idFrontUri = it.toString() }
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let { idBackUri = it.toString() }
    }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let { photoUri = it.toString() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Customer KYC & Profile", style = MaterialTheme.typography.headlineSmall)
                    Text("Verified identity unlocks higher instant limits", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadgeChip(status = kyc?.kycStatus ?: "PENDING")
            }
        }

        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!photoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = photoUri,
                                contentDescription = "Profile photo",
                                modifier = Modifier.size(64.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Default.AccountCircle, contentDescription = "Default avatar", modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user?.email ?: "", style = MaterialTheme.typography.labelMedium)
                            OutlinedButton(
                                onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = "Upload photo")
                                Spacer(Modifier.width(6.dp))
                                Text("Upload Profile Photo")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Legal Name (as on National ID)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("kyc_fullname_input")
                    )

                    OutlinedTextField(
                        value = nationalId,
                        onValueChange = { nationalId = it.filter { c -> c.isDigit() } },
                        label = { Text("National ID Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("kyc_nationalid_input")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Safaricom Phone Number (e.g., 0712345678)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("kyc_phone_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { viewModel.sendOtp(phone) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("send_otp_button")
                        ) {
                            Text("Send OTP")
                        }
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { otpCode = it.filter { c -> c.isDigit() }.take(6) },
                            label = { Text("6-Digit OTP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("otp_code_input")
                        )
                        Button(
                            onClick = {
                                viewModel.verifyOtp(phone, otpCode) { phoneVerified = true }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("verify_otp_button")
                        ) {
                            Text(if (phoneVerified) "Verified" else "Verify")
                        }
                    }

                    lastOtp?.let { preview ->
                        Text("Sandbox OTP Preview: $preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }

                    OutlinedTextField(
                        value = securityPin,
                        onValueChange = { securityPin = it },
                        label = { Text("Account Security Password / PIN (6+ chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Residence, Employment & Next of Kin", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Residential Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Employment Status", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("EMPLOYED", "SELF_EMPLOYED", "BUSINESS_OWNER").forEach { st ->
                            FilterChip(
                                selected = employmentStatus == st,
                                onClick = { employmentStatus = st },
                                label = { Text(st.replace('_', ' ')) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = employer,
                        onValueChange = { employer = it },
                        label = { Text("Employer or Business Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = incomeText,
                            onValueChange = { incomeText = it.filter { c -> c.isDigit() } },
                            label = { Text("Monthly Income (KES)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = obligationsText,
                            onValueChange = { obligationsText = it.filter { c -> c.isDigit() } },
                            label = { Text("Existing Loans (KES)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = kinName,
                        onValueChange = { kinName = it },
                        label = { Text("Next of Kin Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = kinPhone,
                            onValueChange = { kinPhone = it },
                            label = { Text("Next of Kin Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = kinRelation,
                            onValueChange = { kinRelation = it },
                            label = { Text("Relationship") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = referralInput,
                        onValueChange = { referralInput = it },
                        label = { Text("Referral Code (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("National ID Document Images", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { frontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(if (idFrontUri != null) Icons.Default.CheckCircle else Icons.Default.Badge, contentDescription = "Front ID")
                            Spacer(Modifier.width(6.dp))
                            Text(if (idFrontUri != null) "ID Front Attached" else "Upload ID Front")
                        }
                        OutlinedButton(
                            onClick = { backPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(if (idBackUri != null) Icons.Default.CheckCircle else Icons.Default.Badge, contentDescription = "Back ID")
                            Spacer(Modifier.width(6.dp))
                            Text(if (idBackUri != null) "ID Back Attached" else "Upload ID Back")
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.saveKycProfile(
                                fullName = fullName,
                                phone = phone,
                                nationalId = nationalId,
                                pin = securityPin.takeIf { it.isNotBlank() },
                                address = address.ifBlank { "Nairobi, Kenya" },
                                employmentStatus = employmentStatus,
                                employer = employer.ifBlank { "Self" },
                                monthlyIncome = incomeText.toDoubleOrNull() ?: 35000.0,
                                obligations = obligationsText.toDoubleOrNull() ?: 0.0,
                                kinName = kinName.ifBlank { "Next of Kin" },
                                kinPhone = kinPhone.ifBlank { phone },
                                kinRelation = kinRelation.ifBlank { "Family" },
                                idFrontUri = idFrontUri,
                                idBackUri = idBackUri,
                                photoUri = photoUri,
                                referralCode = referralInput,
                                phoneVerified = phoneVerified,
                                onDone = onSaved
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("save_kyc_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Save KYC")
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBusy) "Saving..." else "Save & Verify Profile")
                    }
                }
            }
        }
    }
}
