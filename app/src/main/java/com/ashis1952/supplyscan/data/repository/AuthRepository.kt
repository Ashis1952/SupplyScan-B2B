package com.ashis1952.supplyscan.data.repository

import android.content.Context
import com.ashis1952.supplyscan.data.model.CompanyProfile
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.model.UserRole
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class AuthRepository {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    fun getCurrentUid(): String? = auth.currentUser?.uid

    fun logout() {
        auth.signOut()
    }

    suspend fun loginUser(email: String, password: String): Result<UserProfile> = runCatching {
        val authResult = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val uid = authResult.user?.uid ?: throw Exception("Login failed: User UID missing.")
        fetchUserProfile(uid).getOrThrow()
    }

    suspend fun fetchUserProfile(uid: String): Result<UserProfile> = runCatching {
        val snap = db.collection("users").document(uid).get().await()
        snap.toObject(UserProfile::class.java)
            ?: throw Exception("User profile record not found in Firestore.")
    }

    suspend fun fetchCompanyProfile(companyId: String): Result<CompanyProfile> = runCatching {
        val snap = db.collection("companies").document(companyId).get().await()
        snap.toObject(CompanyProfile::class.java)
            ?: throw Exception("Company profile not found.")
    }

    suspend fun fetchCompanyMembers(companyId: String): Result<List<UserProfile>> = runCatching {
        val snap = db.collection("users")
            .whereEqualTo("companyId", companyId)
            .get()
            .await()
        snap.toObjects(UserProfile::class.java)
    }

    suspend fun registerCompanyOwner(
        companyName: String,
        ownerName: String,
        phone: String,
        email: String,
        password: String,
        address: String = "",
        binNumber: String = ""
    ): Result<UserProfile> = runCatching {
        val authResult = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = authResult.user?.uid ?: throw Exception("Registration failed.")

        val companyId = "CMP-${Random.nextInt(100000, 999999)}"
        val companyProfile = CompanyProfile(
            companyId = companyId,
            companyName = companyName.trim(),
            address = address.trim(),
            binNumber = binNumber.trim(),
            ownerUid = uid,
            planId = "TRIAL_14_DAYS",
            subscriptionStatus = "ACTIVE",
            remainingQrQuota = 100
        )

        val ownerProfile = UserProfile(
            uid = uid,
            name = ownerName.trim(),
            email = email.trim(),
            phone = phone.trim(),
            role = UserRole.COMPANY_ADMIN.name,
            companyId = companyId,
            isActive = true
        )

        val batch = db.batch()
        batch.set(db.collection("companies").document(companyId), companyProfile)
        batch.set(db.collection("users").document(uid), ownerProfile)
        batch.commit().await()

        ownerProfile
    }

    private suspend fun createFieldPartnerInternal(
        name: String,
        phone: String,
        email: String,
        password: String,
        role: UserRole,
        companyId: String
    ): Result<UserProfile> = runCatching {
        val authResult = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = authResult.user?.uid ?: throw Exception("Registration failed.")

        val profile = UserProfile(
            uid = uid,
            name = name.trim(),
            email = email.trim(),
            phone = phone.trim(),
            role = role.name,
            companyId = companyId.trim().uppercase(),
            rewardPoints = 0,
            isActive = true
        )
        db.collection("users").document(uid).set(profile).await()
        profile
    }

    suspend fun registerFieldPartner(
        name: String,
        phone: String,
        email: String,
        password: String,
        role: UserRole = UserRole.MECHANIC,
        companyId: String = ""
    ): Result<UserProfile> = createFieldPartnerInternal(name, phone, email, password, role, companyId)

    suspend fun registerFieldPartner(
        name: String,
        phone: String,
        email: String,
        password: String,
        companyId: String,
        role: UserRole = UserRole.MECHANIC
    ): Result<UserProfile> = createFieldPartnerInternal(name, phone, email, password, role, companyId)

    suspend fun createTeamOrDealerAccount(
        context: Context,
        companyId: String,
        name: String,
        phone: String,
        email: String,
        password: String,
        role: UserRole,
        territoryId: String
    ): Result<UserProfile> = runCatching {
        val defaultApp = FirebaseApp.getInstance()
        val secondaryAppName = "SupplyScanSecondaryAuth"
        val secondaryApp = FirebaseApp.getApps(context).find { it.name == secondaryAppName }
            ?: FirebaseApp.initializeApp(context, defaultApp.options, secondaryAppName)

        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        val created = secondaryAuth.createUserWithEmailAndPassword(email.trim(), password).await()
        val newUid = created.user?.uid ?: throw Exception("Failed to create staff auth account.")
        secondaryAuth.signOut()

        val memberProfile = UserProfile(
            uid = newUid,
            name = name.trim(),
            email = email.trim(),
            phone = phone.trim(),
            role = role.name,
            companyId = companyId,
            territoryId = territoryId.trim(),
            isActive = true
        )

        db.collection("users").document(newUid).set(memberProfile).await()
        memberProfile
    }

    suspend fun updateCompanySubscription(
        companyId: String,
        planId: String,
        addQuota: Int
    ): Result<Unit> = runCatching {
        db.collection("companies").document(companyId)
            .update(
                mapOf(
                    "planId" to planId,
                    "subscriptionStatus" to "ACTIVE",
                    "remainingQrQuota" to FieldValue.increment(addQuota.toLong())
                )
            ).await()
    }

    suspend fun fetchAllCompanies(): Result<List<CompanyProfile>> = runCatching {
        val snap = db.collection("companies").get().await()
        snap.toObjects(CompanyProfile::class.java)
    }

    suspend fun addManualQrQuotaToCompany(
        companyId: String,
        addQuota: Int,
        planName: String,
        status: String = "ACTIVE"
    ): Result<Unit> = runCatching {
        if (addQuota <= 0) throw Exception("QR quota must be greater than 0")
        db.collection("companies").document(companyId)
            .update(
                mapOf(
                    "remainingQrQuota" to FieldValue.increment(addQuota.toLong()),
                    "planId" to planName.trim().ifBlank { "PRO_CUSTOM" },
                    "subscriptionStatus" to status
                )
            ).await()
    }
}
