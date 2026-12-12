package com.ashis1952.supplyscan.ui.dashboards

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.android.billingclient.api.ProductDetails
import com.ashis1952.supplyscan.core.billing.SaaSBillingManager
import com.ashis1952.supplyscan.core.locale.LanguageManager
import com.ashis1952.supplyscan.core.locale.LanguageSwitcherButton
import com.ashis1952.supplyscan.data.model.CompanyProfile
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.model.UserRole
import com.ashis1952.supplyscan.data.repository.AuthRepository
import com.ashis1952.supplyscan.data.repository.OrderLedgerRepository
import com.ashis1952.supplyscan.data.repository.PayoutRepository
import com.ashis1952.supplyscan.data.repository.SupplyChainRepository
import com.ashis1952.supplyscan.ui.orders.CreateB2BOrderScreen
import com.ashis1952.supplyscan.ui.orders.DealerLedgerScreen
import com.ashis1952.supplyscan.ui.orders.OrderManagementScreen
import com.ashis1952.supplyscan.ui.production.BatchQrGeneratorScreen
import com.ashis1952.supplyscan.ui.production.ProductCatalogScreen
import com.ashis1952.supplyscan.ui.rewards.PayoutApprovalScreen
import com.ashis1952.supplyscan.ui.rewards.RewardWalletScreen
import com.ashis1952.supplyscan.ui.scanner.QrScannerScreen
import kotlinx.coroutines.launch

