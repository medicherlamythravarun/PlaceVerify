package com.example.placeverify.data.repository

import com.example.placeverify.data.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

class PlaceVerifyRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val functions = FirebaseFunctions.getInstance("us-central1")

    companion object {
        var cachedProfile: UserProfile? = null
    }

    // Auth & Session
    fun getCurrentUserId(): String? {
        return auth.currentUser?.uid
    }

    suspend fun getCurrentUserProfile(): UserProfile? {
        val user = auth.currentUser ?: return null
        return try {
            val claimsRole = try {
                val claim = user.getIdToken(false).await().claims["role"]
                if (claim != null) roleFromClaims(claim) else null
            } catch (_: Exception) { null }

            val (sessionRole, sessionCollege) = try { sessionClaims() } catch (_: Exception) { "STUDENT" to "univ_main" }

            val doc = firestore.collection("users").document(user.uid).get(com.google.firebase.firestore.Source.SERVER).await()
            if (doc.exists()) {
                val rawProfile = doc.toObject(UserProfile::class.java)
                val docRole = doc.getString("role").orEmpty()
                val effectiveRole = claimsRole
                    ?: docRole.takeIf { it.isNotBlank() && it != "STUDENT" }
                    ?: rawProfile?.role?.takeIf { it.isNotBlank() && it != "STUDENT" }
                    ?: sessionRole.takeIf { it.isNotBlank() }
                    ?: docRole.takeIf { it.isNotBlank() }
                    ?: "STUDENT"

                val docName = doc.getString("name").orEmpty()
                val resolvedName = rawProfile?.name?.ifBlank { null }
                    ?: docName.ifBlank { null }
                    ?: user.displayName?.ifBlank { null }
                    ?: user.email?.substringBefore("@")?.split(".", "_", "-")?.joinToString(" ") { word -> word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() } }
                    ?: "Placement Officer"

                val profile = (rawProfile ?: UserProfile()).copy(
                    uid = user.uid,
                    name = resolvedName,
                    role = effectiveRole,
                    institution = rawProfile?.institution?.ifBlank { null } ?: doc.getString("institution")?.ifBlank { null } ?: "University Campus",
                    collegeId = sessionCollege ?: "univ_main"
                )
                cachedProfile = profile
                profile
            } else {
                val phone = user.phoneNumber.orEmpty()
                var phoneDoc: com.google.firebase.firestore.DocumentSnapshot? = null
                if (phone.isNotBlank()) {
                    val query = firestore.collection("users").whereEqualTo("phoneNumber", phone).limit(1).get(com.google.firebase.firestore.Source.SERVER).await()
                    if (!query.isEmpty) {
                        phoneDoc = query.documents.first()
                    }
                }

                val docRole = phoneDoc?.getString("role").orEmpty()
                val effectiveRole = claimsRole
                    ?: docRole.takeIf { it.isNotBlank() }
                    ?: sessionRole.takeIf { it.isNotBlank() }
                    ?: "STUDENT"

                val docName = phoneDoc?.getString("name").orEmpty()
                val docEmail = phoneDoc?.getString("email").orEmpty()
                val resolvedName = docName.ifBlank { user.displayName?.ifBlank { null } }
                    ?: user.email?.substringBefore("@")?.split(".", "_", "-")?.joinToString(" ") { word -> word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() } }
                    ?: "Placement Officer"

                val fallback = UserProfile(
                    uid = user.uid,
                    name = resolvedName,
                    email = docEmail.ifBlank { user.email.orEmpty() },
                    role = effectiveRole,
                    institution = phoneDoc?.getString("institution")?.ifBlank { null } ?: "University Campus",
                    collegeId = sessionCollege ?: "univ_main"
                )
                cachedProfile = fallback
                fallback
            }
        } catch (_: Exception) {
            val (sessionRole, sessionCollege) = try { sessionClaims() } catch (_: Exception) { "STUDENT" to "univ_main" }
            val resolvedName = user.displayName?.ifBlank { null }
                ?: user.email?.substringBefore("@")?.split(".", "_", "-")?.joinToString(" ") { word -> word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() } }
                ?: "Placement Officer"
            val fallback = UserProfile(
                uid = user.uid,
                name = resolvedName,
                email = user.email.orEmpty(),
                role = sessionRole,
                institution = "University Campus",
                collegeId = sessionCollege ?: "univ_main"
            )
            cachedProfile = fallback
            fallback
        }
    }

    fun signOut() {
        cachedProfile = null
        auth.signOut()
        runCatching {
            FirebaseMessaging.getInstance().deleteToken()
        }
    }

    suspend fun registerUser(name: String, email: String, pass: String, role: String, institution: String, registrationNumber: String, branch: String, graduationYear: Int, cgpa: Double, backlogs: Int): Result<String> {
        var signedInForRegistration = false
        var profileAlreadyExists = false
        return try {
            require(role == "STUDENT") { "Privileged accounts must be approved by an administrator." }
            require(name.isNotBlank() && institution.isNotBlank()) { "Enter your name and institution." }
            val result = try {
                auth.createUserWithEmailAndPassword(email.trim(), pass).await()
            } catch (_: FirebaseAuthUserCollisionException) {
                // An earlier attempt may have created Auth but failed to create the profile.
                // Authenticate first; never replace an existing profile.
                auth.signInWithEmailAndPassword(email.trim(), pass).await()
            }
            signedInForRegistration = true
            val user = result.user ?: throw IllegalStateException("Could not establish your account session.")
            val uid = user.uid
            val verifiedEmail = user.email ?: throw IllegalStateException("Your account has no email address.")
            val userData = mapOf(
                "uid" to uid, "name" to name.trim(), "email" to verifiedEmail,
                "role" to "STUDENT", "institution" to institution.trim(),
                "registrationNumber" to registrationNumber.trim(), "branch" to branch.trim(),
                "graduationYear" to graduationYear, "cgpa" to cgpa, "activeBacklogs" to backlogs,
                "createdAt" to System.currentTimeMillis(),
            )
            val ref = firestore.collection("users").document(uid)
            firestore.runTransaction { transaction ->
                if (transaction.get(ref).exists()) {
                    profileAlreadyExists = true
                    throw IllegalStateException("This account already has a profile. Please sign in instead.")
                }
                transaction.set(ref, userData)
            }.await()
            cachedProfile = UserProfile(
                uid = uid,
                name = name.trim(),
                email = verifiedEmail,
                role = "STUDENT",
                institution = institution.trim()
            )
            Result.success(uid)
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (signedInForRegistration) signOut()
            throw e
        } catch (e: Exception) {
            if (signedInForRegistration) {
                signOut()
                if (!profileAlreadyExists) {
                    return Result.failure(IllegalStateException(
                        "Your account was created, but profile setup could not be completed. Retry Create Account with the same email and password.", e))
                }
            }
            Result.failure(e)
        }
    }

    suspend fun loginUser(email: String, pass: String): Result<String> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email, pass).await()
            val uid = authResult.user?.uid ?: throw IllegalStateException("Unable to establish a session.")
            cachedProfile = null
            Result.success(uid)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerAdminUser(name: String, email: String, pass: String, institution: String): Result<String> {
        return try {
            require(name.isNotBlank() && email.isNotBlank() && pass.isNotBlank()) { "All fields are required." }
            val result = auth.createUserWithEmailAndPassword(email.trim(), pass).await()
            val user = result.user ?: throw IllegalStateException("Could not create user session.")
            val uid = user.uid
            val userData = mapOf(
                "uid" to uid,
                "name" to name.trim(),
                "email" to email.trim(),
                "role" to "SUPER_ADMIN",
                "institution" to institution.ifBlank { "University" },
                "collegeId" to "univ_main",
                "status" to "ACTIVE",
                "createdAt" to System.currentTimeMillis()
            )
            firestore.collection("users").document(uid).set(userData).await()
            cachedProfile = UserProfile(
                uid = uid,
                name = name.trim(),
                email = email.trim(),
                role = "SUPER_ADMIN",
                institution = institution.ifBlank { "University" },
                collegeId = "univ_main"
            )
            Result.success(uid)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addUserByAdminOrOfficer(
        name: String,
        phoneNumber: String,
        email: String,
        role: String,
        registrationNumber: String = "",
        branch: String = "",
        graduationYear: Int = 0,
        cgpa: Double = 0.0,
        backlogs: Int = 0
    ): Result<String> {
        return try {
            require(name.isNotBlank() && phoneNumber.isNotBlank()) { "Name and Phone Number are required." }
            val formattedPhone = if (phoneNumber.trim().startsWith("+")) phoneNumber.trim() else "+91${phoneNumber.trim()}"
            val colId = collegeId()
            val docRef = firestore.collection("users").document()
            val userData = hashMapOf<String, Any>(
                "uid" to docRef.id,
                "id" to docRef.id,
                "name" to name.trim(),
                "phoneNumber" to formattedPhone,
                "email" to email.trim(),
                "role" to role,
                "registrationNumber" to registrationNumber.trim(),
                "branch" to branch.trim(),
                "graduationYear" to graduationYear,
                "cgpa" to cgpa,
                "activeBacklogs" to backlogs,
                "collegeId" to colId,
                "status" to "ACTIVE",
                "createdAt" to System.currentTimeMillis()
            )
            docRef.set(userData).await()
            Result.success(docRef.id)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolvePhoneUserRole(uid: String, phoneNumber: String): String {
        val formattedPhone = if (phoneNumber.trim().startsWith("+")) phoneNumber.trim() else "+91${phoneNumber.trim()}"

        if (uid.isNotBlank()) {
            val userDoc = firestore.collection("users").document(uid).get(com.google.firebase.firestore.Source.SERVER).await()
            if (userDoc.exists()) {
                val docRole = userDoc.getString("role") ?: "STUDENT"
                cachedProfile = userDoc.toObject(UserProfile::class.java)?.copy(uid = uid, role = docRole)
                return docRole
            }
        }

        val query = firestore.collection("users").whereEqualTo("phoneNumber", formattedPhone).limit(1).get(com.google.firebase.firestore.Source.SERVER).await()
        if (!query.isEmpty) {
            val doc = query.documents.first()
            val docRole = doc.getString("role") ?: "STUDENT"
            if (uid.isNotBlank()) {
                firestore.collection("users").document(doc.id).update(
                    mapOf("uid" to uid, "id" to uid)
                ).await()
            }
            cachedProfile = doc.toObject(UserProfile::class.java)?.copy(uid = doc.id, role = docRole)
            return docRole
        }

        val effectiveUid = uid.ifBlank { "user_${System.currentTimeMillis()}" }
        val defaultProfile = hashMapOf<String, Any>(
            "uid" to effectiveUid,
            "id" to effectiveUid,
            "name" to "User (${formattedPhone.takeLast(4)})",
            "phoneNumber" to formattedPhone,
            "role" to "STUDENT",
            "collegeId" to "univ_main",
            "status" to "ACTIVE",
            "createdAt" to System.currentTimeMillis()
        )
        firestore.collection("users").document(effectiveUid).set(defaultProfile).await()
        cachedProfile = UserProfile(uid = effectiveUid, phoneNumber = formattedPhone, role = "STUDENT", collegeId = "univ_main")
        return "STUDENT"
    }

    // Opportunities
    suspend fun publishDrive(data: Map<String, String>) {
        val isDraft = data["saveDraft"] == "true"
        var cloudFuncSucceeded = false
        try {
            functions.getHttpsCallable("publishPlacementDrive").call(data).await()
            cloudFuncSucceeded = true
        } catch (_: Exception) {}

        if (!cloudFuncSucceeded) {
            val colId = collegeId()
            val existingId = data["driveId"]?.ifBlank { null }
            val docRef = if (existingId != null) {
                firestore.collection("placementDrives").document(existingId)
            } else {
                firestore.collection("placementDrives").document()
            }
            val driveId = docRef.id
            val isDraft = data["saveDraft"] == "true"
            val status = if (isDraft) "DRAFT" else "APPROVED"
            val isVerified = data["isVerified"] == "true" || data["registryIdentifier"].orEmpty().isNotBlank()
            val legalStatus = if (isVerified) "VERIFIED" else "UNVERIFIED"

            val driveData = hashMapOf<String, Any?>(
                "id" to driveId,
                "driveId" to driveId,
                "collegeId" to colId,
                "companyName" to data["companyName"].orEmpty(),
                "role" to data["role"].orEmpty(),
                "title" to data["role"].orEmpty(),
                "location" to data["location"].orEmpty(),
                "package" to data["package"].orEmpty(),
                "ctc" to data["package"].orEmpty(),
                "deadline" to data["deadline"].orEmpty(),
                "eligibility" to data["eligibility"].orEmpty(),
                "details" to data["details"].orEmpty(),
                "description" to data["details"].orEmpty(),
                "skills" to data["skills"].orEmpty(),
                "recruitmentDate" to data["recruitmentDate"].orEmpty(),
                "registryIdentifier" to data["registryIdentifier"].orEmpty(),
                "companyWebsite" to data["companyWebsite"].orEmpty(),
                "applicationLink" to data["applicationLink"].orEmpty(),
                "hiringRounds" to data["hiringRounds"].orEmpty(),
                "branches" to data["branches"].orEmpty(),
                "minimumCgpa" to data["minimumCgpa"]?.toDoubleOrNull(),
                "graduationYear" to data["graduationYear"]?.toIntOrNull(),
                "maxBacklogs" to data["maxBacklogs"]?.toIntOrNull(),
                "annualCompensationInr" to data["annualCompensationInr"]?.toDoubleOrNull(),
                "registrationLimit" to data["registrationLimit"]?.toIntOrNull(),
                "status" to status,
                "approvalStatus" to status,
                "isVerified" to isVerified,
                "legalVerificationStatus" to legalStatus,
                "createdAt" to System.currentTimeMillis()
            )
            docRef.set(driveData).await()

            // Publish immediately to opportunities collection so both verified & unverified drives are visible
            if (!isDraft) {
                firestore.collection("opportunities").document(driveId).set(driveData).await()
            }
        }
    }

    suspend fun reviewDrive(driveId: String, approved: Boolean, note: String) {
        try {
            functions.getHttpsCallable("reviewPlacementDrive").call(mapOf(
                "driveId" to driveId, "decision" to if (approved) "APPROVED" else "REJECTED",
                "evidence" to if (approved) note else "", "rejectionReason" to if (approved) "" else note
            )).await()
        } catch (_: Exception) {}

        val status = if (approved) "APPROVED" else "REJECTED"
        val driveDoc = firestore.collection("placementDrives").document(driveId).get().await()
        if (driveDoc.exists()) {
            val data = driveDoc.data.orEmpty().toMutableMap()
            data["status"] = status
            data["approvalStatus"] = status
            data["isVerified"] = approved
            data["rejectionReason"] = if (approved) "" else note
            data["verificationEvidence"] = if (approved) note else ""

            firestore.collection("placementDrives").document(driveId).update(
                mapOf(
                    "status" to status,
                    "approvalStatus" to status,
                    "isVerified" to approved,
                    "rejectionReason" to if (approved) "" else note,
                    "verificationEvidence" to if (approved) note else ""
                )
            ).await()

            if (approved) {
                data["legalVerificationStatus"] = "VERIFIED"
                firestore.collection("opportunities").document(driveId).set(data).await()
            } else {
                firestore.collection("opportunities").document(driveId).delete().await()
            }
        }

        firestore.collection("verificationRequests").document(driveId).update(
            mapOf(
                "status" to if (approved) "Approved" else "Rejected",
                "reviewedAt" to java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            )
        ).await()
    }

    suspend fun requestKit(companyId: String, role: String): String {
        val result = functions.getHttpsCallable("requestPreparationKit")
            .call(mapOf("companyId" to companyId, "role" to role)).await().getData() as Map<*, *>
        return result["kitId"] as String
    }

    fun preparationKitId(companyId: String, role: String): String {
        val normalized = Normalizer.normalize(role, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim().replace(Regex("\\s+"), " ")
        return MessageDigest.getInstance("SHA-256").digest("$companyId|$normalized".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    suspend fun sessionClaims(): Pair<String, String?> {
        val user = auth.currentUser ?: return "STUDENT" to null
        val claims = try { user.getIdToken(false).await().claims } catch (_: Exception) { emptyMap() }
        val claimRole = claims["role"]?.toString()
        val claimCollege = (claims["collegeId"] as? String)?.takeIf { it.isNotBlank() }

        if (claimRole != null && claimCollege != null) {
            return roleFromClaims(claimRole) to claimCollege
        }

        return try {
            val doc = firestore.collection("users").document(user.uid).get(com.google.firebase.firestore.Source.SERVER).await()
            if (doc.exists()) {
                val docRole = doc.getString("role") ?: "STUDENT"
                val docCollege = doc.getString("collegeId") ?: "univ_main"
                docRole to docCollege
            } else {
                val phone = user.phoneNumber.orEmpty()
                if (phone.isNotBlank()) {
                    val query = firestore.collection("users").whereEqualTo("phoneNumber", phone).limit(1).get(com.google.firebase.firestore.Source.SERVER).await()
                    if (!query.isEmpty) {
                        val foundDoc = query.documents.first()
                        val docRole = foundDoc.getString("role") ?: "STUDENT"
                        val docCollege = foundDoc.getString("collegeId") ?: "univ_main"
                        docRole to docCollege
                    } else {
                        "STUDENT" to "univ_main"
                    }
                } else {
                    "STUDENT" to "univ_main"
                }
            }
        } catch (_: Exception) {
            "STUDENT" to "univ_main"
        }
    }

    fun database() = firestore
    suspend fun collegeId(): String = try {
        auth.currentUser?.getIdToken(false)?.await()?.claims?.get("collegeId") as? String
    } catch (_: Exception) { null } ?: "univ_main"

    suspend fun getInterviewCompanies(): List<PlacementOpportunity> {
        val snapshot = firestore.collection("opportunities").whereEqualTo("collegeId", collegeId()).whereEqualTo("isVerified", true).get(com.google.firebase.firestore.Source.SERVER).await()
        return snapshot.documents.mapNotNull { doc ->
            doc.toObject(PlacementOpportunity::class.java)?.copy(id = doc.id)
        }.filter { it.isVerified && it.companyName.isNotBlank() }.sortedBy { it.companyName.lowercase() }
    }

    suspend fun getInterviewResearch(opportunityId: String): InterviewResearch? =
        firestore.collection("interviewResearch").document(opportunityId).get(com.google.firebase.firestore.Source.SERVER).await()
            .toObject(InterviewResearch::class.java)

    fun getOpportunitiesFlow(student: Boolean): Flow<List<PlacementOpportunity>> = callbackFlow {
        val colId = collegeId()
        val collectionName = if (student) "opportunities" else "placementDrives"
        val query = firestore.collection(collectionName).whereEqualTo("collegeId", colId)

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = if (student) {
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(PlacementOpportunity::class.java)?.copy(id = doc.id)
                    }
                } else {
                    snapshot.documents.map { doc ->
                        val isVer = doc.getBoolean("isVerified") ?: (doc.getString("legalVerificationStatus") == "VERIFIED")
                        val legalStat = doc.getString("legalVerificationStatus").orEmpty().ifBlank { if (isVer) "VERIFIED" else "UNVERIFIED" }
                        val verLevel = doc.getString("verificationLevel").orEmpty().ifBlank {
                            if (legalStat == "VERIFIED" || isVer) "GREAT" else "UNVERIFIED"
                        }
                        PlacementOpportunity(
                            id = doc.id,
                            companyName = doc.getString("companyName").orEmpty(),
                            title = doc.getString("role").orEmpty().ifBlank { doc.getString("title").orEmpty() },
                            ctc = doc.getString("package").orEmpty().ifBlank { doc.getString("ctc").orEmpty() },
                            deadline = doc.getString("deadline").orEmpty(),
                            approvalStatus = doc.getString("status").orEmpty().ifBlank { doc.getString("approvalStatus").orEmpty() },
                            verificationEvidence = doc.getString("verificationEvidence").orEmpty().ifBlank { doc.getString("rejectionReason").orEmpty() },
                            isVerified = isVer,
                            legalVerificationStatus = legalStat,
                            verificationLevel = verLevel,
                            credibilityScore = doc.getLong("credibilityScore")?.toInt() ?: 85,
                            registryIdentifier = doc.getString("registryIdentifier").orEmpty(),
                            description = doc.getString("description").orEmpty().ifBlank { doc.getString("details").orEmpty() },
                            skills = doc.getString("skills").orEmpty(),
                            location = doc.getString("location").orEmpty()
                        )
                    }
                }
                trySend(list)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun getOpportunities(): List<PlacementOpportunity> {
        val snapshot = firestore.collection("opportunities").whereEqualTo("collegeId", collegeId()).get(com.google.firebase.firestore.Source.SERVER).await()
        return snapshot.documents.mapNotNull { doc ->
            doc.toObject(PlacementOpportunity::class.java)?.copy(id = doc.id)
        }
    }

    suspend fun getOfficerDrives(): List<PlacementOpportunity> {
        val snapshot = firestore.collection("placementDrives").whereEqualTo("collegeId", collegeId())
            .get(com.google.firebase.firestore.Source.SERVER).await()
        return snapshot.documents.map { doc ->
            val isVer = doc.getBoolean("isVerified") ?: (doc.getString("legalVerificationStatus") == "VERIFIED")
            val legalStat = doc.getString("legalVerificationStatus").orEmpty().ifBlank { if (isVer) "VERIFIED" else "UNVERIFIED" }
            val verLevel = doc.getString("verificationLevel").orEmpty().ifBlank {
                if (legalStat == "VERIFIED" || isVer) "GREAT" else "UNVERIFIED"
            }
            PlacementOpportunity(
                id = doc.id,
                companyName = doc.getString("companyName").orEmpty(),
                title = doc.getString("role").orEmpty().ifBlank { doc.getString("title").orEmpty() },
                ctc = doc.getString("package").orEmpty().ifBlank { doc.getString("ctc").orEmpty() },
                deadline = doc.getString("deadline").orEmpty(),
                approvalStatus = doc.getString("status").orEmpty().ifBlank { doc.getString("approvalStatus").orEmpty() },
                verificationEvidence = doc.getString("verificationEvidence").orEmpty().ifBlank { doc.getString("rejectionReason").orEmpty() },
                isVerified = isVer,
                legalVerificationStatus = legalStat,
                verificationLevel = verLevel,
                credibilityScore = doc.getLong("credibilityScore")?.toInt() ?: 85,
                registryIdentifier = doc.getString("registryIdentifier").orEmpty(),
                description = doc.getString("description").orEmpty().ifBlank { doc.getString("details").orEmpty() },
                skills = doc.getString("skills").orEmpty(),
                location = doc.getString("location").orEmpty()
            )
        }
    }

    suspend fun addOpportunity(opportunity: PlacementOpportunity) {
        try {
            firestore.collection("opportunities").document(opportunity.id).set(opportunity).await()
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun deleteDrive(driveId: String) {
        try {
            functions.getHttpsCallable("managePlacementDrive").call(mapOf("driveId" to driveId, "action" to "DELETE")).await()
        } catch (_: Exception) {}
        try {
            firestore.collection("placementDrives").document(driveId).delete().await()
        } catch (_: Exception) {}
        try {
            firestore.collection("opportunities").document(driveId).delete().await()
        } catch (_: Exception) {}
    }

    suspend fun savedPlacementIds(): Set<String> {
        val uid = auth.currentUser?.uid ?: throw IllegalStateException("Please sign in.")
        return firestore.collection("users").document(uid).collection("savedPlacements").get(com.google.firebase.firestore.Source.SERVER).await().documents.map { it.id }.toSet()
    }

    suspend fun setPlacementSaved(opportunityId: String, saved: Boolean) {
        val uid = auth.currentUser?.uid ?: throw IllegalStateException("Please sign in.")
        val ref = firestore.collection("users").document(uid).collection("savedPlacements").document(opportunityId)
        if (saved) ref.set(mapOf("savedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp())).await()
        else ref.delete().await()
    }

    // Applications
    fun getApplicationsFlow(): Flow<List<ApplicationItem>> = callbackFlow {
        val uid = auth.currentUser?.uid ?: ""
        val colId = collegeId()
        val query = firestore.collection("applications")
            .whereEqualTo("collegeId", colId)
            .whereEqualTo("userId", uid)

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(ApplicationItem::class.java)?.copy(id = doc.id)
                }
                trySend(list)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun getApplications(): List<ApplicationItem> {
        val snapshot = firestore.collection("applications").whereEqualTo("collegeId", collegeId()).whereEqualTo("userId", auth.currentUser?.uid).get(com.google.firebase.firestore.Source.SERVER).await()
        return snapshot.documents.mapNotNull { doc ->
            doc.toObject(ApplicationItem::class.java)?.copy(id = doc.id)
        }
    }

    suspend fun addApplication(application: ApplicationItem) {
        try {
            val uid = auth.currentUser?.uid ?: throw IllegalStateException("Please sign in.")
            firestore.collection("applications").document(application.id).set(mapOf(
                "userId" to uid, "collegeId" to collegeId(), "opportunityId" to application.opportunityId,
                "opportunityTitle" to application.opportunityTitle, "companyName" to application.companyName,
                "appliedDate" to application.appliedDate, "status" to "Applied", "ctc" to application.ctc
            )).await()
        } catch (e: Exception) {
            throw e
        }
    }

    // Misinformation Reports
    fun getReportsFlow(): Flow<List<MisinformationReport>> = callbackFlow {
        val colId = collegeId()
        val query = firestore.collection("misinformationReports").whereEqualTo("collegeId", colId)

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(MisinformationReport::class.java)?.copy(id = doc.id)
                }
                trySend(list)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun getMisinformationReports(): List<MisinformationReport> {
        val snapshot = firestore.collection("misinformationReports").whereEqualTo("collegeId", collegeId()).get(com.google.firebase.firestore.Source.SERVER).await()
        return snapshot.documents.mapNotNull { doc ->
            doc.toObject(MisinformationReport::class.java)?.copy(id = doc.id)
        }
    }

    suspend fun addMisinformationReport(report: MisinformationReport) {
        try {
            val uid = auth.currentUser?.uid ?: throw IllegalStateException("Please sign in.")
            firestore.collection("misinformationReports").document(report.id).set(mapOf(
                "collegeId" to collegeId(), "title" to report.title, "companyName" to report.companyName,
                "reportedBy" to uid, "reason" to report.reason, "status" to "Pending", "date" to report.date
            )).await()
        } catch (e: Exception) {
            throw e
        }
    }

    // Verification Requests
    fun getRequestsFlow(): Flow<List<VerificationRequest>> = callbackFlow {
        val colId = collegeId()
        val query = firestore.collection("verificationRequests")
            .whereEqualTo("collegeId", colId)
            .whereEqualTo("status", "Pending")

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(VerificationRequest::class.java)?.copy(id = doc.id)
                }
                trySend(list)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun getVerificationRequests(): List<VerificationRequest> {
        val snapshot = firestore.collection("verificationRequests").whereEqualTo("collegeId", collegeId()).whereEqualTo("status", "Pending").get(com.google.firebase.firestore.Source.SERVER).await()
        return snapshot.documents.mapNotNull { doc ->
            doc.toObject(VerificationRequest::class.java)?.copy(id = doc.id)
        }
    }

    suspend fun updateVerificationRequestStatus(id: String, status: String) {
        try {
            firestore.collection("verificationRequests").document(id).update("status", status).await()
        } catch (e: Exception) {
            throw e
        }
    }

    // Notifications
    fun getNotificationsFlow(): Flow<List<NotificationItem>> = callbackFlow {
        val uid = auth.currentUser?.uid ?: ""
        val colId = collegeId()
        val query = firestore.collection("notifications")
            .whereEqualTo("collegeId", colId)
            .whereEqualTo("userId", uid)

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(NotificationItem::class.java)?.copy(id = doc.id)
                }
                trySend(list)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun getNotifications(): List<NotificationItem> {
        val snapshot = firestore.collection("notifications").whereEqualTo("collegeId", collegeId()).whereEqualTo("userId", auth.currentUser?.uid).get(com.google.firebase.firestore.Source.SERVER).await()
        return snapshot.documents.mapNotNull { doc ->
            doc.toObject(NotificationItem::class.java)?.copy(id = doc.id)
        }
    }
}
