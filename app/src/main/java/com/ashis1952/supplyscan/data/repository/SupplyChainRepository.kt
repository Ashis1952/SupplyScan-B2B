package com.ashis1952.supplyscan.data.repository

import com.ashis1952.supplyscan.data.model.*
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SupplyChainRepository {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    suspend fun addProductSku(companyId: String, sku: ProductSku): Result<ProductSku> = runCatching {
        val docRef = db.collection("companies").document(companyId)
            .collection("products").document()
        val finalSku = sku.copy(
            skuId = docRef.id,
            companyId = companyId,
            createdAt = System.currentTimeMillis()
        )
        docRef.set(finalSku).await()
        finalSku
    }

    suspend fun fetchProductSkus(companyId: String): Result<List<ProductSku>> = runCatching {
        val snap = db.collection("companies").document(companyId)
            .collection("products")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .get()
            .await()
        snap.toObjects(ProductSku::class.java)
    }

    suspend fun generateBatchQrs(
        companyId: String,
        sku: ProductSku,
        batchNo: String,
        quantity: Int
    ): Result<List<QrUnitRecord>> = runCatching {
        if (quantity !in 1..200) throw Exception("Batch quantity must be between 1 and 200 per batch.")

        val companyRef = db.collection("companies").document(companyId)
        val companySnap = companyRef.get().await()
        val remainingQuota = companySnap.getLong("remainingQrQuota")?.toInt() ?: 0
        if (remainingQuota < quantity) {
            throw Exception("Insufficient QR Quota! Available: $remainingQuota, Requested: $quantity")
        }

        val generatedList = mutableListOf<QrUnitRecord>()
        val batchWrite = db.batch()
        val cleanCompTag = companyId.removePrefix("CMP-")

        repeat(quantity) {
            val randomToken = UUID.randomUUID().toString().replace("-", "").take(10).uppercase()
            val qrId = "SS-$cleanCompTag-$randomToken"

            val qrRecord = QrUnitRecord(
                qrId = qrId,
                companyId = companyId,
                skuId = sku.skuId,
                productName = sku.productName,
                packSize = sku.packSize,
                batchNo = batchNo.trim(),
                status = QrLifecycleStatus.GENERATED.name,
                mechanicPoints = sku.mechanicPoints,
                retailerPoints = sku.retailerPoints,
                createdAt = System.currentTimeMillis(),
                lastActionNote = "Generated at Production Unit"
            )

            val qrDocRef = companyRef.collection("qr_codes").document(qrId)
            val lookupDocRef = db.collection("global_qr_lookup").document(qrId)

            batchWrite.set(qrDocRef, qrRecord)
            batchWrite.set(lookupDocRef, GlobalQrLookup(qrId = qrId, companyId = companyId))
            generatedList.add(qrRecord)
        }

        batchWrite.update(companyRef, "remainingQrQuota", FieldValue.increment(-quantity.toLong()))
        batchWrite.commit().await()
        generatedList
    }

    suspend fun fetchRecentBatchQrs(companyId: String, limitCount: Long = 56): Result<List<QrUnitRecord>> = runCatching {
        val snap = db.collection("companies").document(companyId)
            .collection("qr_codes")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .get()
            .await()
        snap.toObjects(QrUnitRecord::class.java)
    }

    suspend fun fetchUserPoints(uid: String): Int {
        return try {
            val snap = db.collection("users").document(uid).get().await()
            snap.getLong("rewardPoints")?.toInt() ?: 0
        } catch (e: Exception) {
            0
        }
    }

    suspend fun processQrScan(
        rawQrText: String,
        user: UserProfile,
        depotActionMode: String = "DEPOT_IN",
        targetTerritory: String = ""
    ): ScanResultOutcome {
        val cleanQr = rawQrText.trim().uppercase()
        return try {
            val lookupSnap = db.collection("global_qr_lookup").document(cleanQr).get().await()
            val companyId = lookupSnap.getString("companyId")
                ?: return ScanResultOutcome(
                    success = false,
                    title = "Invalid / Counterfeit QR!",
                    message = "This QR code ($cleanQr) is not registered in SupplyScan B2B.",
                    isWarning = true
                )

            // কোম্পানির নিজস্ব স্টাফ বা ডিলার হলে অবশ্যই নিজ কোম্পানির QR হতে হবে
            if (user.getUserRole() != UserRole.MECHANIC && user.companyId.isNotBlank() && user.companyId != companyId) {
                return ScanResultOutcome(
                    success = false,
                    title = "Wrong Company Product!",
                    message = "This product belongs to another company ($companyId).",
                    isWarning = true
                )
            }

            val qrRef = db.collection("companies").document(companyId)
                .collection("qr_codes").document(cleanQr)
            val qrSnap = qrRef.get().await()
            val qr = qrSnap.toObject(QrUnitRecord::class.java)
                ?: return ScanResultOutcome(false, "Record Missing", "QR metadata missing.", true)

            when (user.getUserRole()) {
                UserRole.PRODUCTION_UNIT, UserRole.COMPANY_ADMIN -> {
                    qrRef.update(
                        mapOf(
                            "status" to QrLifecycleStatus.FACTORY_DISPATCHED.name,
                            "lastActionNote" to "Dispatched from Factory by ${user.name}"
                        )
                    ).await()
                    ScanResultOutcome(
                        success = true,
                        title = "Factory Dispatch Recorded",
                        message = "${qr.productName} (${qr.packSize}) | Batch: ${qr.batchNo} marked as FACTORY_DISPATCHED.",
                        qrRecord = qr
                    )
                }

                UserRole.DEPOT_WAREHOUSE -> {
                    val depotName = user.territoryId.ifBlank { "Central Depot" }
                    if (depotActionMode == "DEPOT_IN") {
                        qrRef.update(
                            mapOf(
                                "status" to QrLifecycleStatus.DEPOT_IN.name,
                                "assignedDepot" to depotName,
                                "lastActionNote" to "Received at $depotName by ${user.name}"
                            )
                        ).await()
                        ScanResultOutcome(
                            success = true,
                            title = "Depot Stock In ($depotName)",
                            message = "${qr.productName} (${qr.packSize}) added to $depotName inventory.",
                            qrRecord = qr
                        )
                    } else {
                        val cleanArea = targetTerritory.trim()
                        if (cleanArea.isBlank()) {
                            return ScanResultOutcome(
                                success = false,
                                title = "Target Area Required",
                                message = "Please enter Target Sales Territory / Area before scanning Depot Out.",
                                isWarning = true
                            )
                        }
                        qrRef.update(
                            mapOf(
                                "status" to QrLifecycleStatus.DEPOT_OUT.name,
                                "assignedDepot" to depotName,
                                "assignedTerritory" to cleanArea,
                                "lastActionNote" to "Dispatched from $depotName to Area: $cleanArea"
                            )
                        ).await()
                        ScanResultOutcome(
                            success = true,
                            title = "Dispatched to $cleanArea",
                            message = "${qr.productName} locked for territory '$cleanArea' & dispatched.",
                            qrRecord = qr
                        )
                    }
                }

                UserRole.DISTRIBUTOR -> {
                    if (qr.assignedTerritory.isNotBlank() &&
                        user.territoryId.isNotBlank() &&
                        !qr.assignedTerritory.equals(user.territoryId, ignoreCase = true)
                    ) {
                        return ScanResultOutcome(
                            success = false,
                            title = "Territory Encroachment Alert!",
                            message = "This product is locked for '${qr.assignedTerritory}', NOT your territory '${user.territoryId}'!",
                            isWarning = true,
                            qrRecord = qr
                        )
                    }
                    qrRef.update(
                        mapOf(
                            "status" to QrLifecycleStatus.DEALER_IN.name,
                            "lastActionNote" to "Received by Dealer ${user.name} (${user.territoryId})"
                        )
                    ).await()
                    ScanResultOutcome(
                        success = true,
                        title = "Dealer Stock Verified",
                        message = "${qr.productName} (${qr.packSize}) verified & received in ${user.territoryId}.",
                        qrRecord = qr
                    )
                }

                UserRole.RETAILER -> {
                    if (qr.status == QrLifecycleStatus.RETAILER_IN.name || qr.status == QrLifecycleStatus.REDEEMED.name) {
                        return ScanResultOutcome(
                            success = false,
                            title = "Already Scanned!",
                            message = "This QR sticker was already claimed earlier.",
                            isWarning = true,
                            qrRecord = qr
                        )
                    }
                    val pts = qr.retailerPoints
                    qrRef.update(
                        mapOf(
                            "status" to QrLifecycleStatus.RETAILER_IN.name,
                            "lastActionNote" to "Scanned by Retailer ${user.name}"
                        )
                    ).await()
                    if (pts > 0) {
                        db.collection("users").document(user.uid)
                            .update("rewardPoints", FieldValue.increment(pts.toLong())).await()
                    }
                    ScanResultOutcome(
                        success = true,
                        title = "Authentic Product (+$pts Pts)",
                        message = "${qr.productName} (${qr.packSize}) verified! $pts points added to your shop wallet.",
                        qrRecord = qr
                    )
                }

                else -> {
                    // MECHANIC / TECHNICIAN REWARD REDEMPTION
                    if (qr.status == QrLifecycleStatus.REDEEMED.name) {
                        return ScanResultOutcome(
                            success = false,
                            title = "QR Already Redeemed!",
                            message = "Warning: This QR code was already redeemed by ${qr.redeemedByName.ifBlank { "another user" }}.",
                            isWarning = true,
                            qrRecord = qr
                        )
                    }
                    val pts = qr.mechanicPoints
                    qrRef.update(
                        mapOf(
                            "status" to QrLifecycleStatus.REDEEMED.name,
                            "redeemedByUid" to user.uid,
                            "redeemedByName" to user.name,
                            "lastActionNote" to "Redeemed by Mechanic ${user.name} (${user.phone})"
                        )
                    ).await()
                    if (pts > 0) {
                        db.collection("users").document(user.uid)
                            .update("rewardPoints", FieldValue.increment(pts.toLong())).await()
                    }
                    ScanResultOutcome(
                        success = true,
                        title = "Congratulations! +$pts Points",
                        message = "Original ${qr.productName} (${qr.packSize}) verified. $pts reward points added!",
                        qrRecord = qr
                    )
                }
            }
        } catch (e: Exception) {
            ScanResultOutcome(
                success = false,
                title = "Scan Error",
                message = e.localizedMessage ?: "Failed to process QR code.",
                isWarning = true
            )
        }
    }
}
