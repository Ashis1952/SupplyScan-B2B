package com.ashis1952.supplyscan.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ashis1952.supplyscan.core.locale.LanguageManager
import com.ashis1952.supplyscan.core.locale.LanguageSwitcherButton
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.model.UserRole
import com.ashis1952.supplyscan.data.repository.AuthRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthPortalScreen(
    repository: AuthRepository,
    onAuthenticated: (UserProfile) -> Unit
) {
    val isBn = LanguageManager.getCurrentLanguage() == "bn"
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val tabs = if (isBn) {
        listOf("লগইন", "নতুন কোম্পানি", "মেকানিক/রিটেইলার")
    } else {
        listOf("Login", "New Company", "Mechanic/Retailer")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("SupplyScan B2B", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    LanguageSwitcherButton(modifier = Modifier.padding(end = 8.dp))
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            errorMessage = null
                        },
                        text = { Text(title, maxLines = 1) }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            if (errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            when (selectedTab) {
                0 -> LoginForm(isBn, isLoading) { email, pass ->
                    scope.launch {
                        isLoading = true
                        errorMessage = null
                        repository.loginUser(email, pass)
                            .onSuccess { onAuthenticated(it) }
                            .onFailure { errorMessage = it.localizedMessage }
                        isLoading = false
                    }
                }

                1 -> CompanySignupForm(isBn, isLoading) { owner, company, phone, email, pass ->
                    scope.launch {
                        isLoading = true
                        errorMessage = null
                        repository.registerCompanyOwner(owner, company, phone, email, pass)
                            .onSuccess { onAuthenticated(it) }
                            .onFailure { errorMessage = it.localizedMessage }
                        isLoading = false
                    }
                }

                2 -> PartnerSignupForm(isBn, isLoading) { name, phone, email, pass, role, compId ->
                    scope.launch {
                        isLoading = true
                        errorMessage = null
                        repository.registerFieldPartner(name, phone, email, pass, role, compId)
                            .onSuccess { onAuthenticated(it) }
                            .onFailure { errorMessage = it.localizedMessage }
                        isLoading = false
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginForm(
    isBn: Boolean,
    isLoading: Boolean,
    onSubmit: (String, String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(if (isBn) "ইমেইল ঠিকানা" else "Email Address") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(if (isBn) "পাসওয়ার্ড" else "Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Button(
            onClick = { onSubmit(email, password) },
            enabled = !isLoading && email.isNotBlank() && password.length >= 6,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (isLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text(if (isBn) "ড্যাশবোর্ডে প্রবেশ করুন" else "Sign In to Dashboard")
        }
    }
}

@Composable
private fun CompanySignupForm(
    isBn: Boolean,
    isLoading: Boolean,
    onSubmit: (String, String, String, String, String) -> Unit
) {
    var ownerName by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (isBn) "উৎপাদনকারী বা পরিবেশক প্রতিষ্ঠানের নতুন SaaS অ্যাকাউন্ট খুলুন (১৪ দিন ফ্রি ট্রায়াল)"
            else "Register Manufacturer / Distributor Company (14-Day Free Trial)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
        OutlinedTextField(
            value = companyName,
            onValueChange = { companyName = it },
            label = { Text(if (isBn) "কোম্পানির নাম" else "Company / Factory Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = ownerName,
            onValueChange = { ownerName = it },
            label = { Text(if (isBn) "মালিক / অ্যাডমিনের নাম" else "Owner / Admin Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(if (isBn) "মোবাইল নম্বর" else "Mobile Number") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(if (isBn) "অফিসিয়াল ইমেইল" else "Official Email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(if (isBn) "পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)" else "Password (min 6 chars)") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Button(
            onClick = { onSubmit(ownerName, companyName, phone, email, password) },
            enabled = !isLoading && companyName.isNotBlank() && email.isNotBlank() && password.length >= 6,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (isLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text(if (isBn) "কোম্পানি ও ইউনিক ID তৈরি করুন" else "Create Company & Unique ID")
        }
    }
}

@Composable
private fun PartnerSignupForm(
    isBn: Boolean,
    isLoading: Boolean,
    onSubmit: (String, String, String, String, UserRole, String) -> Unit
) {
    var selectedRole by remember { mutableStateOf(UserRole.MECHANIC) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var companyId by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedRole == UserRole.MECHANIC,
                onClick = { selectedRole = UserRole.MECHANIC },
                label = { Text(if (isBn) "মেকানিক / টেকনিশিয়ান" else "Mechanic") }
            )
            FilterChip(
                selected = selectedRole == UserRole.RETAILER,
                onClick = { selectedRole = UserRole.RETAILER },
                label = { Text(if (isBn) "রিটেইলার / দোকানদার" else "Retailer") }
            )
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(if (isBn) "আপনার নাম" else "Full Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(if (isBn) "মোবাইল নম্বর (ক্যাশব্যাকের জন্য)" else "Mobile Number") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        if (selectedRole == UserRole.RETAILER) {
            OutlinedTextField(
                value = companyId,
                onValueChange = { companyId = it },
                label = { Text(if (isBn) "কোম্পানি ID (যেমন: CMP-123456)" else "Company ID (e.g. CMP-123456)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(if (isBn) "ইমেইল" else "Email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(if (isBn) "পাসওয়ার্ড" else "Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Button(
            onClick = { onSubmit(name, phone, email, password, selectedRole, companyId) },
            enabled = !isLoading && name.isNotBlank() && email.isNotBlank() && password.length >= 6,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (isLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text(if (isBn) "নিবন্ধন সম্পন্ন করুন" else "Complete Registration")
        }
    }
}
