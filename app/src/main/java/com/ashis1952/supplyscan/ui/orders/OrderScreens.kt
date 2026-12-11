package com.ashis1952.supplyscan.ui.orders

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ashis1952.supplyscan.core.locale.LanguageManager
import com.ashis1952.supplyscan.core.pdf.InvoicePdfGenerator
import com.ashis1952.supplyscan.data.model.*
import com.ashis1952.supplyscan.data.repository.AuthRepository
import com.ashis1952.supplyscan.data.repository.OrderLedgerRepository
import com.ashis1952.supplyscan.data.repository.SupplyChainRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateB2BOrderScreen(
    user: UserProfile,
    orderRepo: OrderLedgerRepository,
    supplyRepo: SupplyChainRepository,
    authRepo: AuthRepository,
    onBack: () -> Unit
) {
    val isBn = LanguageManager.getCurrentLanguage() == "bn"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var dealers by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var selectedDealer by remember { mutableStateOf<UserProfile?>(null) }
    var skuList by remember { mutableStateOf<List<ProductSku>>(emptyList()) }
    var cartItems by remember { mutableStateOf<List<OrderLineItem>>(emptyList()) }

    var selectedSku by remember { mutableStateOf<ProductSku?>(null) }
    var qtyInput by remember { mutableStateOf("10") }
    var discountInput by remember { mutableStateOf("0") }
    var noteInput by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    LaunchedEffect(user.companyId) {
        val allMembers = authRepo.fetchCompanyMembers(user.companyId).getOrDefault(emptyList())
        val allDealers = allMembers.filter { it.getUserRole() == UserRole.DISTRIBUTOR }
        dealers = if (user.getUserRole() == UserRole.DISTRIBUTOR) {
            listOf(user)
        } else if (user.territoryId.isNotBlank()) {
            val zoneDealers = allDealers.filter { it.territoryId.equals(user.territoryId, ignoreCase = true) }
            zoneDealers.ifEmpty { allDealers }
        } else {
            allDealers
        }
        selectedDealer = dealers.firstOrNull()

        skuList = supplyRepo.fetchProductSkus(user.companyId).getOrDefault(emptyList())
        selectedSku = skuList.firstOrNull()
    }

    val subtotal = cartItems.sumOf { it.lineTotal }
    val discPct = discountInput.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
    val netTotal = subtotal - (subtotal * discPct / 100.0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isBn) "নতুন B2B ডিলার অর্ডার" else "Create B2B Dealer Order") },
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
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isBn) "১. ডিলার / ডিস্ট্রিবিউটর নির্বাচন করুন:" else "1. Select Distributor / Dealer:",
                            fontWeight = FontWeight.Bold
                        )
                        if (dealers.isEmpty()) {
                            Text(
                                if (isBn) "কোম্পানি অ্যাডমিন থেকে অন্তত ১টি Distributor অ্যাকাউন্ট তৈরি করুন।"
                                else "Ask Company Admin to add at least 1 Distributor account.",
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            dealers.forEach { d ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = selectedDealer?.uid == d.uid,
                                        onClick = { selectedDealer = d }
                                    )
                                    Text("${d.name} (${d.territoryId.ifBlank { "General" }})")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isBn) "২. অর্ডারে পণ্য যোগ করুন:" else "2. Add Products to Order:",
                            fontWeight = FontWeight.Bold
                        )
                        skuList.forEach { sku ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = selectedSku?.skuId == sku.skuId,
                                    onClick = { selectedSku = sku }
                                )
                                Text("${sku.productName} (${sku.packSize}) - ৳${sku.dealerPrice}")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = qtyInput,
                                onValueChange = { qtyInput = it },
                                label = { Text(if (isBn) "পরিমাণ (Qty)" else "Quantity") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    val sku = selectedSku ?: return@Button
                                    val q = qtyInput.toIntOrNull() ?: 0
                                    if (q <= 0) return@Button
                                    val existing = cartItems.find { it.skuId == sku.skuId }
                                    cartItems = if (existing != null) {
                                        val updatedQty = existing.quantity + q
                                        cartItems.map {
                                            if (it.skuId == sku.skuId) it.copy(
                                                quantity = updatedQty,
                                                lineTotal = updatedQty * sku.dealerPrice
                                            ) else it
                                        }
                                    } else {
                                        cartItems + OrderLineItem(
                                            skuId = sku.skuId,
                                            productName = sku.productName,
                                            packSize = sku.packSize,
                                            unitPrice = sku.dealerPrice,
                                            quantity = q,
                                            lineTotal = q * sku.dealerPrice
                                        )
                                    }
                                },
                                enabled = selectedSku != null
                            ) {
                                Icon(Icons.Default.AddShoppingCart, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "যোগ করুন" else "Add")
                            }
                        }
                    }
                }
            }

            items(cartItems) { line ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${line.productName} (${line.packSize})", fontWeight = FontWeight.Bold)
                            Text("${line.quantity} × ৳${line.unitPrice} = ৳${String.format(Locale.US, "%.2f", line.lineTotal)}")
                        }
                        IconButton(onClick = { cartItems = cartItems.filterNot { it.skuId == line.skuId } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove")
                        }
                    }
                }
            }

            if (cartItems.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = discountInput,
                                onValueChange = { discountInput = it },
                                label = { Text(if (isBn) "ডিসকাউন্ট (%)" else "Discount (%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it },
                                label = { Text(if (isBn) "ডিপো / ডেলিভারি নোট" else "Depot / Delivery Note") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Text("Subtotal: ৳${String.format(Locale.US, "%.2f", subtotal)}")
                            Text(
                                "Net Payable: ৳${String.format(Locale.US, "%.2f", netTotal)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = {
                                    val dealer = selectedDealer ?: return@Button
                                    scope.launch {
                                        isSubmitting = true
                                        orderRepo.placeB2BOrder(
                                            companyId = user.companyId,
                                            dealer = dealer,
                                            placedBy = user,
                                            items = cartItems,
                                            discountPercent = discPct,
                                            notes = noteInput
                                        ).onSuccess { created ->
                                            Toast.makeText(
                                                context,
                                                "Order ${created.invoiceNo} Sent for Finance Approval!",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            onBack()
                                        }.onFailure {
                                            Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_LONG).show()
                                        }
                                        isSubmitting = false
                                    }
                                },
                                enabled = !isSubmitting && selectedDealer != null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isBn) "অর্ডার সাবমিট করুন (ফাইন্যান্স অনুমোদনের জন্য)" else "Submit Order for Finance Approval")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderManagementScreen(
    user: UserProfile,
    orderRepo: OrderLedgerRepository,
    authRepo: AuthRepository,
    onBack: () -> Unit
) {
    val isBn = LanguageManager.getCurrentLanguage() == "bn"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val role = user.getUserRole()

    var orders by remember { mutableStateOf<List<B2BOrder>>(emptyList()) }
    var company by remember { mutableStateOf<CompanyProfile?>(null) }

    suspend fun reloadOrders() {
        val all = orderRepo.fetchOrders(user.companyId).getOrDefault(emptyList())
        orders = when (role) {
            UserRole.DISTRIBUTOR -> all.filter { it.dealerUid == user.uid }
            UserRole.AREA_OFFICER -> if (user.territoryId.isNotBlank()) {
                all.filter { it.territoryId.equals(user.territoryId, ignoreCase = true) || it.placedByUid == user.uid }
            } else all
            else -> all
        }
    }

    LaunchedEffect(user.companyId) {
        company = authRepo.fetchCompanyProfile(user.companyId).getOrNull()
        reloadOrders()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isBn) "B2B অর্ডার ও A4 ইনভয়েস" else "B2B Orders & A4 Invoices") },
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
            if (orders.isEmpty()) {
                item {
                    Text(if (isBn) "কোনো অর্ডার পাওয়া যায়নি।" else "No orders found.")
                }
            }
            items(orders) { order ->
                val statusEnum = order.getOrderStatus()
                val dateText = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(order.createdAt))

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${order.invoiceNo} • ${order.dealerName}", fontWeight = FontWeight.Bold)
                            Text("৳${String.format(Locale.US, "%.2f", order.netPayable)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("Area: ${order.territoryId.ifBlank { "General" }} | Date: $dateText", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = statusEnum.getDisplayName(isBn),
                            style = MaterialTheme.typography.labelMedium,
                            color = when (statusEnum) {
                                OrderStatus.APPROVED, OrderStatus.DISPATCHED -> MaterialTheme.colorScheme.primary
                                OrderStatus.REJECTED -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.secondary
                            }
                        )
                        order.items.forEach { item ->
                            Text("• ${item.productName} (${item.packSize}) × ${item.quantity}", style = MaterialTheme.typography.bodySmall)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                            // ফাইন্যান্স ম্যানেজার বা কোম্পানি অ্যাডমিনের জন্য অনুমোদন বাটন
                            if ((role == UserRole.FINANCE_MANAGER || role == UserRole.COMPANY_ADMIN) &&
                                statusEnum == OrderStatus.PENDING_APPROVAL
                            ) {
                                Button(onClick = {
                                    scope.launch {
                                        orderRepo.approveOrderAndPostToLedger(user.companyId, order, user)
                                            .onSuccess {
                                                reloadOrders()
                                                Toast.makeText(context, "Order Approved & Posted to Dealer Ledger!", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure {
                                                Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_LONG).show()
                                            }
                                    }
                                }) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "অনুমোদন দিন" else "Approve")
                                }
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        orderRepo.updateOrderStatus(user.companyId, order.orderId, OrderStatus.REJECTED)
                                        reloadOrders()
                                    }
                                }) {
                                    Text(if (isBn) "বাতিল" else "Reject")
                                }
                            }

                            // ডিপো স্টাফদের জন্য ডিসপ্যাচ সম্পন্ন বাটন
                            if (role == UserRole.DEPOT_WAREHOUSE && statusEnum == OrderStatus.APPROVED) {
                                Button(onClick = {
                                    scope.launch {
                                        orderRepo.updateOrderStatus(user.companyId, order.orderId, OrderStatus.DISPATCHED)
                                        reloadOrders()
                                        Toast.makeText(context, "Marked as Dispatched!", Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(Icons.Default.LocalShipping, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "ডিসপ্যাচ সম্পন্ন" else "Mark Dispatched")
                                }
                            }

                            // সবার জন্য A4 ইনভয়েস PDF ডাউনলোড/প্রিন্ট বাটন
                            OutlinedButton(onClick = {
                                InvoicePdfGenerator.generateAndOpenInvoicePdf(context, company, order)
                                    .onFailure {
                                        Toast.makeText(context, it.localizedMessage ?: "PDF Error", Toast.LENGTH_LONG).show()
                                    }
                            }) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "A4 ইনভয়েস" else "A4 Invoice")
                            }
                        }
                    }
                }
            }
        }
    }
}
