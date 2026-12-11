package com.ashis1952.supplyscan.data.repository

import com.ashis1952.supplyscan.data.model.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class OrderLedgerRepository {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    suspend fun placeB2BOrder(
        companyId: String,
        dealer: UserProfile,
        placedBy: UserProfile,
        items: List<OrderLineItem>,
        discountPercent: Double,
        notes: String
    ): Result<B2BOrder> = runCatching {
        if (items.isEmpty()) throw Exception("Please add at least one product item.")

        val subtotal = items.sumOf { it.lineTotal }
        val cleanDiscount = discountPercent.coerceIn(0.0, 100.0)
        val discountAmount = (subtotal * cleanDiscount) / 100.0
        val netPayable = subtotal - discountAmount

        val orderRef = db.collection("companies").document(companyId)
            .collection("orders").document()
        val invoiceNo = "INV-${Random.nextInt(100000, 999999)}"

        val order = B2BOrder(
            orderId = orderRef.id,
            invoiceNo = invoiceNo,
            companyId = companyId,
            dealerUid = dealer.uid,
            dealerName = dealer.name,
            dealerPhone = dealer.phone,
            territoryId = dealer.territoryId.ifBlank { placedBy.territoryId },
            placedByUid = placedBy.uid,
            placedByName = placedBy.name,
            placedByRole = placedBy.role,
            items = items,
            subtotal = subtotal,
            discountPercent = cleanDiscount,
            discountAmount = discountAmount,
            netPayable = netPayable,
            status = OrderStatus.PENDING_APPROVAL.name,
            notes = notes.trim(),
            createdAt = System.currentTimeMillis()
        )
        orderRef.set(order).await()
        order
    }

    suspend fun fetchOrders(companyId: String): Result<List<B2BOrder>> = runCatching {
        val snap = db.collection("companies").document(companyId)
            .collection("orders")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .get()
            .await()
        snap.toObjects(B2BOrder::class.java)
    }

    suspend fun approveOrderAndPostToLedger(
        companyId: String,
        order: B2BOrder,
        approver: UserProfile
    ): Result<Unit> = runCatching {
        if (order.getOrderStatus() != OrderStatus.PENDING_APPROVAL) {
            throw Exception("Order is already processed.")
        }

        val compRef = db.collection("companies").document(companyId)
        val orderRef = compRef.collection("orders").document(order.orderId)
        val ledgerRef = compRef.collection("ledger_entries").document()

        val debitEntry = DealerLedgerEntry(
            entryId = ledgerRef.id,
            companyId = companyId,
            dealerUid = order.dealerUid,
            dealerName = order.dealerName,
            territoryId = order.territoryId,
            entryType = "DEBIT",
            amount = order.netPayable,
            referenceNo = order.invoiceNo,
            paymentMethod = "B2B Invoice",
            status = "VERIFIED",
            recordedByName = approver.name,
            createdAt = System.currentTimeMillis()
        )

        val batch = db.batch()
        batch.update(
            orderRef,
            mapOf(
                "status" to OrderStatus.APPROVED.name,
                "approvedByName" to approver.name,
                "approvedAt" to System.currentTimeMillis()
            )
        )
        batch.set(ledgerRef, debitEntry)
        batch.commit().await()
    }

    suspend fun updateOrderStatus(
        companyId: String,
        orderId: String,
        newStatus: OrderStatus
    ): Result<Unit> = runCatching {
        db.collection("companies").document(companyId)
            .collection("orders").document(orderId)
            .update("status", newStatus.name)
            .await()
    }

    suspend fun recordDealerPayment(
        companyId: String,
        dealer: UserProfile,
        amount: Double,
        paymentMethod: String,
        trxReference: String,
        recordedBy: UserProfile
    ): Result<DealerLedgerEntry> = runCatching {
        if (amount <= 0.0) throw Exception("Payment amount must be greater than zero.")

        val ledgerRef = db.collection("companies").document(companyId)
            .collection("ledger_entries").document()

        val isAutoVerified = recordedBy.getUserRole() == UserRole.FINANCE_MANAGER ||
                recordedBy.getUserRole() == UserRole.COMPANY_ADMIN

        val entry = DealerLedgerEntry(
            entryId = ledgerRef.id,
            companyId = companyId,
            dealerUid = dealer.uid,
            dealerName = dealer.name,
            territoryId = dealer.territoryId,
            entryType = "CREDIT",
            amount = amount,
            referenceNo = trxReference.trim().ifBlank { "CASH-${Random.nextInt(1000, 9999)}" },
            paymentMethod = paymentMethod,
            status = if (isAutoVerified) "VERIFIED" else "PENDING_VERIFY",
            recordedByName = recordedBy.name,
            createdAt = System.currentTimeMillis()
        )
        ledgerRef.set(entry).await()
        entry
    }

    suspend fun verifyPaymentEntry(
        companyId: String,
        entryId: String
    ): Result<Unit> = runCatching {
        db.collection("companies").document(companyId)
            .collection("ledger_entries").document(entryId)
            .update("status", "VERIFIED")
            .await()
    }

    suspend fun fetchLedgerEntries(companyId: String): Result<List<DealerLedgerEntry>> = runCatching {
        val snap = db.collection("companies").document(companyId)
            .collection("ledger_entries")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .get()
            .await()
        snap.toObjects(DealerLedgerEntry::class.java)
    }
}
