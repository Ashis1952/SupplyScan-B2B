package com.ashis1952.supplyscan.data.repository

import android.content.Context
import com.ashis1952.supplyscan.data.model.CompanyProfile
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.model.UserRole
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class AuthRepository {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    fun getCurrentUid(): String? = auth.currentUser?.uid

    suspend fun fetchUserProfile(uid: String): Result<UserProfile> = runCatching {
        val doc = db.collection("users").document(uid).get().await()
        doc.toObject(UserProfile::class.java)
            ?: throw Exception("User profile not found in database.")
    }

    suspend fun fetchCompanyProfile(companyId: String): Result<CompanyProfile> = runCatching {
        if (companyId.isBlank()) throw Exception("No company linked.")
        val doc = db.collection("companies").document(companyId).get().await()
        doc.toObject(CompanyProfile::class.java)
            ?: throw Exception("Company details not found.")
    }

    suspend fun loginUser(email: String, password: String): Result<UserProfile> = runCatching {
        val authResult = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val uid = authResult.user?.uid ?: throw Exception("Authentication failed.")
        fetchUserProfile(uid).getOrThrow()
    }

    suspend fun registerCompanyOwner(
        ownerName: String,
        companyName: String,
        phone: String,
        email: String,
        password: String
    ): Result<UserProfile> = runCatching {
        val authResult = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = authResult.user?.uid ?: throw Exception("Account creation failed.")

        val generatedCompanyId = "CMP-" + Random.nextInt(100000, 999999)

        val company = CompanyProfile(
            companyId = generatedCompanyId,
            companyName = companyName.trim(),
            ownerUid = uid,
            planId = "TRIAL_14_DAYS",
            subscriptionStatus = "ACTIVE",
            remainingQrQuota = 100
        )

        val userProfile = UserProfile(
            uid = uid,
            name = ownerName.trim(),
            email = email.trim(),
            phone = phone.trim(),
            role = UserRole.COMPANY_ADMIN.name,
            companyId = generatedCompanyId,
            isActive = true
        )

        db.collection("companies").document(generatedCompanyId).set(company).await()
        db.collection("users").document(uid).set(userProfile).await()
        userProfile
    }

    suspend fun registerFieldPartner(
        name: String,
        phone: String,
        email: String,
        password: String,
        role: UserRole,
        companyId: String
    ): Result<UserProfile> = runCatching {
        val cleanCompanyId = companyId.trim().uppercase()
        if (role == UserRole.RETAILER && cleanCompanyId.isBlank()) {
            throw Exception("Retailer must enter a valid Company ID.")
        }
        if (cleanCompanyId.isNotBlank()) {
            val compSnap = db.collection("companies").document(cleanCompanyId).get().await()
            if (!compSnap.exists()) {
                throw Exception("Invalid Company ID: $cleanCompanyId")
            }
        }

        val authResult = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = authResult.user?.uid ?: throw Exception("Registration failed.")

        val profile = UserProfile(
            uid = uid,
            name = name.trim(),
            email = email.trim(),
            phone = phone.trim(),
            role = role.name,
            companyId = cleanCompanyId,
            isActive = true
        )
        db.collection("users").document(uid).set(profile).await()
        profile
    }

    suspend fun createTeamOrDealerAccount(
        context: Context,
        companyId: String,
        name: String,
        phone: String,
        email: String,
        password: String,
        role: UserRole,
        territory: String
    ): Result<UserProfile> = runCatching {
        val options = FirebaseApp.getInstance().options
        val secondaryApp = try {
            FirebaseApp.getInstance("SecondaryCreatorApp")
        } catch (e: IllegalStateException) {
            FirebaseApp.initializeApp(context, options, "SecondaryCreatorApp")
        }
        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        val created = secondaryAuth.createUserWithEmailAndPassword(email.trim(), password).await()
        val newUid = created.user?.uid ?: throw Exception("Failed to create staff/dealer login.")
        secondaryAuth.signOut()

        val profile = UserProfile(
            uid = newUid,
            name = name.trim(),
            email = email.trim(),
            phone = phone.trim(),
            role = role.name,
            companyId = companyId,
            territoryId = territory.trim(),
            isActive = true
        )
        db.collection("users").document(newUid).set(profile).await()
        profile
    }

    suspend fun fetchCompanyMembers(companyId: String): Result<List<UserProfile>> = runCatching {
        val snap = db.collection("users")
            .whereEqualTo("companyId", companyId)
            .get()
            .await()
        snap.toObjects(UserProfile::class.java)
    }

    suspend fun updateCompanySubscription(
        companyId: String,
        planId: String,
        addedQuota: Int
    ) {
        val compRef = db.collection("companies").document(companyId)
        val snap = compRef.get().await()
        val currentQuota = snap.getLong("remainingQrQuota")?.toInt() ?: 0
        compRef.update(
            mapOf(
                "planId" to planId,
                "subscriptionStatus" to "ACTIVE",
                "remainingQrQuota" to (currentQuota + addedQuota)
            )
        ).await()
    }

    fun logout() {
        auth.signOut()
    }
}
