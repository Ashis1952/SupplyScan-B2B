package com.ashis1952.supplyscan.data.model

enum class OrderStatus(val labelEn: String, val labelBn: String) {
    PENDING_APPROVAL("Pending Finance Approval", "ফাইন্যান্স অনুমোদনের অপেক্ষায়"),
    APPROVED("Approved (Ready for Depot)", "অনুমোদিত (ডিপো ডিসপ্যাচের জন্য প্রস্তুত)"),
    DISPATCHED("Dispatched from Depot", "ডিপো থেকে প্রেরণ করা হয়েছে"),
    REJECTED("Rejected", "বাতিলকৃত");

    fun getDisplayName(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun fromString(value: String?): OrderStatus {
            return entries.find { it.name == value } ?: PENDING_APPROVAL
        }
    }
}

data class OrderLineItem(
    val skuId: String = "",
    val productName: String = "",
    val packSize: String = "",
    val unitPrice: Double = 0.0,
    val quantity: Int = 0,
    val lineTotal: Double = 0.0
)

data class B2BOrder(
    val orderId: String = "",
    val invoiceNo: String = "",
    val companyId: String = "",
    val dealerUid: String = "",
    val dealerName: String = "",
    val dealerPhone: String = "",
    val territoryId: String = "",
    val placedByUid: String = "",
    val placedByName: String = "",
    val placedByRole: String = "",
    val items: List<OrderLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discountPercent: Double = 0.0,
    val discountAmount: Double = 0.0,
    val netPayable: Double = 0.0,
    val status: String = OrderStatus.PENDING_APPROVAL.name,
    val approvedByName: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val approvedAt: Long = 0L
) {
    fun getOrderStatus(): OrderStatus = OrderStatus.fromString(status)
}

data class DealerLedgerEntry(
    val entryId: String = "",
    val companyId: String = "",
    val dealerUid: String = "",
    val dealerName: String = "",
    val territoryId: String = "",
    val entryType: String = "DEBIT", // DEBIT = Invoice Bill, CREDIT = Payment Received
    val amount: Double = 0.0,
    val referenceNo: String = "", // Invoice No or Bank/bKash TrxID
    val paymentMethod: String = "", // Invoice / Bank / bKash / Nagad / Cash
    val status: String = "VERIFIED", // VERIFIED or PENDING_VERIFY
    val recordedByName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
