package com.ashis1952.supplyscan.ui.rewards

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ashis1952.supplyscan.core.locale.LanguageManager
import com.ashis1952.supplyscan.data.model.PayoutRequest
import com.ashis1952.supplyscan.data.model.PayoutStatus
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.repository.AuthRepository
import com.ashis1952.supplyscan.data.repository.PayoutRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewardWalletScreen(
    user: UserProfile,
    payoutRepo: PayoutRepository,
    authRepo: AuthRepository,
    onBack: () -> Unit
) {
    val isBn = LanguageManager.getCurrentLanguage() == "bn"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var freshProfile by remember { mutableStateOf(user) }
    var requests by remember { mutableStateOf<List<PayoutRequest>>(emptyList()) }

    val providers = listOf("bKash", "Nagad", "Rocket")
    var selectedProvider by remember { mutableStateOf("bKash") }
    var walletNumber by remember { mutableStateOf(user.phone) }
    var pointsInput by remember { mutableStateOf("") }
    var manualCompanyId by remember { mutableStateOf(user.companyId.ifBlank { user.lastCompanyId }) }
    var isSubmitting by remember { mutableStateOf(false) }

    suspend fun reloadWallet() {
        authRepo.fetchUserProfile(user.uid).getOrNull()?.let {
            freshProfile = it
            if (manualCompanyId.isBlank()) {
                manualCompanyId = it.companyId.ifBlank { it.lastCompanyId }
            }
        }
        requests = payoutRepo.fetchMyPayoutRequests(user.uid).getOrDefault(emptyList())
    }

    LaunchedEffect(user.uid) {
        reloadWallet()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isBn) "রিওয়ার্ড ওয়ালেট ও ক্যাশব্যাক" else "Reward Wallet & Cashback") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = if (isBn) "বর্তমান ব্যালেন্স" else "Available Balance",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "${freshProfile.rewardPoints} Pts (৳${freshProfile.rewardPoints})",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isBn) "১ পয়েন্ট = ১ টাকা (সর্বনিম্ন ১০ পয়েন্ট)" else "1 Point = ৳1 BDT (Min 10 Pts)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(40.dp))
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isBn) "বিকাশ / নগদে ক্যাশব্যাক উত্তোলন রিকোয়েস্ট" else "Request bKash / Nagad Withdrawal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            providers.forEach { prov ->
                                FilterChip(
                                    selected = selectedProvider == prov,
                                    onClick = { selectedProvider = prov },
                                    label = { Text(prov) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = walletNumber,
                            onValueChange = { walletNumber = it },
                            label = { Text(if (isBn) "$selectedProvider পার্সোনাল নম্বর" else "$selectedProvider Personal Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = pointsInput,
                            onValueChange = { pointsInput = it },
                            label = { Text(if (isBn) "উত্তোলন পয়েন্ট (যেমন: 20)" else "Points to Withdraw (e.g. 20)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        if (freshProfile.companyId.isBlank() && freshProfile.lastCompanyId.isBlank()) {
                            OutlinedTextField(
                                value = manualCompanyId,
                                onValueChange = { manualCompanyId = it },
                                label = { Text(if (isBn) "কোম্পানি ID (যেমন: CMP-123456)" else "Company ID (e.g. CMP-123456)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }

                        Button(
                            onClick = {
                                val pts = pointsInput.toIntOrNull() ?: 0
                                scope.launch {
                                    isSubmitting = true
                                    payoutRepo.submitPayoutRequest(
                                        uid = user.uid,
                                        manualCompanyId = manualCompanyId,
                                        points = pts,
                                        walletProvider = selectedProvider,
                                        walletNumber = walletNumber
                                    ).onSuccess {
                                        pointsInput = ""
                                        reloadWallet()
                                        Toast.makeText(
                                            context,
                                            if (isBn) "উত্তোলন রিকোয়েস্ট পাঠানো হয়েছে!" else "Withdrawal Request Submitted!",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }.onFailure {
                                        Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_LONG).show()
                                    }
                                    isSubmitting = false
                                }
                            },
                            enabled = !isSubmitting && (pointsInput.toIntOrNull() ?: 0) >= 10 && walletNumber.length >= 11,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "রিকোয়েস্ট সাবমিট করুন" else "Submit Payout Request")
                        }
                    }
                }
            }

            item {
                Text(
                    text = if (isBn) "উত্তোলনের ইতিহাস (${requests.size})" else "Withdrawal History (${requests.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(requests) { req ->
                val statusEnum = req.getPayoutStatus()
                val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(req.createdAt))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${req.walletProvider}: ${req.walletNumber}", fontWeight = FontWeight.Bold)
                            Text("৳${String.format(Locale.US, "%.0f", req.amountBdt)} (${req.pointsRequested} Pts)", fontWeight = FontWeight.Bold)
                        }
                        Text("Date: $dateStr", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = statusEnum.getDisplayName(isBn),
                            style = MaterialTheme.typography.labelMedium,
                            color = when (statusEnum) {
                                PayoutStatus.PAID -> MaterialTheme.colorScheme.primary
                                PayoutStatus.REJECTED -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.secondary
                            }
                        )
                        if (req.paymentTrxId.isNotBlank()) {
                            Text("TrxID: ${req.paymentTrxId}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        if (req.rejectionReason.isNotBlank()) {
                            Text("Reason: ${req.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayoutApprovalScreen(
    user: UserProfile,
    payoutRepo: PayoutRepository,
    onBack: () -> Unit
) {
    val isBn = LanguageManager.getCurrentLanguage() == "bn"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var requests by remember { mutableStateOf<List<PayoutRequest>>(emptyList()) }
    var approveTarget by remember { mutableStateOf<PayoutRequest?>(null) }
    var rejectTarget by remember { mutableStateOf<PayoutRequest?>(null) }

    suspend fun reloadRequests() {
        requests = payoutRepo.fetchCompanyPayoutRequests(user.companyId).getOrDefault(emptyList())
    }

    LaunchedEffect(user.companyId) {
        reloadRequests()
    }

    val pendingTotal = requests.filter { it.getPayoutStatus() == PayoutStatus.PENDING }.sumOf { it.amountBdt }
    val paidTotal = requests.filter { it.getPayoutStatus() == PayoutStatus.PAID }.sumOf { it.amountBdt }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isBn) "মেকানিক/রিটেইলার পেআউট অনুমোদন" else "Cashback Payout Approvals") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (isBn) "পেন্ডিং ক্যাশব্যাক পেমেন্ট: ৳${String.format(Locale.US, "%.2f", pendingTotal)}"
                            else "Pending Cashback Liability: ৳${String.format(Locale.US, "%.2f", pendingTotal)}",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isBn) "মোট পরিশোধিত ক্যাশব্যাক: ৳${String.format(Locale.US, "%.2f", paidTotal)}"
                            else "Total Disbursed Cashback: ৳${String.format(Locale.US, "%.2f", paidTotal)}"
                        )
                    }
                }
            }

            if (requests.isEmpty()) {
                item {
                    Text(if (isBn) "কোনো ক্যাশব্যাক উত্তোলন রিকোয়েস্ট নেই।" else "No cashback withdrawal requests found.")
                }
            }

            items(requests) { req ->
                val statusEnum = req.getPayoutStatus()
                val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(req.createdAt))

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${req.userName} (${req.userRole})", fontWeight = FontWeight.Bold)
                            Text("৳${String.format(Locale.US, "%.0f", req.amountBdt)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("${req.walletProvider}: ${req.walletNumber} | Points: ${req.pointsRequested}", style = MaterialTheme.typography.bodyMedium)
                        Text("Date: $dateStr", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = statusEnum.getDisplayName(isBn),
                            style = MaterialTheme.typography.labelMedium,
                            color = when (statusEnum) {
                                PayoutStatus.PAID -> MaterialTheme.colorScheme.primary
                                PayoutStatus.REJECTED -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.secondary
                            }
                        )

                        if (req.paymentTrxId.isNotBlank()) {
                            Text("Paid TrxID: ${req.paymentTrxId} (by ${req.processedByName})", style = MaterialTheme.typography.bodySmall)
                        }

                        if (statusEnum == PayoutStatus.PENDING) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                                Button(onClick = { approveTarget = req }) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "পেমেন্ট সম্পন্ন" else "Approve & Pay")
                                }
                                OutlinedButton(onClick = { rejectTarget = req }) {
                                    Icon(Icons.Default.Close, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "বাতিল ও রিফান্ড" else "Reject & Refund")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    approveTarget?.let { target ->
        var trxInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { approveTarget = null },
            title = { Text(if (isBn) "${target.walletProvider} পেমেন্ট নিশ্চিতকরণ" else "Confirm ${target.walletProvider} Payout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.userName} • ${target.walletNumber} • ৳${String.format(Locale.US, "%.0f", target.amountBdt)}")
                    OutlinedTextField(
                        value = trxInput,
                        onValueChange = { trxInput = it },
                        label = { Text(if (isBn) "${target.walletProvider} Transaction ID (TrxID)" else "${target.walletProvider} TrxID") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            payoutRepo.approveAndPayRequest(target, trxInput, user)
                                .onSuccess {
                                    approveTarget = null
                                    reloadRequests()
                                    Toast.makeText(context, "Payout Marked as Paid!", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure {
                                    Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_LONG).show()
                                }
                        }
                    },
                    enabled = trxInput.isNotBlank()
                ) {
                    Text(if (isBn) "নিশ্চিত করুন" else "Confirm Paid")
                }
            },
            dismissButton = {
                TextButton(onClick = { approveTarget = null }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }

    rejectTarget?.let { target ->
        var reasonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text(if (isBn) "রিকোয়েস্ট বাতিল ও পয়েন্ট রিফান্ড" else "Reject & Refund Points") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isBn) "${target.pointsRequested} পয়েন্ট ${target.userName}-এর ওয়ালেটে ফেরত যাবে।"
                        else "${target.pointsRequested} points will be refunded to ${target.userName}'s wallet."
                    )
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it },
                        label = { Text(if (isBn) "বাতিলের কারণ" else "Rejection Reason") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        payoutRepo.rejectAndRefundRequest(target, reasonInput, user)
                            .onSuccess {
                                rejectTarget = null
                                reloadRequests()
                                Toast.makeText(context, "Rejected & Points Refunded!", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure {
                                Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_LONG).show()
                            }
                    }
                }) {
                    Text(if (isBn) "রিফান্ড করুন" else "Reject & Refund")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }
}
