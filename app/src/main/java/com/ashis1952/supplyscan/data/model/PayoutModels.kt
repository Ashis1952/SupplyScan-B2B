package com.ashis1952.supplyscan.data.model

enum class PayoutStatus(val labelEn: String, val labelBn: String) {
    PENDING("Pending Finance Payout", "পেমেন্টের অপেক্ষায়"),
    PAID("Paid (Cashback Sent)", "পরিশোধিত (ক্যাশব্যাক পাঠানো হয়েছে)"),
    REJECTED("Rejected (Points Refunded)", "বাতিল (পয়েন্ট ফেরত দেওয়া হয়েছে)");

    fun getDisplayName(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun fromString(value: String?): PayoutStatus {
            return entries.find { it.name == value } ?: PENDING
        }
    }
}

data class PayoutRequest(
    val requestId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userPhone: String = "",
    val userRole: String = "",
    val companyId: String = "",
    val pointsRequested: Int = 0,
    val amountBdt: Double = 0.0,
    val walletProvider: String = "bKash",
    val walletNumber: String = "",
    val status: String = PayoutStatus.PENDING.name,
    val paymentTrxId: String = "",
    val processedByName: String = "",
    val rejectionReason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val processedAt: Long = 0L
) {
    fun getPayoutStatus(): PayoutStatus = PayoutStatus.fromString(status)
}