private enum class ActiveSubScreen {
    DASHBOARD,
    PRODUCT_CATALOG,
    BATCH_QR_GENERATOR,
    QR_SCANNER,
    CREATE_B2B_ORDER,
    ORDER_MANAGEMENT,
    DEALER_LEDGER,
    REWARD_WALLET,
    PAYOUT_APPROVAL
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleDashboardRouter(
    user: UserProfile,
    repository: AuthRepository,
    onLogout: () -> Unit
) {
    val isBn = LanguageManager.getCurrentLanguage() == "bn"
    val role = user.getUserRole()
    val supplyRepo = remember { SupplyChainRepository() }
    val orderRepo = remember { OrderLedgerRepository() }
    val payoutRepo = remember { PayoutRepository() }
    var activeScreen by remember { mutableStateOf(ActiveSubScreen.DASHBOARD) }

    when (activeScreen) {
        ActiveSubScreen.PRODUCT_CATALOG -> {
            ProductCatalogScreen(
                companyId = user.companyId,
                canEdit = role == UserRole.COMPANY_ADMIN || role == UserRole.PRODUCTION_UNIT,
                repository = supplyRepo,
                onBack = { activeScreen = ActiveSubScreen.DASHBOARD }
            )
            return
        }
        ActiveSubScreen.BATCH_QR_GENERATOR -> {
            BatchQrGeneratorScreen(
                user = user,
                repository = supplyRepo,
                onBack = { activeScreen = ActiveSubScreen.DASHBOARD }
            )
            return
        }
        ActiveSubScreen.QR_SCANNER -> {
            QrScannerScreen(
                user = user,
                repository = supplyRepo,
                onBack = { activeScreen = ActiveSubScreen.DASHBOARD }
            )
            return
        }
        ActiveSubScreen.CREATE_B2B_ORDER -> {
            CreateB2BOrderScreen(
                user = user,
                orderRepo = orderRepo,
                supplyRepo = supplyRepo,
                authRepo = repository,
                onBack = { activeScreen = ActiveSubScreen.DASHBOARD }
            )
            return
        }
        ActiveSubScreen.ORDER_MANAGEMENT -> {
            OrderManagementScreen(
                user = user,
                orderRepo = orderRepo,
                authRepo = repository,
                onBack = { activeScreen = ActiveSubScreen.DASHBOARD }
            )
            return
        }
        ActiveSubScreen.DEALER_LEDGER -> {
            DealerLedgerScreen(
                user = user,
                orderRepo = orderRepo,
                authRepo = repository,
                onBack = { activeScreen = ActiveSubScreen.DASHBOARD }
            )
            return
        }
        ActiveSubScreen.REWARD_WALLET -> {
            RewardWalletScreen(
                user = user,
                payoutRepo = payoutRepo,
                authRepo = repository,
                onBack = { activeScreen = ActiveSubScreen.DASHBOARD }
            )
            return
        }
        ActiveSubScreen.PAYOUT_APPROVAL -> {
            PayoutApprovalScreen(
                user = user,
                payoutRepo = payoutRepo,
                onBack = { activeScreen = ActiveSubScreen.DASHBOARD }
            )
            return
        }
        ActiveSubScreen.DASHBOARD -> Unit
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(user.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(role.getDisplayName(isBn), style = MaterialTheme.typography.labelSmall)
                    }
                },
                actions = {
                    LanguageSwitcherButton()
                    IconButton(onClick = {
                        repository.logout()
                        onLogout()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (role) {
                UserRole.SUPER_ADMIN -> SuperAdminDashboard(
                    repository = repository,
                    isBn = isBn
                )
                UserRole.COMPANY_ADMIN -> CompanyAdminDashboard(
                    user = user,
                    repository = repository,
                    isBn = isBn,
                    onOpenCatalog = { activeScreen = ActiveSubScreen.PRODUCT_CATALOG },
                    onOpenQrGenerator = { activeScreen = ActiveSubScreen.BATCH_QR_GENERATOR },
                    onOpenOrders = { activeScreen = ActiveSubScreen.ORDER_MANAGEMENT },
                    onOpenLedger = { activeScreen = ActiveSubScreen.DEALER_LEDGER },
                    onOpenPayouts = { activeScreen = ActiveSubScreen.PAYOUT_APPROVAL }
                )
                UserRole.PRODUCTION_UNIT -> ProductionUnitDashboard(
                    user = user,
                    isBn = isBn,
                    onOpenCatalog = { activeScreen = ActiveSubScreen.PRODUCT_CATALOG },
                    onOpenQrGenerator = { activeScreen = ActiveSubScreen.BATCH_QR_GENERATOR },
                    onOpenScanner = { activeScreen = ActiveSubScreen.QR_SCANNER }
                )
                UserRole.DEPOT_WAREHOUSE -> DepotWarehouseDashboard(
                    user = user,
                    isBn = isBn,
                    onOpenScanner = { activeScreen = ActiveSubScreen.QR_SCANNER },
                    onOpenOrders = { activeScreen = ActiveSubScreen.ORDER_MANAGEMENT }
                )
                UserRole.FINANCE_MANAGER -> FinanceManagerDashboard(
                    user = user,
                    isBn = isBn,
                    onOpenOrders = { activeScreen = ActiveSubScreen.ORDER_MANAGEMENT },
                    onOpenLedger = { activeScreen = ActiveSubScreen.DEALER_LEDGER },
                    onOpenPayouts = { activeScreen = ActiveSubScreen.PAYOUT_APPROVAL }
                )
                UserRole.AREA_OFFICER -> AreaOfficerDashboard(
                    user = user,
                    isBn = isBn,
                    onCreateOrder = { activeScreen = ActiveSubScreen.CREATE_B2B_ORDER },
                    onOpenOrders = { activeScreen = ActiveSubScreen.ORDER_MANAGEMENT },
                    onOpenLedger = { activeScreen = ActiveSubScreen.DEALER_LEDGER }
                )
                UserRole.DISTRIBUTOR -> DistributorDashboard(
                    user = user,
                    isBn = isBn,
                    onOpenScanner = { activeScreen = ActiveSubScreen.QR_SCANNER },
                    onCreateOrder = { activeScreen = ActiveSubScreen.CREATE_B2B_ORDER },
                    onOpenOrders = { activeScreen = ActiveSubScreen.ORDER_MANAGEMENT },
                    onOpenLedger = { activeScreen = ActiveSubScreen.DEALER_LEDGER }
                )
                UserRole.RETAILER -> RetailerDashboard(
                    user = user,
                    supplyRepo = supplyRepo,
                    isBn = isBn,
                    onOpenScanner = { activeScreen = ActiveSubScreen.QR_SCANNER },
                    onOpenWallet = { activeScreen = ActiveSubScreen.REWARD_WALLET }
                )
                UserRole.MECHANIC -> MechanicDashboard(
                    user = user,
                    supplyRepo = supplyRepo,
                    isBn = isBn,
                    onOpenScanner = { activeScreen = ActiveSubScreen.QR_SCANNER },
                    onOpenWallet = { activeScreen = ActiveSubScreen.REWARD_WALLET }
                )
            }
        }
    }
}

@Composable
private fun SuperAdminDashboard(
    repository: AuthRepository,
    isBn: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var companies by remember { mutableStateOf<List<CompanyProfile>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var selectedCompany by remember { mutableStateOf<CompanyProfile?>(null) }

    suspend fun loadCompanies() {
        isLoading = true
        companies = repository.fetchAllCompanies().getOrDefault(emptyList())
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadCompanies()
    }

    val filteredCompanies = remember(companies, searchQuery) {
        if (searchQuery.isBlank()) companies
        else companies.filter {
            it.companyName.contains(searchQuery, ignoreCase = true) ||
            it.companyId.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isBn) "সুপার অ্যাডমিন কন্ট্রোল প্যানেল" else "Super Admin SaaS Panel",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBn) "মোট নিবন্ধিত কোম্পানি: ${companies.size} টি"
                            else "Total Registered Companies: ${companies.size}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    IconButton(onClick = { scope.launch { loadCompanies() } }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text(if (isBn) "কোম্পানির নাম বা Company ID খুঁজুন" else "Search Company Name or ID") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        if (isLoading) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        } else if (filteredCompanies.isEmpty()) {
            item {
                Text(if (isBn) "কোনো কোম্পানি পাওয়া যায়নি।" else "No companies found.")
            }
        }

        items(filteredCompanies) { comp ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(comp.companyName.ifBlank { "Unnamed Company" }, fontWeight = FontWeight.Bold)
                            Text("ID: ${comp.companyId}", style = MaterialTheme.typography.bodySmall)
                        }
                        AssistChip(
                            onClick = {},
                            label = { Text(comp.planId) }
                        )
                    }

                    Text(
                        text = if (isBn) "অবশিষ্ট QR কোটা: ${comp.remainingQrQuota} টি | স্ট্যাটাস: ${comp.subscriptionStatus}"
                        else "Remaining QR Quota: ${comp.remainingQrQuota} | Status: ${comp.subscriptionStatus}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Button(
                        onClick = { selectedCompany = comp },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "QR কোটা ও Pro প্ল্যান বাড়ান" else "Add QR Quota & Pro Plan")
                    }
                }
            }
        }
    }

    selectedCompany?.let { target ->
        var quotaInput by remember { mutableStateOf("2000") }
        var planInput by remember { mutableStateOf("PRO_GROWTH_MANUAL") }
        val presets = listOf("500", "2000", "10000", "50000")

        AlertDialog(
            onDismissRequest = { selectedCompany = null },
            title = {
                Text(
                    if (isBn) "${target.companyName}-এর কোটা বাড়ান"
                    else "Top-Up QR Quota: ${target.companyName}"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (isBn) "বর্তমান ব্যালেন্স: ${target.remainingQrQuota} QR"
                        else "Current Balance: ${target.remainingQrQuota} QRs",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = quotaInput == preset,
                                onClick = { quotaInput = preset },
                                label = { Text("+$preset") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = quotaInput,
                        onValueChange = { quotaInput = it },
                        label = { Text(if (isBn) "নতুন যোগ করার QR সংখ্যা" else "QR Quantity to Add") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = planInput,
                        onValueChange = { planInput = it },
                        label = { Text(if (isBn) "প্ল্যানের নাম (যেমন: PRO_MANUAL)" else "Plan Label (e.g. PRO_MANUAL)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val addAmt = quotaInput.toIntOrNull() ?: 0
                        scope.launch {
                            repository.addManualQrQuotaToCompany(target.companyId, addAmt, planInput)
                                .onSuccess {
                                    selectedCompany = null
                                    loadCompanies()
                                    Toast.makeText(
                                        context,
                                        if (isBn) "+$addAmt QR কোটা সফলভাবে যুক্ত হয়েছে!" else "+$addAmt QR Quota Added!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .onFailure {
                                    Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_LONG).show()
                                }
                        }
                    },
                    enabled = (quotaInput.toIntOrNull() ?: 0) > 0
                ) {
                    Text(if (isBn) "কোটা যোগ করুন" else "Confirm & Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedCompany = null }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun CompanyAdminDashboard(
    user: UserProfile,
    repository: AuthRepository,
    isBn: Boolean,
    onOpenCatalog: () -> Unit,
    onOpenQrGenerator: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenPayouts: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var company by remember { mutableStateOf<CompanyProfile?>(null) }
    var members by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var showAddStaffDialog by remember { mutableStateOf(false) }
    var showUpgradeDialog by remember { mutableStateOf(false) }

    val billingManager = remember {
        SaaSBillingManager(context) { productId, _ ->
            scope.launch {
                val quota = when (productId) {
                    "saas_starter_monthly" -> 2000
                    "saas_growth_monthly" -> 10000
                    else -> 50000
                }
                repository.updateCompanySubscription(user.companyId, productId, quota)
                company = repository.fetchCompanyProfile(user.companyId).getOrNull()
                Toast.makeText(context, "SaaS Pro Plan Activated!", Toast.LENGTH_LONG).show()
            }
        }
    }
    val playPlans by billingManager.availablePlans.collectAsState()

    LaunchedEffect(user.companyId) {
        billingManager.startConnection()
        company = repository.fetchCompanyProfile(user.companyId).getOrNull()
        members = repository.fetchCompanyMembers(user.companyId).getOrDefault(emptyList())
    }

    DisposableEffect(Unit) {
        onDispose { billingManager.endConnection() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = company?.companyName ?: "Loading...",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Company ID: ${user.companyId}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(user.companyId))
                            Toast.makeText(context, "Company ID Copied", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy ID")
                        }
                    }
                    Text(
                        text = if (isBn) "অবশিষ্ট QR কোটা: ${company?.remainingQrQuota ?: 0} টি | প্ল্যান: ${company?.planId ?: ""}"
                        else "Remaining QR Quota: ${company?.remainingQrQuota ?: 0} | Plan: ${company?.planId ?: ""}"
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onOpenCatalog, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Inventory2, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "প্রোডাক্ট SKU" else "Product SKUs")
                }
                Button(onClick = onOpenQrGenerator, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.QrCode2, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "QR ও A4 PDF" else "QR & A4 PDF")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(onClick = onOpenOrders, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "অর্ডার ও ইনভয়েস" else "Orders & Invoices")
                }
                FilledTonalButton(onClick = onOpenLedger, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "ডিলার লেজার" else "Dealer Ledger")
                }
            }
        }

        item {
            FilledTonalButton(onClick = onOpenPayouts, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Payments, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "মেকানিক / রিটেইলার ক্যাশব্যাক অনুমোদন" else "Cashback Payout Approvals (bKash/Nagad)")
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { showAddStaffDialog = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "স্টাফ / ডিপো যোগ" else "Add Staff / Depot")
                }
                OutlinedButton(
                    onClick = { showUpgradeDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "Pro প্ল্যান / QR" else "Upgrade Pro / QR")
                }
            }
        }

        item {
            Text(
                text = if (isBn) "প্রোডাকশন, ডিপো, সেলস ও ডিলার টিম (${members.size})" else "Production, Depot, Sales & Dealers (${members.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(members) { member ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(member.name, fontWeight = FontWeight.Bold)
                        Text(member.getUserRole().getDisplayName(isBn), style = MaterialTheme.typography.bodySmall)
                        if (member.territoryId.isNotBlank()) {
                            Text("Unit / Depot / Area: ${member.territoryId}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text(member.phone, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (showAddStaffDialog) {
        AddMemberDialog(
            isBn = isBn,
            onDismiss = { showAddStaffDialog = false },
            onConfirm = { name, phone, email, pass, selectedRole, locationTag ->
                scope.launch {
                    repository.createTeamOrDealerAccount(
                        context, user.companyId, name, phone, email, pass, selectedRole, locationTag
                    ).onSuccess {
                        members = repository.fetchCompanyMembers(user.companyId).getOrDefault(emptyList())
                        showAddStaffDialog = false
                        Toast.makeText(context, "Account Created Successfully", Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showUpgradeDialog) {
        UpgradeProPlanDialog(
            companyId = user.companyId,
            playPlans = playPlans,
            isBn = isBn,
            onDismiss = { showUpgradeDialog = false },
            onLaunchPlayBilling = { selectedProduct ->
                showUpgradeDialog = false
                if (activity != null) {
                    billingManager.launchSubscriptionFlow(activity, selectedProduct)
                }
            },
            onCopyCompanyId = {
                clipboard.setText(AnnotatedString(user.companyId))
                Toast.makeText(
                    context,
                    if (isBn) "Company ID কপি হয়েছে! সুপার অ্যাডমিনকে পাঠান।" else "Company ID Copied!",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}

@Composable
private fun UpgradeProPlanDialog(
    companyId: String,
    playPlans: List<ProductDetails>,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onLaunchPlayBilling: (ProductDetails) -> Unit,
    onCopyCompanyId: () -> Unit
) {
    val tiers = listOf(
        Triple("saas_starter_monthly", if (isBn) "Starter Pro (২,০০০ QR / মাস)" else "Starter Pro (2,000 QRs / mo)", "2,000 QRs"),
        Triple("saas_growth_monthly", if (isBn) "Growth Pro (১০,০০০ QR / মাস)" else "Growth Pro (10,000 QRs / mo)", "10,000 QRs"),
        Triple("saas_enterprise_monthly", if (isBn) "Enterprise Pro (৫০,০০০ QR / মাস)" else "Enterprise Pro (50,000 QRs / mo)", "50,000 QRs")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isBn) "Pro প্যাকেজ ও QR কোটা আপগ্রেড" else "Upgrade Pro Plan & QR Quota")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                tiers.forEach { (prodId, title, _) ->
                    val matchedPlayProduct = playPlans.find { it.productId == prodId }
                    val formattedPrice = matchedPlayProduct
                        ?.subscriptionOfferDetails
                        ?.firstOrNull()
                        ?.pricingPhases
                        ?.pricingPhaseList
                        ?.firstOrNull()
                        ?.formattedPrice

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(title, fontWeight = FontWeight.Bold)
                            if (matchedPlayProduct != null) {
                                Button(
                                    onClick = { onLaunchPlayBilling(matchedPlayProduct) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        if (isBn) "Google Play দিয়ে কিনুন (${formattedPrice ?: "Subscribe"})"
                                        else "Buy via Google Play (${formattedPrice ?: "Subscribe"})"
                                    )
                                }
                            } else {
                                Text(
                                    text = if (isBn) "Play Store সাবস্ক্রিপশন সংযুক্ত নেই (APK মোড)"
                                    else "Google Play Billing unavailable in direct APK mode",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text(
                    text = if (isBn) "অথবা বিকাশ / নগদ / ব্যাংকের মাধ্যমে ম্যানুয়ালি QR কোটা নিতে আপনার Company ID ($companyId) সুপার অ্যাডমিনকে পাঠান:"
                    else "Or share your Company ID ($companyId) with Super Admin for manual bKash/Nagad/Bank QR top-up:",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = onCopyCompanyId, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Company ID: $companyId")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বন্ধ করুন" else "Close")
            }
        }
    )
}

@Composable
private fun AddMemberDialog(
    isBn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, UserRole, String) -> Unit
) {
    val assignableRoles = listOf(
        UserRole.PRODUCTION_UNIT,
        UserRole.DEPOT_WAREHOUSE,
        UserRole.FINANCE_MANAGER,
        UserRole.AREA_OFFICER,
        UserRole.DISTRIBUTOR,
        UserRole.RETAILER
    )
    var selectedRole by remember { mutableStateOf(UserRole.PRODUCTION_UNIT) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var locationTag by remember { mutableStateOf("") }

    val locationLabel = when (selectedRole) {
        UserRole.PRODUCTION_UNIT -> if (isBn) "ফ্যাক্টরি / প্রোডাকশন ইউনিটের নাম" else "Factory / Production Unit Name"
        UserRole.DEPOT_WAREHOUSE -> if (isBn) "ডিপো / ওয়্যারহাউসের নাম (যেমন: Dhaka Depot)" else "Depot / Warehouse Name"
        else -> if (isBn) "এরিয়া / টেরিটরি" else "Territory / Area"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "নতুন সদস্য / ডিপো / ডিলার" else "Create Staff / Depot / Dealer") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                assignableRoles.forEach { role ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedRole == role, onClick = { selectedRole = role })
                        Text(role.getDisplayName(isBn), style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isBn) "নাম / ইনচার্জ" else "Staff / In-charge Name") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(if (isBn) "মোবাইল" else "Phone") }, singleLine = true)
                OutlinedTextField(value = locationTag, onValueChange = { locationTag = it }, label = { Text(locationLabel) }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(if (isBn) "লগইন ইমেইল" else "Login Email") }, singleLine = true)
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text(if (isBn) "পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)" else "Password (min 6 chars)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, phone, email, password, selectedRole, locationTag) },
                enabled = name.isNotBlank() && email.isNotBlank() && password.length >= 6
            ) {
                Text(if (isBn) "তৈরি করুন" else "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        }
    )
}

@Composable
private fun ProductionUnitDashboard(
    user: UserProfile,
    isBn: Boolean,
    onOpenCatalog: () -> Unit,
    onOpenQrGenerator: () -> Unit,
    onOpenScanner: () -> Unit
) {
    RoleModuleLayout(
        title = if (isBn) "প্রোডাকশন ইউনিট (${user.territoryId.ifBlank { "Main Factory" }})"
                else "Production Unit (${user.territoryId.ifBlank { "Main Factory" }})",
        subtitle = "Company ID: ${user.companyId}",
        modules = listOf(
            DashboardModule(
                Icons.Default.Inventory2,
                if (isBn) "প্রোডাক্ট SKU ক্যাটালগ" else "Product SKU Catalog",
                if (isBn) "নতুন পণ্য, প্যাক সাইজ ও রিওয়ার্ড পয়েন্ট সেট করুন" else "Manage manufactured SKUs & reward points",
                onClick = onOpenCatalog
            ),
            DashboardModule(
                Icons.Default.QrCode2,
                if (isBn) "ব্যাচ QR কোড তৈরি ও A4 স্টিকার PDF" else "Generate Batch QR & A4 Sticker PDF",
                if (isBn) "উৎপাদিত পণ্যের জন্য ইউনিক QR তৈরি ও প্রিন্ট করুন" else "Generate unique QR codes & export printable A4 sheet",
                onClick = onOpenQrGenerator
            ),
            DashboardModule(
                Icons.Default.Outbox,
                if (isBn) "ডিপোতে পণ্য প্রেরণ (Factory Out Scan)" else "Dispatch to Depot (QR Scan)",
                if (isBn) "QR স্ক্যান করে প্রস্তুত পণ্য ওয়্যারহাউসে পাঠান" else "Scan QR labels before sending batch to warehouse",
                onClick = onOpenScanner
            )
        )
    )
}

@Composable
private fun DepotWarehouseDashboard(
    user: UserProfile,
    isBn: Boolean,
    onOpenScanner: () -> Unit,
    onOpenOrders: () -> Unit
) {
    RoleModuleLayout(
        title = if (isBn) "ডিপো / ওয়্যারহাউস (${user.territoryId.ifBlank { "Central Depot" }})"
                else "Depot / Warehouse (${user.territoryId.ifBlank { "Central Depot" }})",
        subtitle = "Company ID: ${user.companyId}",
        modules = listOf(
            DashboardModule(
                Icons.Default.QrCodeScanner,
                if (isBn) "ডিপো QR স্ক্যানার (Stock In / Dispatch Out)" else "Depot QR Scanner (Stock In / Out)",
                if (isBn) "কারখানা থেকে রিসিভ করুন অথবা সেলস অর্ডার অনুযায়ী এরিয়া লক করে ডিসপ্যাচ করুন"
                else "Receive factory cartons or scan & lock territory for sales orders",
                onClick = onOpenScanner
            ),
            DashboardModule(
                Icons.Default.ReceiptLong,
                if (isBn) "অনুমোদিত সেলস অর্ডার ও চালান" else "Approved Sales Orders & Challans",
                if (isBn) "ফাইন্যান্স অনুমোদিত অর্ডার দেখে এরিয়ায় পণ্য পাঠান ও A4 চালান প্রিন্ট করুন"
                else "View finance-approved orders to dispatch & print A4 challans",
                onClick = onOpenOrders
            )
        )
    )
}

@Composable
private fun FinanceManagerDashboard(
    user: UserProfile,
    isBn: Boolean,
    onOpenOrders: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenPayouts: () -> Unit
) {
    RoleModuleLayout(
        title = "Company ID: ${user.companyId}",
        subtitle = if (isBn) "অর্ডার অনুমোদন, ডিলার লেজার ও ক্যাশব্যাক পেআউট" else "Order Approval, Dealer Ledger & Cashback Payouts",
        modules = listOf(
            DashboardModule(
                Icons.Default.ReceiptLong,
                if (isBn) "পেন্ডিং অর্ডার অনুমোদন ও A4 ইনভয়েস" else "Pending Order Approvals & A4 Invoices",
                if (isBn) "এরিয়া অফিসারের অর্ডার অনুমোদন করুন ও ডিজিটাল ইনভয়েস তৈরি করুন"
                else "Approve orders for depot dispatch & generate A4 PDF invoices",
                onClick = onOpenOrders
            ),
            DashboardModule(
                Icons.Default.AccountBalanceWallet,
                if (isBn) "ডিলার লেজার, বাকি ও পেমেন্ট ভেরিফিকেশন" else "Dealer Ledger, Dues & Payment Verification",
                if (isBn) "ডিলারের বাকি হিসাব দেখুন এবং ব্যাংক/বিকাশ পেমেন্ট ভেরিফাই করুন"
                else "Track dealer outstanding dues & verify TrxID payments",
                onClick = onOpenLedger
            ),
            DashboardModule(
                Icons.Default.Payments,
                if (isBn) "মেকানিক/রিটেইলার ক্যাশব্যাক পেআউট অনুমোদন" else "Cashback Payout Approvals (bKash/Nagad)",
                if (isBn) "মেকানিক ও রিটেইলারদের ক্যাশব্যাক রিকোয়েস্ট যাচাই করে TrxID দিন"
                else "Disburse bKash/Nagad cashback & record TrxID",
                onClick = onOpenPayouts
            )
        )
    )
}

@Composable
private fun AreaOfficerDashboard(
    user: UserProfile,
    isBn: Boolean,
    onCreateOrder: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenLedger: () -> Unit
) {
    RoleModuleLayout(
        title = "Territory: ${user.territoryId.ifBlank { "Assigned Zone" }}",
        subtitle = "Company ID: ${user.companyId}",
        modules = listOf(
            DashboardModule(
                Icons.Default.AddShoppingCart,
                if (isBn) "নতুন ডিলার অর্ডার প্লেস করুন" else "Place New Dealer Order",
                if (isBn) "নিজ এরিয়ার ডিলারের জন্য পণ্য ও ডিসকাউন্টসহ অর্ডার পাঠান"
                else "Submit B2B order with discount for finance & depot dispatch",
                onClick = onCreateOrder
            ),
            DashboardModule(
                Icons.Default.ReceiptLong,
                if (isBn) "অর্ডার স্ট্যাটাস ও A4 ইনভয়েস" else "My Orders & A4 Invoices",
                if (isBn) "অর্ডার অনুমোদন ও ডিপো ডিসপ্যাচ অবস্থা দেখুন" else "Track approval status & download A4 invoices",
                onClick = onOpenOrders
            ),
            DashboardModule(
                Icons.Default.AccountBalanceWallet,
                if (isBn) "ডিলার বাকি ও কালেকশন এন্ট্রি" else "Dealer Due & Payment Collection",
                if (isBn) "ডিলারের বাকি দেখুন ও পেমেন্ট রসিদ জমা দিন" else "Check dealer dues & submit payment TrxID",
                onClick = onOpenLedger
            )
        )
    )
}

@Composable
private fun DistributorDashboard(
    user: UserProfile,
    isBn: Boolean,
    onOpenScanner: () -> Unit,
    onCreateOrder: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenLedger: () -> Unit
) {
    RoleModuleLayout(
        title = "Dealer Portal (${user.companyId})",
        subtitle = "Territory: ${user.territoryId.ifBlank { "Main Zone" }}",
        modules = listOf(
            DashboardModule(
                Icons.Default.QrCodeScanner,
                if (isBn) "ডিপো থেকে আসা পণ্য রিসিভ স্ক্যান" else "Receive Depot Shipment (QR Scan)",
                if (isBn) "এরিয়া যাচাই করে স্টক রিসিভ করুন" else "Verify territory lock & add to dealer stock",
                onClick = onOpenScanner
            ),
            DashboardModule(
                Icons.Default.AddShoppingCart,
                if (isBn) "কোম্পানিতে নতুন অর্ডার দিন" else "Place New Purchase Order",
                if (isBn) "সরাসরি কোম্পানির কাছে নতুন স্টক অর্ডার পাঠান" else "Submit new B2B order to company",
                onClick = onCreateOrder
            ),
            DashboardModule(
                Icons.Default.ReceiptLong,
                if (isBn) "আমার ইনভয়েসসমূহ (A4 PDF)" else "My Invoices (A4 PDF)",
                if (isBn) "সব অর্ডার ও ডিজিটাল ইনভয়েস দেখুন" else "View order history & download A4 invoices",
                onClick = onOpenOrders
            ),
            DashboardModule(
                Icons.Default.AccountBalanceWallet,
                if (isBn) "আমার লেজার ও বাকি হিসাব" else "My Ledger & Due Balance",
                if (isBn) "মোট বিল, জমা ও বর্তমান বাকি দেখুন" else "View total billed, verified payments & net due",
                onClick = onOpenLedger
            )
        )
    )
}

@Composable
private fun RetailerDashboard(
    user: UserProfile,
    supplyRepo: SupplyChainRepository,
    isBn: Boolean,
    onOpenScanner: () -> Unit,
    onOpenWallet: () -> Unit
) {
    var points by remember { mutableIntStateOf(user.rewardPoints) }
    LaunchedEffect(user.uid) {
        points = supplyRepo.fetchUserPoints(user.uid)
    }

    RoleModuleLayout(
        title = "Retailer Shop (${user.companyId})",
        subtitle = if (isBn) "অর্জিত রিটেইলার পয়েন্ট: $points Pts (৳$points)" else "Earned Retailer Points: $points Pts (৳$points)",
        modules = listOf(
            DashboardModule(
                Icons.Default.QrCodeScanner,
                if (isBn) "পণ্য রিসিভ QR স্ক্যান" else "Scan Product QR",
                if (isBn) "আসল পণ্য যাচাই ও রিটেইলার বোনাস পয়েন্ট সংগ্রহ করুন" else "Verify authenticity & earn retailer points",
                onClick = onOpenScanner
            ),
            DashboardModule(
                Icons.Default.AccountBalanceWallet,
                if (isBn) "রিওয়ার্ড ওয়ালেট ও ক্যাশব্যাক উত্তোলন" else "Reward Wallet & Cashback Withdrawal",
                if (isBn) "বিকাশ / নগদে পয়েন্ট উত্তোলন ও স্ট্যাটাস দেখুন" else "Withdraw points via bKash/Nagad & view history",
                onClick = onOpenWallet
            )
        )
    )
}

@Composable
private fun MechanicDashboard(
    user: UserProfile,
    supplyRepo: SupplyChainRepository,
    isBn: Boolean,
    onOpenScanner: () -> Unit,
    onOpenWallet: () -> Unit
) {
    var points by remember { mutableIntStateOf(user.rewardPoints) }
    LaunchedEffect(user.uid) {
        points = supplyRepo.fetchUserPoints(user.uid)
    }

    RoleModuleLayout(
        title = if (isBn) "মেকানিক রিওয়ার্ড ওয়ালেট" else "Mechanic Reward Wallet",
        subtitle = if (isBn) "মোট ব্যালেন্স: $points Pts (৳$points) | ${user.phone}" else "Available Balance: $points Pts (৳$points) | ${user.phone}",
        modules = listOf(
            DashboardModule(
                Icons.Default.QrCodeScanner,
                if (isBn) "QR স্ক্যান করে পয়েন্ট জিতুন" else "Scan QR to Earn Cashback",
                if (isBn) "ক্যামেরা দিয়ে পণ্যের QR স্ক্যান করে সাথে সাথে পয়েন্ট নিন" else "Scan product QR with camera for instant points",
                onClick = onOpenScanner
            ),
            DashboardModule(
                Icons.Default.AccountBalanceWallet,
                if (isBn) "বিকাশ / নগদে ক্যাশব্যাক উত্তোলন ($points Pts)" else "Withdraw Cashback via bKash/Nagad ($points Pts)",
                if (isBn) "সঞ্চিত পয়েন্ট মোবাইলে উত্তোলন ও পেমেন্ট ইতিহাস দেখুন" else "Request mobile wallet payout & track status",
                onClick = onOpenWallet
            )
        )
    )
}

private data class DashboardModule(
    val icon: ImageVector,
    val title: String,
    val desc: String,
    val onClick: (() -> Unit)? = null
)

@Composable
private fun RoleModuleLayout(title: String, subtitle: String, modules: List<DashboardModule>) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(4.dp))
        modules.forEach { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (item.onClick != null) Modifier.clickable { item.onClick.invoke() } else Modifier)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(item.icon, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(item.desc, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
