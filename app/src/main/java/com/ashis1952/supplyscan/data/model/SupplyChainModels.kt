package com.ashis1952.supplyscan.data.model

data class ProductSku(
    val skuId: String = "",
    val companyId: String = "",
    val productName: String = "",
    val packSize: String = "",
    val category: String = "",
    val dealerPrice: Double = 0.0,
    val mrp: Double = 0.0,
    val mechanicPoints: Int = 0,
    val retailerPoints: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class QrUnitRecord(
    val qrId: String = "",
    val companyId: String = "",
    val skuId: String = "",
    val productName: String = "",
    val packSize: String = "",
    val batchNo: String = "",
    val status: String = QrLifecycleStatus.GENERATED.name,
    val assignedDepot: String = "",
    val assignedTerritory: String = "",
    val mechanicPoints: Int = 0,
    val retailerPoints: Int = 0,
    val redeemedByUid: String = "",
    val redeemedByName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastActionNote: String = ""
)

data class GlobalQrLookup(
    val qrId: String = "",
    val companyId: String = ""
)

data class ScanResultOutcome(
    val success: Boolean,
    val title: String,
    val message: String,
    val isWarning: Boolean = false,
    val qrRecord: QrUnitRecord? = null
)
