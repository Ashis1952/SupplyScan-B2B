package com.ashis1952.supplyscan.ui.dashboards

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import com.ashis1952.supplyscan.core.billing.SaaSBillingManager
import com.ashis1952.supplyscan.core.locale.LanguageManager
import com.ashis1952.supplyscan.core.locale.LanguageSwitcherButton
import com.ashis1952.supplyscan.data.model.CompanyProfile
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.model.UserRole
import com.ashis1952.supplyscan.data.repository.AuthRepository
import com.ashis1952.supplyscan.data.repository.SupplyChainRepository
import com.ashis1952.supplyscan.ui.production.BatchQrGeneratorScreen
import com.ashis1952.supplyscan.ui.production.ProductCatalogScreen
import com.ashis1952.supplyscan.ui.scanner.QrScannerScreen
import kotlinx.coroutines.launch

private enum class ActiveSubScreen {
    DASHBOARD,
    PRODUCT_CATALOG,
    BATCH_QR_GENERATOR,
    QR_SCANNER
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
                UserRole.SUPER_ADMIN -> SuperAdminDashboard(isBn)
                UserRole.COMPANY_ADMIN -> CompanyAdminDashboard(
                    user = user,
                    repository = repository,
                    isBn = isBn,
                    onOpenCatalog = { activeScreen = ActiveSubScreen.PRODUCT_CATALOG },
                    onOpenQrGenerator = { activeScreen = ActiveSubScreen.BATCH_QR_GENERATOR }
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
                    onOpenScanner = { activeScreen = ActiveSubScreen.QR_SCANNER }
                )
                UserRole.FINANCE_MANAGER -> FinanceManagerDashboard(user, isBn)
                UserRole.AREA_OFFICER -> AreaOfficerDashboard(user, isBn)
                UserRole.DISTRIBUTOR -> DistributorDashboard(
                    user = user,
                    isBn = isBn,
                    onOpenScanner = { activeScreen = ActiveSubScreen.QR_SCANNER }
                )
                UserRole.RETAILER -> RetailerDashboard(
                    user = user,
                    supplyRepo = supplyRepo,
                    isBn = isBn,
                    onOpenScanner = { activeScreen = ActiveSubScreen.QR_SCANNER }
                )
                UserRole.MECHANIC -> MechanicDashboard(
                    user = user,
                    supplyRepo = supplyRepo,
                    isBn = isBn,
                    onOpenScanner = { activeScreen = ActiveSubScreen.QR_SCANNER }
                )
            }
        }
    }
}

@Composable
private fun CompanyAdminDashboard(
    user: UserProfile,
    repository: AuthRepository,
    isBn: Boolean,
    onOpenCatalog: () -> Unit,
    onOpenQrGenerator: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var company by remember { mutableStateOf<CompanyProfile?>(null) }
    var members by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var showAddStaffDialog by remember { mutableStateOf(false) }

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
                Toast.makeText(context, "SaaS Plan Activated!", Toast.LENGTH_LONG).show()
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
                Button(
                    onClick = onOpenCatalog,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Inventory2, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "প্রোডাক্ট SKU" else "Product SKUs")
                }
                Button(
                    onClick = onOpenQrGenerator,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "QR ও A4 PDF" else "QR & A4 PDF")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { showAddStaffDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "স্টাফ / ডিপো যোগ" else "Add Staff / Depot")
                }
                OutlinedButton(
                    onClick = {
                        val firstPlan = playPlans.firstOrNull()
                        if (activity != null && firstPlan != null) {
                            billingManager.launchSubscriptionFlow(activity, firstPlan)
                        } else {
                            Toast.makeText(
                                context,
                                if (isBn) "Play Console-এ সাবস্ক্রিপশন আইডি যুক্ত হলে পেমেন্ট চালু হবে"
                                else "Configure Play Console Subscription IDs to test billing",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "প্ল্যান আপগ্রেড" else "Upgrade SaaS")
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
    onOpenScanner: () -> Unit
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
            )
        )
    )
}

@Composable
private fun SuperAdminDashboard(isBn: Boolean) {
    RoleModuleLayout(
        title = if (isBn) "SaaS প্ল্যাটফর্ম কন্ট্রোল প্যানেল" else "SaaS Platform Control Panel",
        subtitle = if (isBn) "নিবন্ধিত কোম্পানি, সাবস্ক্রিপশন ও QR কোটা মনিটরিং" else "Registered Companies, Subscriptions & QR Quotas",
        modules = listOf(
            DashboardModule(Icons.Default.Business, if (isBn) "সকল কোম্পানি (Tenants)" else "All Tenant Companies", "Active SaaS accounts"),
            DashboardModule(Icons.Default.WorkspacePremium, if (isBn) "সাবস্ক্রিপশন প্ল্যানসমূহ" else "SaaS Subscription Tiers", "Starter / Growth / Enterprise")
        )
    )
}

