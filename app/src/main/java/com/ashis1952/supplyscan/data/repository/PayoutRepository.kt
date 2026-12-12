package com.ashis1952.supplyscan.data.repository

import com.ashis1952.supplyscan.data.model.PayoutRequest
import com.ashis1952.supplyscan.data.model.PayoutStatus
import com.ashis1952.supplyscan.data.model.UserProfile
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class PayoutRepository {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    suspend fun submitPayoutRequest(
        uid: String,
        manualCompanyId: String,
        points: Int,
        walletProvider: String,
        walletNumber: String
    ): Result<PayoutRequest> = runCatching {
        if (points < 10) throw Exception("Minimum withdrawal is 10 points (৳10).")
        val cleanPhone = walletNumber.trim()
        if (cleanPhone.length < 11) throw Exception("Enter a valid 11-digit mobile wallet number.")

        val userRef = db.collection("users").document(uid)
        val userSnap = userRef.get().await()
        val freshUser = userSnap.toObject(UserProfile::class.java)
            ?: throw Exception("User profile not found.")

        if (freshUser.rewardPoints < points) {
            throw Exception("Insufficient points! Available: ${freshUser.rewardPoints} Pts")
        }

        val effectiveCompanyId = manualCompanyId.trim().uppercase()
            .ifBlank { freshUser.companyId }
            .ifBlank { freshUser.lastCompanyId }

        if (effectiveCompanyId.isBlank()) {
            throw Exception("Company ID not linked yet. Please scan a product QR or enter Company ID.")
        }

        val reqRef = db.collection("payout_requests").document()
        val request = PayoutRequest(
            requestId = reqRef.id,
            userId = freshUser.uid,
            userName = freshUser.name,
            userPhone = freshUser.phone,
            userRole = freshUser.role,
            companyId = effectiveCompanyId,
            pointsRequested = points,
            amountBdt = points.toDouble(), // 1 Point = ৳1 BDT
            walletProvider = walletProvider,
            walletNumber = cleanPhone,
            status = PayoutStatus.PENDING.name,
            createdAt = System.currentTimeMillis()
        )

        val batch = db.batch()
        batch.update(userRef, "rewardPoints", FieldValue.increment(-points.toLong()))
        batch.set(reqRef, request)
        batch.commit().await()
        request
    }

    suspend fun fetchMyPayoutRequests(uid: String): Result<List<PayoutRequest>> = runCatching {
        val snap = db.collection("payout_requests")
            .whereEqualTo("userId", uid)
            .get()
            .await()
        snap.toObjects(PayoutRequest::class.java).sortedByDescending { it.createdAt }
    }

    suspend fun fetchCompanyPayoutRequests(companyId: String): Result<List<PayoutRequest>> = runCatching {
        val snap = db.collection("payout_requests")
            .whereEqualTo("companyId", companyId)
            .get()
            .await()
        snap.toObjects(PayoutRequest::class.java).sortedByDescending { it.createdAt }
    }

    suspend fun approveAndPayRequest(
        request: PayoutRequest,
        trxId: String,
        approver: UserProfile
    ): Result<Unit> = runCatching {
        if (request.getPayoutStatus() != PayoutStatus.PENDING) {
            throw Exception("Request is already processed.")
        }
        val cleanTrx = trxId.trim()
        if (cleanTrx.isBlank()) throw Exception("Please enter bKash/Nagad Transaction ID.")

        db.collection("payout_requests").document(request.requestId)
            .update(
                mapOf(
                    "status" to PayoutStatus.PAID.name,
                    "paymentTrxId" to cleanTrx,
                    "processedByName" to approver.name,
                    "processedAt" to System.currentTimeMillis()
                )
            ).await()
    }

    suspend fun rejectAndRefundRequest(
        request: PayoutRequest,
        reason: String,
        approver: UserProfile
    ): Result<Unit> = runCatching {
        if (request.getPayoutStatus() != PayoutStatus.PENDING) {
            throw Exception("Request is already processed.")
        }

        val reqRef = db.collection("payout_requests").document(request.requestId)
        val userRef = db.collection("users").document(request.userId)

        val batch = db.batch()
        batch.update(
            reqRef,
            mapOf(
                "status" to PayoutStatus.REJECTED.name,
                "rejectionReason" to reason.trim().ifBlank { "Rejected by Finance" },
                "processedByName" to approver.name,
                "processedAt" to System.currentTimeMillis()
            )
        )
        batch.update(userRef, "rewardPoints", FieldValue.increment(request.pointsRequested.toLong()))
        batch.commit().await()
    }
}
