package com.ashis1952.supplyscan.ui.production

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ashis1952.supplyscan.core.locale.LanguageManager
import com.ashis1952.supplyscan.core.pdf.QrPdfGenerator
import com.ashis1952.supplyscan.data.model.ProductSku
import com.ashis1952.supplyscan.data.model.QrUnitRecord
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.repository.AuthRepository
import com.ashis1952.supplyscan.data.repository.SupplyChainRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductCatalogScreen(
    companyId: String,
    canEdit: Boolean,
    repository: SupplyChainRepository,
    onBack: () -> Unit
) {
    val isBn = LanguageManager.getCurrentLanguage() == "bn"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var skuList by remember { mutableStateOf<List<ProductSku>>(emptyList()) }
    var showAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(companyId) {
        skuList = repository.fetchProductSkus(companyId).getOrDefault(emptyList())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isBn) "প্রোডাক্ট SKU ক্যাটালগ" else "Product SKU Catalog") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add SKU")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (skuList.isEmpty()) {
                item {
                    Text(
                        if (isBn) "এখনো কোনো প্রোডাক্ট SKU যোগ করা হয়নি। নিচের '+' বাটনে চাপ দিয়ে পণ্য যুক্ত করুন।"
                        else "No products added yet. Tap '+' to create your first SKU."
                    )
                }
            }
            items(skuList) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${item.productName} (${item.packSize})", fontWeight = FontWeight.Bold)
                        Text("Dealer Rate: ৳${item.dealerPrice} | MRP: ৳${item.mrp}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            if (isBn) "মেকানিক পয়েন্ট: ${item.mechanicPoints} | রিটেইলার পয়েন্ট: ${item.retailerPoints}"
                            else "Mechanic Bonus: ${item.mechanicPoints} Pts | Retailer Bonus: ${item.retailerPoints} Pts",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var packSize by remember { mutableStateOf("") }
        var dealerRate by remember { mutableStateOf("") }
        var mrp by remember { mutableStateOf("") }
        var mechPts by remember { mutableStateOf("20") }
        var retPts by remember { mutableStateOf("10") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isBn) "নতুন প্রোডাক্ট SKU" else "Add Product SKU") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isBn) "পণ্যের নাম" else "Product Name") }, singleLine = true)
                    OutlinedTextField(value = packSize, onValueChange = { packSize = it }, label = { Text(if (isBn) "প্যাক সাইজ (যেমন: 1L, 500ml)" else "Pack Size (e.g. 1L, 500ml)") }, singleLine = true)
                    OutlinedTextField(value = dealerRate, onValueChange = { dealerRate = it }, label = { Text(if (isBn) "ডিলার রেট (৳)" else "Dealer Price (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = mrp, onValueChange = { mrp = it }, label = { Text(if (isBn) "সর্বোচ্চ খুচরা মূল্য MRP (৳)" else "MRP (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = mechPts, onValueChange = { mechPts = it }, label = { Text(if (isBn) "মেকানিক রিওয়ার্ড পয়েন্ট" else "Mechanic Reward Points") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = retPts, onValueChange = { retPts = it }, label = { Text(if (isBn) "রিটেইলার রিওয়ার্ড পয়েন্ট" else "Retailer Reward Points") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val newSku = ProductSku(
                                productName = name.trim(),
                                packSize = packSize.trim(),
                                dealerPrice = dealerRate.toDoubleOrNull() ?: 0.0,
                                mrp = mrp.toDoubleOrNull() ?: 0.0,
                                mechanicPoints = mechPts.toIntOrNull() ?: 0,
                                retailerPoints = retPts.toIntOrNull() ?: 0
                            )
                            repository.addProductSku(companyId, newSku).onSuccess {
                                skuList = repository.fetchProductSkus(companyId).getOrDefault(emptyList())
                                showAddDialog = false
                                Toast.makeText(context, "Product SKU Saved", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = name.isNotBlank() && packSize.isNotBlank()
                ) {
                    Text(if (isBn) "সংরক্ষণ করুন" else "Save SKU")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchQrGeneratorScreen(
    user: UserProfile,
    repository: SupplyChainRepository,
    onBack: () -> Unit
) {
    val isBn = LanguageManager.getCurrentLanguage() == "bn"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authRepo = remember { AuthRepository() }

    var companyName by remember { mutableStateOf("SupplyScan B2B") }
    var skuList by remember { mutableStateOf<List<ProductSku>>(emptyList()) }
    var selectedSku by remember { mutableStateOf<ProductSku?>(null) }
    var batchNo by remember { mutableStateOf("B-2026-01") }
    var quantityText by remember { mutableStateOf("28") }
    var isGenerating by remember { mutableStateOf(false) }
    var latestBatchQrs by remember { mutableStateOf<List<QrUnitRecord>>(emptyList()) }

    LaunchedEffect(user.companyId) {
        companyName = authRepo.fetchCompanyProfile(user.companyId).getOrNull()?.companyName ?: "SupplyScan B2B"
        skuList = repository.fetchProductSkus(user.companyId).getOrDefault(emptyList())
        selectedSku = skuList.firstOrNull()
        latestBatchQrs = repository.fetchRecentBatchQrs(user.companyId, 56).getOrDefault(emptyList())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isBn) "ব্যাচ QR জেনারেটর ও A4 PDF" else "Batch QR & A4 Sticker PDF") },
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
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (isBn) "১. প্রোডাক্ট নির্বাচন করুন:" else "1. Select Product SKU:",
                            fontWeight = FontWeight.Bold
                        )
                        if (skuList.isEmpty()) {
                            Text(
                                if (isBn) "প্রথমে Product SKU Catalog থেকে কমপক্ষে ১টি পণ্য যুক্ত করুন।"
                                else "Please add at least 1 product in Product SKU Catalog first.",
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            skuList.forEach { sku ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = selectedSku?.skuId == sku.skuId,
                                        onClick = { selectedSku = sku }
                                    )
                                    Text("${sku.productName} (${sku.packSize}) - ${sku.mechanicPoints} Pts")
                                }
                            }
                        }

                        OutlinedTextField(
                            value = batchNo,
                            onValueChange = { batchNo = it },
                            label = { Text(if (isBn) "ব্যাচ নম্বর (Batch No)" else "Batch Number") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { quantityText = it },
                            label = { Text(if (isBn) "স্টিকার সংখ্যা (প্রতি A4 পেজে ২৮টি)" else "Sticker Quantity (28 per A4 page)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Button(
                            onClick = {
                                val sku = selectedSku ?: return@Button
                                val qty = quantityText.toIntOrNull() ?: 0
                                scope.launch {
                                    isGenerating = true
                                    repository.generateBatchQrs(user.companyId, sku, batchNo, qty)
                                        .onSuccess { created ->
                                            latestBatchQrs = created
                                            Toast.makeText(context, "${created.size} Unique QR Codes Generated!", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_LONG).show()
                                        }
                                    isGenerating = false
                                }
                            },
                            enabled = !isGenerating && selectedSku != null && batchNo.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "ইউনিক QR কোড তৈরি করুন" else "Generate Unique QR Batch")
                        }

                        if (latestBatchQrs.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    QrPdfGenerator.generateAndOpenA4StickerPdf(context, companyName, latestBatchQrs)
                                        .onFailure {
                                            Toast.makeText(context, it.localizedMessage ?: "PDF Error", Toast.LENGTH_LONG).show()
                                        }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isBn) "A4 স্টিকার PDF প্রিন্ট / শেয়ার (${latestBatchQrs.size} টি)"
                                    else "Export Printable A4 Sticker PDF (${latestBatchQrs.size} QRs)"
                                )
                            }
                        }
                    }
                }
            }

            items(latestBatchQrs.take(20)) { qr ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(qr.qrId, fontWeight = FontWeight.Bold)
                            Text("${qr.productName} (${qr.packSize}) | Batch: ${qr.batchNo}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(qr.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
