package com.ashis1952.supplyscan.ui.orders

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ashis1952.supplyscan.core.locale.LanguageManager
import com.ashis1952.supplyscan.data.model.DealerLedgerEntry
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.model.UserRole
import com.ashis1952.supplyscan.data.repository.AuthRepository
import com.ashis1952.supplyscan.data.repository.OrderLedgerRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DealerLedgerScreen(
    user: UserProfile,
    orderRepo: OrderLedgerRepository,
    authRepo: AuthRepository,
    onBack: () -> Unit
) {
    val isBn = LanguageManager.getCurrentLanguage() == "bn"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val role = user.getUserRole()

    var dealers by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var entries by remember { mutableStateOf<List<DealerLedgerEntry>>(emptyList()) }
    var showPaymentDialog by remember { mutableStateOf(false) }

    suspend fun reloadLedger() {
        val allEntries = orderRepo.fetchLedgerEntries(user.companyId).getOrDefault(emptyList())
        entries = if (role == UserRole.DISTRIBUTOR) {
            allEntries.filter { it.dealerUid == user.uid }
        } else {
            allEntries
        }
    }

    LaunchedEffect(user.companyId) {
        val members = authRepo.fetchCompanyMembers(user.companyId).getOrDefault(emptyList())
        dealers = if (role == UserRole.DISTRIBUTOR) {
            listOf(user)
        } else {
            members.filter { it.getUserRole() == UserRole.DISTRIBUTOR }
        }
        reloadLedger()
    }

    val totalBilled = entries.filter { it.entryType == "DEBIT" }.sumOf { it.amount }
    val totalPaid = entries.filter { it.entryType == "CREDIT" && it.status == "VERIFIED" }.sumOf { it.amount }
    val currentDue = totalBilled - totalPaid

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isBn) "ডিলার লেজার ও বাকি হিসাব" else "Dealer Ledger & Due Balance") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showPaymentDialog = true },
                icon = { Icon(Icons.Default.Payments, contentDescription = null) },
                text = { Text(if (isBn) "পেমেন্ট জমা এন্ট্রি" else "Record Payment") }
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
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (isBn) "মোট অনুমোদিত বিল: ৳${String.format(Locale.US, "%.2f", totalBilled)}"
                            else "Total Invoiced (Debit): ৳${String.format(Locale.US, "%.2f", totalBilled)}"
                        )
                        Text(
                            if (isBn) "মোট ভেরিফাইড জমা: ৳${String.format(Locale.US, "%.2f", totalPaid)}"
                            else "Total Verified Paid (Credit): ৳${String.format(Locale.US, "%.2f", totalPaid)}"
                        )
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Text(
                            text = if (isBn) "বর্তমান নিট বাকি: ৳${String.format(Locale.US, "%.2f", currentDue)}"
                            else "Net Outstanding Due: ৳${String.format(Locale.US, "%.2f", currentDue)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (dealers.size > 1) {
                item {
                    Text(
                        if (isBn) "ডিলারভিত্তিক বাকি সারাংশ:" else "Dealer-wise Due Summary:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(dealers) { d ->
                    val dBilled = entries.filter { it.dealerUid == d.uid && it.entryType == "DEBIT" }.sumOf { it.amount }
                    val dPaid = entries.filter { it.dealerUid == d.uid && it.entryType == "CREDIT" && it.status == "VERIFIED" }.sumOf { it.amount }
                    val dDue = dBilled - dPaid
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(d.name, fontWeight = FontWeight.Bold)
                                Text(d.territoryId.ifBlank { "General" }, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                "Due: ৳${String.format(Locale.US, "%.2f", dDue)}",
                                fontWeight = FontWeight.Bold,
                                color = if (dDue > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    if (isBn) "লেনদেনের বিবরণী (Statement):" else "Ledger Statement:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            items(entries) { entry ->
                val isDebit = entry.entryType == "DEBIT"
                val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(entry.createdAt))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${entry.dealerName} • ${entry.paymentMethod}", fontWeight = FontWeight.Bold)
                            Text("Ref: ${entry.referenceNo} | Date: $dateStr", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = if (isDebit) "Invoice Bill (DEBIT)" else "Payment (${entry.status})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDebit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${if (isDebit) "+" else "-"} ৳${String.format(Locale.US, "%.2f", entry.amount)}",
                                fontWeight = FontWeight.Bold
                            )
                            if (!isDebit && entry.status == "PENDING_VERIFY" &&
                                (role == UserRole.FINANCE_MANAGER || role == UserRole.COMPANY_ADMIN)
                            ) {
                                TextButton(onClick = {
                                    scope.launch {
                                        orderRepo.verifyPaymentEntry(user.companyId, entry.entryId)
                                        reloadLedger()
                                        Toast.makeText(context, "Payment Verified!", Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "ভেরিফাই" else "Verify")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPaymentDialog) {
        var selectedDealer by remember { mutableStateOf(dealers.firstOrNull()) }
        var amountText by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("Bank Transfer") }
        var refText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showPaymentDialog = false },
            title = { Text(if (isBn) "ডিলার পেমেন্ট জমা দিন" else "Record Dealer Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dealers.forEach { d ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selectedDealer?.uid == d.uid, onClick = { selectedDealer = d })
                            Text(d.name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text(if (isBn) "টাকার পরিমাণ (৳)" else "Amount (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = method,
                        onValueChange = { method = it },
                        label = { Text(if (isBn) "মাধ্যম (Bank / bKash / Cash)" else "Method (Bank / bKash / Cash)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = refText,
                        onValueChange = { refText = it },
                        label = { Text(if (isBn) "TrxID / চেক / রসিদ নম্বর" else "TrxID / Cheque / Receipt No") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val d = selectedDealer ?: return@Button
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        scope.launch {
                            orderRepo.recordDealerPayment(user.companyId, d, amt, method, refText, user)
                                .onSuccess {
                                    reloadLedger()
                                    showPaymentDialog = false
                                    Toast.makeText(context, "Payment Recorded!", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure {
                                    Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_LONG).show()
                                }
                        }
                    },
                    enabled = selectedDealer != null && (amountText.toDoubleOrNull() ?: 0.0) > 0.0
                ) {
                    Text(if (isBn) "জমা দিন" else "Submit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPaymentDialog = false }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }
}