@Composable
private fun FinanceManagerDashboard(user: UserProfile, isBn: Boolean) {
    RoleModuleLayout(
        title = "Company ID: ${user.companyId}",
        subtitle = if (isBn) "অর্ডার অনুমোদন, ইনভয়েস ও ডিলার লেজার" else "Order Approval, Invoicing & Dealer Ledger",
        modules = listOf(
            DashboardModule(Icons.Default.ReceiptLong, if (isBn) "পেন্ডিং অর্ডার অনুমোদন" else "Pending Order Approvals", "Verify credit limit & approve for Depot dispatch"),
            DashboardModule(Icons.Default.AccountBalanceWallet, if (isBn) "ডিলার বাকি ও পেমেন্ট ভেরিফিকেশন" else "Dealer Due & Payment Verification", "Reconcile TrxID & ledger")
        )
    )
}

@Composable
private fun AreaOfficerDashboard(user: UserProfile, isBn: Boolean) {
    RoleModuleLayout(
        title = "Territory: ${user.territoryId.ifBlank { "Assigned Zone" }}",
        subtitle = "Company ID: ${user.companyId}",
        modules = listOf(
            DashboardModule(Icons.Default.LocalShipping, if (isBn) "ডিপোতে ডিলার অর্ডার পাঠান" else "Place Dealer Order to Depot", "Create B2B order for warehouse dispatch"),
            DashboardModule(Icons.Default.People, if (isBn) "এরিয়া ডিলার ও রিটেইলার" else "Territory Dealers & Retailers", "Monitor stock & targets")
        )
    )
}

@Composable
private fun DistributorDashboard(
    user: UserProfile,
    isBn: Boolean,
    onOpenScanner: () -> Unit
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
            DashboardModule(Icons.Default.ReceiptLong, if (isBn) "নতুন অর্ডার ও বাকি হিসাব" else "New Order & My Ledger", "View invoices & due balance")
        )
    )
}

@Composable
private fun RetailerDashboard(
    user: UserProfile,
    supplyRepo: SupplyChainRepository,
    isBn: Boolean,
    onOpenScanner: () -> Unit
) {
    var points by remember { mutableIntStateOf(user.rewardPoints) }
    LaunchedEffect(user.uid) {
        points = supplyRepo.fetchUserPoints(user.uid)
    }

    RoleModuleLayout(
        title = "Retailer Shop (${user.companyId})",
        subtitle = if (isBn) "অর্জিত রিটেইলার পয়েন্ট: $points Pts" else "Earned Retailer Points: $points Pts",
        modules = listOf(
            DashboardModule(
                Icons.Default.QrCodeScanner,
                if (isBn) "পণ্য রিসিভ QR স্ক্যান" else "Scan Product QR",
                if (isBn) "আসল পণ্য যাচাই ও রিটেইলার বোনাস পয়েন্ট সংগ্রহ করুন" else "Verify authenticity & earn retailer points",
                onClick = onOpenScanner
            ),
            DashboardModule(Icons.Default.Store, if (isBn) "ডিলারের কাছে অর্ডার" else "Order from Distributor", "Restock shop inventory")
        )
    )
}

@Composable
private fun MechanicDashboard(
    user: UserProfile,
    supplyRepo: SupplyChainRepository,
    isBn: Boolean,
    onOpenScanner: () -> Unit
) {
    var points by remember { mutableIntStateOf(user.rewardPoints) }
    LaunchedEffect(user.uid) {
        points = supplyRepo.fetchUserPoints(user.uid)
    }

    RoleModuleLayout(
        title = if (isBn) "মেকানিক রিওয়ার্ড ওয়ালেট" else "Mechanic Reward Wallet",
        subtitle = if (isBn) "মোট অর্জিত পয়েন্ট: $points Pts | ${user.phone}" else "Available Points: $points Pts | ${user.phone}",
        modules = listOf(
            DashboardModule(
                Icons.Default.QrCodeScanner,
                if (isBn) "QR স্ক্যান করে পয়েন্ট জিতুন" else "Scan QR to Earn Cashback",
                if (isBn) "ক্যামেরা দিয়ে পণ্যের QR স্ক্যান করে সাথে সাথে পয়েন্ট নিন" else "Scan product QR with camera for instant points",
                onClick = onOpenScanner
            ),
            DashboardModule(
                Icons.Default.AccountBalanceWallet,
                if (isBn) "আমার ব্যালেন্স: $points পয়েন্ট" else "My Wallet Balance: $points Points",
                if (isBn) "বিকাশ / নগদে উত্তোলনের জন্য পয়েন্ট জমা করুন" else "Accumulate points for bKash / Nagad withdrawal"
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
