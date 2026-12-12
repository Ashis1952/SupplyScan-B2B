package com.ashis1952.supplyscan.data.model

enum class UserRole(val labelEn: String, val labelBn: String) {
    SUPER_ADMIN("Super Admin (SaaS Owner)", "সুপার অ্যাডমিন (প্ল্যাটফর্ম মালিক)"),
    COMPANY_ADMIN("Company Admin / Owner", "কোম্পানি অ্যাডমিন / মালিক"),
    PRODUCTION_UNIT("Production Unit / Factory", "প্রোডাকশন ইউনিট / কারখানা"),
    DEPOT_WAREHOUSE("Depot / Warehouse Staff", "ডিপো / ওয়্যারহাউস স্টাফ"),
    FINANCE_MANAGER("Accounts / Finance Manager", "অ্যাকাউন্টস ও ফাইন্যান্স ম্যানেজার"),
    AREA_OFFICER("Area / Marketing Officer", "এরিয়া / মার্কেটিং অফিসার"),
    DISTRIBUTOR("Distributor / Dealer", "ডিস্ট্রিবিউটর / ডিলার"),
    RETAILER("Retailer / Shop Owner", "রিটেইলার / দোকান মালিক"),
    MECHANIC("Mechanic / Technician", "মেকানিক / টেকনিশিয়ান");

    fun getDisplayName(isBangla: Boolean): String = if (isBangla) labelBn else labelEn

    companion object {
        fun fromString(value: String?): UserRole {
            return entries.find { it.name == value } ?: MECHANIC
        }
    }
}

data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.MECHANIC.name,
    val companyId: String = "",
    val lastCompanyId: String = "",
    val territoryId: String = "",
    val parentDistributorId: String = "",
    val rewardPoints: Int = 0,
    val isActive: Boolean = true
) {
    fun getUserRole(): UserRole = UserRole.fromString(role)
}

data class CompanyProfile(
    val companyId: String = "",
    val companyName: String = "",
    val address: String = "",
    val binNumber: String = "",
    val ownerUid: String = "",
    val planId: String = "TRIAL_14_DAYS",
    val subscriptionStatus: String = "ACTIVE",
    val remainingQrQuota: Int = 100
)

enum class QrLifecycleStatus {
    GENERATED,
    FACTORY_DISPATCHED,
    DEPOT_IN,
    DEPOT_OUT,
    DEALER_IN,
    RETAILER_IN,
    REDEEMED
}
