package com.example.placeverify.data.repository

import com.example.placeverify.data.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

fun sortByDeadlineDescending(list: List<PlacementOpportunity>): List<PlacementOpportunity> {
    val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    return list.sortedWith(Comparator { o1, o2 ->
        val t1 = try {
            if (o1.deadline.isNotBlank()) sdf.parse(o1.deadline.trim())?.time ?: Long.MIN_VALUE else Long.MIN_VALUE
        } catch (_: Exception) {
            Long.MIN_VALUE
        }
        val t2 = try {
            if (o2.deadline.isNotBlank()) sdf.parse(o2.deadline.trim())?.time ?: Long.MIN_VALUE else Long.MIN_VALUE
        } catch (_: Exception) {
            Long.MIN_VALUE
        }
        val comp = t2.compareTo(t1)
        if (comp != 0) comp else o1.companyName.compareTo(o2.companyName, ignoreCase = true)
    })
}

class PlaceVerifyRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val functions = FirebaseFunctions.getInstance("us-central1")

    companion object {
        @Volatile
        var cachedProfile: UserProfile? = null

        @Volatile
        var cachedCollegeId: String? = null

        fun normalizePhoneNumber(phone: String): String {
            val clean = phone.trim()
            if (clean.isBlank()) return ""
            val hasPlus = clean.startsWith("+")
            val digitsOnly = clean.filter { it.isDigit() }
            return when {
                hasPlus -> "+$digitsOnly"
                digitsOnly.length == 10 -> "+91$digitsOnly"
                digitsOnly.length == 12 && digitsOnly.startsWith("91") -> "+$digitsOnly"
                digitsOnly.length == 11 && digitsOnly.startsWith("0") -> "+91${digitsOnly.substring(1)}"
                else -> "+91$digitsOnly"
            }
        }
    }

    private fun isDocPlacementRegistered(doc: com.google.firebase.firestore.DocumentSnapshot): Boolean {
        val val1 = doc.get("isPlacementRegistered")
        if (val1 != null) {
            when (val1) {
                is Boolean -> return val1
                is String -> return val1.equals("true", ignoreCase = true) || val1 == "1" || val1.equals("ACTIVE", ignoreCase = true) || val1.equals("REGISTERED", ignoreCase = true)
                is Number -> return val1.toInt() == 1
            }
        }
        val status = doc.getString("status").orEmpty()
        if (status.equals("ACTIVE", ignoreCase = true) || status.equals("REGISTERED", ignoreCase = true) || status.equals("PLACEMENT_ACTIVE", ignoreCase = true)) {
            return true
        }
        return false
    }

    private suspend fun findUserByPhone(collectionName: String, rawPhone: String): com.google.firebase.firestore.DocumentSnapshot? {
        val clean = rawPhone.trim()
        if (clean.isBlank()) return null
        val normalized = normalizePhoneNumber(clean)
        val digitsOnly = clean.filter { it.isDigit() }
        val last10 = digitsOnly.takeLast(10)

        // 1. Exact match on normalized phone (+91XXXXXXXXXX)
        try {
            val q1 = firestore.collection(collectionName).whereEqualTo("phoneNumber", normalized).limit(1).get(Source.DEFAULT).await()
            if (!q1.isEmpty) return q1.documents.first()
        } catch (_: Exception) {}

        // 2. Exact match on raw user input string
        try {
            val q2 = firestore.collection(collectionName).whereEqualTo("phoneNumber", clean).limit(1).get(Source.DEFAULT).await()
            if (!q2.isEmpty) return q2.documents.first()
        } catch (_: Exception) {}

        // 3. Match variations of 10-digit phone number
        if (last10.length == 10) {
            try {
                val q3 = firestore.collection(collectionName).whereEqualTo("phoneNumber", last10).limit(1).get(Source.DEFAULT).await()
                if (!q3.isEmpty) return q3.documents.first()
            } catch (_: Exception) {}

            try {
                val q4 = firestore.collection(collectionName).whereEqualTo("phoneNumber", "+91$last10").limit(1).get(Source.DEFAULT).await()
                if (!q4.isEmpty) return q4.documents.first()
            } catch (_: Exception) {}

            try {
                val q5 = firestore.collection(collectionName).whereEqualTo("phoneNumber", "0$last10").limit(1).get(Source.DEFAULT).await()
                if (!q5.isEmpty) return q5.documents.first()
            } catch (_: Exception) {}
        }

        // 4. Fallback scan all documents in collection and match clean digit sequence
        try {
            val allDocs = firestore.collection(collectionName).get(Source.DEFAULT).await()
            for (doc in allDocs.documents) {
                val docPhone = doc.getString("phoneNumber").orEmpty()
                if (docPhone.isBlank()) continue
                val docDigits = docPhone.filter { it.isDigit() }
                if (docPhone == clean || docPhone == normalized || docDigits == digitsOnly || (last10.isNotBlank() && docDigits.endsWith(last10))) {
                    return doc
                }
            }
        } catch (_: Exception) {}

        return null
    }

    // Auth & Session
    fun getCurrentUserId(): String? {
        return auth.currentUser?.uid
    }

    suspend fun collegeId(): String = withContext(Dispatchers.IO) {
        cachedCollegeId?.takeIf { it.isNotBlank() }
            ?: cachedProfile?.collegeId?.takeIf { it.isNotBlank() }
            ?: try {
                (auth.currentUser?.getIdToken(false)?.await()?.claims?.get("collegeId") as? String)
                    ?.also { cachedCollegeId = it }
            } catch (_: Exception) { null }
            ?: "univ_main"
    }

    suspend fun sessionClaims(): Pair<String, String?> = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext "STUDENT" to null

        // 1. Check 'admins' collection for Email users
        if (!user.email.isNullOrBlank()) {
            val adminDoc = try {
                firestore.collection("admins").document(user.uid).get(Source.DEFAULT).await()
            } catch (_: Exception) { null }
            val college = adminDoc?.getString("collegeId") ?: "univ_main"
            return@withContext "SUPER_ADMIN" to college
        }

        // 2. Check 'PlacementOfficers' collection
        val phone = user.phoneNumber.orEmpty()
        val officerDoc = try {
            val byUid = firestore.collection("PlacementOfficers").document(user.uid).get(Source.DEFAULT).await()
            if (byUid.exists()) byUid else {
                val byUidQuery = firestore.collection("PlacementOfficers").whereEqualTo("uid", user.uid).limit(1).get(Source.DEFAULT).await()
                if (!byUidQuery.isEmpty) byUidQuery.documents.first() else {
                    findUserByPhone("PlacementOfficers", phone)
                }
            }
        } catch (_: Exception) { null }

        if (officerDoc != null && officerDoc.exists()) {
            return@withContext "PLACEMENT_OFFICER" to (officerDoc.getString("collegeId") ?: "univ_main")
        }

        // 3. Check 'students' collection
        val studentDoc = try {
            val byUid = firestore.collection("students").document(user.uid).get(Source.DEFAULT).await()
            if (byUid.exists()) byUid else {
                val byUidQuery = firestore.collection("students").whereEqualTo("uid", user.uid).limit(1).get(Source.DEFAULT).await()
                if (!byUidQuery.isEmpty) byUidQuery.documents.first() else {
                    findUserByPhone("students", phone)
                }
            }
        } catch (_: Exception) { null }

        val studentCollege = studentDoc?.getString("collegeId") ?: "univ_main"
        return@withContext "STUDENT" to studentCollege
    }

    suspend fun getCurrentUserProfile(): UserProfile? = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext null
        cachedProfile?.takeIf { it.uid == user.uid }?.let { return@withContext it }

        try {
            // Check 'admins' collection
            val adminDoc = try { firestore.collection("admins").document(user.uid).get(Source.DEFAULT).await() } catch (_: Exception) { null }
            if (adminDoc != null && adminDoc.exists()) {
                val profile = UserProfile(
                    uid = user.uid,
                    name = adminDoc.getString("name") ?: user.displayName ?: user.email?.substringBefore("@") ?: "Administrator",
                    email = user.email.orEmpty(),
                    role = "SUPER_ADMIN",
                    collegeId = adminDoc.getString("collegeId") ?: "univ_main"
                )
                cachedProfile = profile
                cachedCollegeId = profile.collegeId
                return@withContext profile
            }

            // Check 'PlacementOfficers' collection
            val phone = user.phoneNumber.orEmpty()
            val officerDoc = try {
                val byUid = firestore.collection("PlacementOfficers").document(user.uid).get(Source.DEFAULT).await()
                if (byUid.exists()) byUid else {
                    val byUidQuery = firestore.collection("PlacementOfficers").whereEqualTo("uid", user.uid).limit(1).get(Source.DEFAULT).await()
                    if (!byUidQuery.isEmpty) byUidQuery.documents.first() else {
                        findUserByPhone("PlacementOfficers", phone)
                    }
                }
            } catch (_: Exception) { null }

            if (officerDoc != null && officerDoc.exists()) {
                val profile = UserProfile(
                    uid = user.uid,
                    name = officerDoc.getString("name") ?: "Placement Officer",
                    email = officerDoc.getString("email") ?: user.email.orEmpty(),
                    phoneNumber = officerDoc.getString("phoneNumber") ?: phone,
                    role = "PLACEMENT_OFFICER",
                    collegeId = officerDoc.getString("collegeId") ?: "univ_main"
                )
                cachedProfile = profile
                cachedCollegeId = profile.collegeId
                return@withContext profile
            }

            // Check 'students' collection
            val studentDoc = try {
                val byUid = firestore.collection("students").document(user.uid).get(Source.DEFAULT).await()
                if (byUid.exists()) byUid else {
                    val byUidQuery = firestore.collection("students").whereEqualTo("uid", user.uid).limit(1).get(Source.DEFAULT).await()
                    if (!byUidQuery.isEmpty) byUidQuery.documents.first() else {
                        findUserByPhone("students", phone)
                    }
                }
            } catch (_: Exception) { null }

            val resolvedName = studentDoc?.getString("name") ?: user.displayName ?: "Student"
            val profile = UserProfile(
                uid = user.uid,
                name = resolvedName,
                email = studentDoc?.getString("email") ?: user.email.orEmpty(),
                phoneNumber = studentDoc?.getString("phoneNumber") ?: phone,
                registrationNumber = studentDoc?.getString("registrationNumber").orEmpty(),
                branch = studentDoc?.getString("branch").orEmpty(),
                cgpa = studentDoc?.getDouble("cgpa") ?: 0.0,
                activeBacklogs = studentDoc?.getLong("activeBacklogs")?.toInt() ?: 0,
                graduationYear = studentDoc?.getLong("graduationYear")?.toInt() ?: 2025,
                role = "STUDENT",
                collegeId = studentDoc?.getString("collegeId") ?: "univ_main"
            )
            cachedProfile = profile
            cachedCollegeId = profile.collegeId
            return@withContext profile
        } catch (_: Exception) {
            val fallback = UserProfile(
                uid = user.uid,
                name = user.displayName ?: "User",
                email = user.email.orEmpty(),
                role = "STUDENT",
                collegeId = "univ_main"
            )
            cachedProfile = fallback
            cachedCollegeId = "univ_main"
            fallback
        }
    }

    fun signOut() {
        cachedProfile = null
        cachedCollegeId = null
        auth.signOut()
        runCatching {
            FirebaseMessaging.getInstance().deleteToken()
        }
    }

    suspend fun registerUser(name: String, email: String, pass: String, role: String = "STUDENT", institution: String, registrationNumber: String = "", branch: String = "", graduationYear: Int = 2025, cgpa: Double = 0.0, backlogs: Int = 0): Result<String> = withContext(Dispatchers.IO) {
        var signedInForRegistration = false
        var profileAlreadyExists = false
        return@withContext try {
            require(name.isNotBlank() && email.isNotBlank() && pass.isNotBlank()) { "Name, email, and password are required." }
            val result = try {
                auth.createUserWithEmailAndPassword(email.trim(), pass).await()
            } catch (_: FirebaseAuthUserCollisionException) {
                auth.signInWithEmailAndPassword(email.trim(), pass).await()
            }
            signedInForRegistration = true
            val user = result.user ?: throw IllegalStateException("Could not establish your account session.")
            val uid = user.uid
            val verifiedEmail = user.email ?: throw IllegalStateException("Your account has no email address.")
            val userData = mapOf(
                "uid" to uid, "name" to name.trim(), "email" to verifiedEmail,
                "role" to role, "institution" to institution.ifBlank { "University Campus" }.trim(),
                "registrationNumber" to registrationNumber.trim(), "branch" to branch.trim(),
                "graduationYear" to graduationYear, "cgpa" to cgpa, "activeBacklogs" to backlogs,
                "collegeId" to "univ_main",
                "createdAt" to System.currentTimeMillis()
            )
            val ref = firestore.collection("students").document(uid)
            firestore.runTransaction { transaction ->
                if (transaction.get(ref).exists()) {
                    profileAlreadyExists = true
                    throw IllegalStateException("This account already has a profile. Please sign in instead.")
                }
                transaction.set(ref, userData)
            }.await()
            val profile = UserProfile(
                uid = uid,
                name = name.trim(),
                email = verifiedEmail,
                role = role,
                institution = institution.ifBlank { "University Campus" }.trim(),
                collegeId = "univ_main"
            )
            cachedProfile = profile
            cachedCollegeId = "univ_main"
            Result.success(uid)
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (signedInForRegistration) signOut()
            throw e
        } catch (e: Exception) {
            if (signedInForRegistration) {
                signOut()
                if (!profileAlreadyExists) {
                    return@withContext Result.failure(IllegalStateException(
                        "Your account was created, but profile setup could not be completed. Retry Create Account with the same email and password.", e))
                }
            }
            Result.failure(e)
        }
    }

    suspend fun loginUser(email: String, pass: String): Result<String> = withContext(Dispatchers.IO) {
        return@withContext try {
            val authResult = auth.signInWithEmailAndPassword(email.trim(), pass).await()
            val user = authResult.user ?: throw IllegalStateException("Unable to establish an administrator session.")
            val uid = user.uid

            val resolvedName = user.displayName?.ifBlank { null }
                ?: user.email?.substringBefore("@")?.split(".", "_", "-")?.joinToString(" ") { word -> word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() } }
                ?: "Administrator"

            val adminProfile = hashMapOf<String, Any?>(
                "uid" to uid,
                "id" to uid,
                "email" to user.email.orEmpty(),
                "name" to resolvedName,
                "role" to "SUPER_ADMIN",
                "collegeId" to "univ_main",
                "status" to "ACTIVE"
            )
            // Store directly in 'admins' collection
            firestore.collection("admins").document(uid).set(adminProfile, com.google.firebase.firestore.SetOptions.merge()).await()

            cachedProfile = UserProfile(
                uid = uid,
                name = resolvedName,
                email = user.email.orEmpty(),
                role = "SUPER_ADMIN",
                collegeId = "univ_main"
            )
            cachedCollegeId = "univ_main"

            Result.success(uid)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerAdminUser(name: String, email: String, pass: String, institution: String): Result<String> = withContext(Dispatchers.IO) {
        return@withContext try {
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
            // Store directly in 'admins' collection
            firestore.collection("admins").document(uid).set(userData).await()
            cachedProfile = UserProfile(
                uid = uid,
                name = name.trim(),
                email = email.trim(),
                role = "SUPER_ADMIN",
                institution = institution.ifBlank { "University" },
                collegeId = "univ_main"
            )
            cachedCollegeId = "univ_main"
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
    ): Result<String> = withContext(Dispatchers.IO) {
        return@withContext try {
            require(name.isNotBlank() && phoneNumber.isNotBlank()) { "Name and Phone Number are required." }
            val formattedPhone = normalizePhoneNumber(phoneNumber)
            val colId = collegeId()

            // 1. Duplicate Mobile Phone Check across students & PlacementOfficers
            val existingStudent = findUserByPhone("students", formattedPhone)
            if (existingStudent != null) {
                val existingName = existingStudent.getString("name").orEmpty().ifBlank { "a student" }
                return@withContext Result.failure(IllegalStateException("Mobile number $formattedPhone is already registered to student '$existingName'."))
            }

            val existingOfficer = findUserByPhone("PlacementOfficers", formattedPhone)
            if (existingOfficer != null) {
                val existingName = existingOfficer.getString("name").orEmpty().ifBlank { "a placement officer" }
                return@withContext Result.failure(IllegalStateException("Mobile number $formattedPhone is already registered to placement officer '$existingName'."))
            }

            val isOfficer = role.uppercase() in listOf("PLACEMENT_OFFICER", "OFFICER")
            val collectionName = if (isOfficer) "PlacementOfficers" else if (role.uppercase() in listOf("SUPER_ADMIN", "ADMIN")) "admins" else "students"

            val docRef = firestore.collection(collectionName).document()
            val userData = if (isOfficer) {
                hashMapOf<String, Any?>(
                    "uid" to docRef.id,
                    "id" to docRef.id,
                    "name" to name.trim(),
                    "phoneNumber" to formattedPhone,
                    "email" to email.trim(),
                    "role" to "PLACEMENT_OFFICER",
                    "department" to branch.ifBlank { "Training & Placement Cell" }.trim(),
                    "collegeId" to colId,
                    "status" to "ACTIVE",
                    "createdAt" to System.currentTimeMillis()
                )
            } else {
                hashMapOf<String, Any?>(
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
                    "isPlacementRegistered" to (role != "STUDENT"),
                    "status" to "ACTIVE",
                    "createdAt" to System.currentTimeMillis()
                )
            }
            docRef.set(userData).await()
            Result.success(docRef.id)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolvePhoneUserRole(uid: String, phoneNumber: String): String = withContext(Dispatchers.IO) {
        val formattedPhone = normalizePhoneNumber(phoneNumber)

        // 1. Check 'PlacementOfficers' collection
        val officerDoc = findUserByPhone("PlacementOfficers", phoneNumber)
        if (officerDoc != null) {
            val effectiveUid = uid.ifBlank { officerDoc.id }
            firestore.collection("PlacementOfficers").document(officerDoc.id).update("uid", effectiveUid).await()
            val profile = UserProfile(
                uid = effectiveUid,
                name = officerDoc.getString("name") ?: "Placement Officer",
                email = officerDoc.getString("email").orEmpty(),
                phoneNumber = formattedPhone,
                role = "PLACEMENT_OFFICER",
                collegeId = officerDoc.getString("collegeId") ?: "univ_main"
            )
            cachedProfile = profile
            cachedCollegeId = profile.collegeId
            return@withContext "PLACEMENT_OFFICER"
        }

        // 2. Check strict University Student Database ('students' collection)
        val studentDoc = findUserByPhone("students", phoneNumber)
        if (studentDoc == null) {
            throw IllegalStateException("Your mobile number ($phoneNumber) is not registered in the University Student Database. Please contact your Placement Officer or Administrator.")
        }

        val isPlacementRegistered = isDocPlacementRegistered(studentDoc)
        val studentName = studentDoc.getString("name").orEmpty().ifBlank { "Student" }

        if (!isPlacementRegistered) {
            throw IllegalStateException("Student $studentName ($phoneNumber) is registered in the University Database, but has NOT been activated for Placement Registrations. Contact your Placement Officer or Admin to enable placement access.")
        }

        // 3. Student is activated for placement! Link UID in 'students' collection
        val effectiveUid = uid.ifBlank { studentDoc.id }
        firestore.collection("students").document(studentDoc.id).update(
            mapOf(
                "uid" to effectiveUid,
                "isPlacementRegistered" to true,
                "status" to "ACTIVE"
            )
        ).await()

        val profile = UserProfile(
            uid = effectiveUid,
            name = studentName,
            email = studentDoc.getString("email").orEmpty(),
            phoneNumber = formattedPhone,
            registrationNumber = studentDoc.getString("registrationNumber").orEmpty(),
            branch = studentDoc.getString("branch").orEmpty(),
            cgpa = studentDoc.getDouble("cgpa") ?: 0.0,
            activeBacklogs = studentDoc.getLong("activeBacklogs")?.toInt() ?: 0,
            graduationYear = studentDoc.getLong("graduationYear")?.toInt() ?: 2025,
            role = "STUDENT",
            collegeId = studentDoc.getString("collegeId") ?: "univ_main"
        )
        cachedProfile = profile
        cachedCollegeId = profile.collegeId
        return@withContext "STUDENT"
    }

    suspend fun checkPhoneRegistration(phoneNumber: String): Result<Unit> = withContext(Dispatchers.IO) {
        val formattedPhone = normalizePhoneNumber(phoneNumber)

        try {
            // 1. Check PlacementOfficers
            val officerDoc = findUserByPhone("PlacementOfficers", phoneNumber)
            if (officerDoc != null) {
                return@withContext Result.success(Unit)
            }

            // 2. Check students
            val studentDoc = findUserByPhone("students", phoneNumber)
            if (studentDoc == null) {
                return@withContext Result.failure(IllegalStateException("Your mobile number ($formattedPhone) is not registered in the University Student Database. Please contact your Placement Officer or Administrator."))
            }

            val isPlacementRegistered = isDocPlacementRegistered(studentDoc)
            val studentName = studentDoc.getString("name").orEmpty().ifBlank { "Student" }

            if (!isPlacementRegistered) {
                return@withContext Result.failure(IllegalStateException("Student $studentName ($formattedPhone) is registered in the University Database, but has NOT been activated for Placement Registrations. Contact your Placement Officer or Admin."))
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =========================================================================
    // UNIVERSITY STUDENT DATABASE APIs (Strict Two-Tier Management)
    // =========================================================================

    suspend fun getUniversityStudents(): List<com.example.placeverify.data.UniversityStudent> = withContext(Dispatchers.IO) {
        val colId = collegeId()
        try {
            val snapshot = firestore.collection("students")
                .get(Source.DEFAULT).await()
            snapshot.documents.mapNotNull { doc ->
                val student = doc.toObject(com.example.placeverify.data.UniversityStudent::class.java)
                val studentCollege = student?.collegeId?.ifBlank { null } ?: doc.getString("collegeId") ?: "univ_main"
                if (colId != "univ_main" && studentCollege != colId) return@mapNotNull null
                val isReg = isDocPlacementRegistered(doc)
                student?.copy(
                    id = doc.id,
                    collegeId = studentCollege,
                    isPlacementRegistered = isReg
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getPlacementOfficers(): List<UserProfile> = withContext(Dispatchers.IO) {
        val colId = collegeId()
        try {
            val snapshot = firestore.collection("PlacementOfficers")
                .get(Source.DEFAULT).await()
            snapshot.documents.mapNotNull { doc ->
                val officerCollege = doc.getString("collegeId") ?: colId
                if (colId != "univ_main" && officerCollege != colId) return@mapNotNull null
                UserProfile(
                    uid = doc.id,
                    name = doc.getString("name").orEmpty(),
                    email = doc.getString("email").orEmpty(),
                    phoneNumber = doc.getString("phoneNumber").orEmpty(),
                    role = "PLACEMENT_OFFICER",
                    collegeId = officerCollege
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun addUniversityStudent(student: com.example.placeverify.data.UniversityStudent): Result<String> = withContext(Dispatchers.IO) {
        val colId = collegeId()
        val formattedPhone = normalizePhoneNumber(student.phoneNumber)
        val user = auth.currentUser

        try {
            // 1. Duplicate Mobile Phone Check across students & PlacementOfficers
            val existingStudent = findUserByPhone("students", formattedPhone)
            if (existingStudent != null) {
                val existingName = existingStudent.getString("name").orEmpty().ifBlank { "a student" }
                return@withContext Result.failure(IllegalStateException("Mobile number $formattedPhone is already registered to student '$existingName'."))
            }

            val existingOfficer = findUserByPhone("PlacementOfficers", formattedPhone)
            if (existingOfficer != null) {
                val existingName = existingOfficer.getString("name").orEmpty().ifBlank { "a placement officer" }
                return@withContext Result.failure(IllegalStateException("Mobile number $formattedPhone is already registered to placement officer '$existingName'."))
            }

            val docRef = firestore.collection("students").document()
            val studentData = hashMapOf<String, Any?>(
                "id" to docRef.id,
                "registrationNumber" to student.registrationNumber.trim(),
                "name" to student.name.trim(),
                "email" to student.email.trim(),
                "phoneNumber" to formattedPhone,
                "branch" to student.branch.trim(),
                "cgpa" to student.cgpa,
                "graduationYear" to student.graduationYear,
                "activeBacklogs" to student.activeBacklogs,
                "collegeId" to colId,
                "isPlacementRegistered" to student.isPlacementRegistered,
                "status" to if (student.isPlacementRegistered) "ACTIVE" else "UNREGISTERED",
                "addedBy" to (user?.uid ?: ""),
                "addedAt" to java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            )
            docRef.set(studentData).await()
            Result.success("Student ${student.name} added to University Database.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun togglePlacementRegistration(studentId: String, isRegistered: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val docRef = firestore.collection("students").document(studentId)
            docRef.update("isPlacementRegistered", isRegistered).await()
            Result.success(isRegistered)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUniversityStudent(studentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestore.collection("students").document(studentId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =========================================================================
    // DRIVE APPLICANTS MANAGEMENT APIs
    // =========================================================================

    suspend fun getDriveApplicants(driveId: String): List<UserProfile> = withContext(Dispatchers.IO) {
        try {
            val snapshot = firestore.collection("placementRegistrations")
                .whereEqualTo("driveId", driveId)
                .get(Source.DEFAULT).await()

            snapshot.documents.mapNotNull { doc ->
                val name = doc.getString("studentName") ?: doc.getString("userName") ?: "Student"
                val email = doc.getString("studentEmail") ?: ""
                val phone = doc.getString("studentPhone") ?: ""
                val regNo = doc.getString("registrationNumber") ?: ""
                val branch = doc.getString("branch") ?: ""
                val uid = doc.getString("userId") ?: doc.id
                UserProfile(
                    uid = uid,
                    name = name,
                    email = email,
                    phoneNumber = phone,
                    registrationNumber = regNo,
                    branch = branch,
                    role = "STUDENT"
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun addStudentToDrive(driveId: String, student: com.example.placeverify.data.UniversityStudent): Result<String> = withContext(Dispatchers.IO) {
        if (!student.isPlacementRegistered) {
            return@withContext Result.failure(IllegalStateException("Student must be activated for placement registration first."))
        }
        try {
            val docId = "${student.id}_${driveId}"
            val regRef = firestore.collection("placementRegistrations").document(docId)
            val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            val data = hashMapOf<String, Any?>(
                "id" to docId,
                "driveId" to driveId,
                "userId" to student.id,
                "studentName" to student.name,
                "studentEmail" to student.email,
                "studentPhone" to student.phoneNumber,
                "registrationNumber" to student.registrationNumber,
                "branch" to student.branch,
                "cgpa" to student.cgpa,
                "collegeId" to student.collegeId,
                "appliedDate" to dateStr,
                "status" to "REGISTERED"
            )
            regRef.set(data).await()
            Result.success("Student ${student.name} added to placement drive.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeStudentFromDrive(driveId: String, studentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val docId = "${studentId}_${driveId}"
            firestore.collection("placementRegistrations").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Student Drive Registration with Fallback
    suspend fun registerStudentForDrive(opportunity: PlacementOpportunity): Result<String> = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext Result.failure(IllegalStateException("Please sign in to register."))
        val uid = user.uid
        val colId = collegeId()

        try {
            functions.getHttpsCallable("registerForPlacement")
                .call(mapOf("driveId" to opportunity.id)).await()
        } catch (_: Exception) {
            // Fallback to client-side write if Cloud Function is un-deployed or offline
        }

        return@withContext try {
            val regRef = firestore.collection("placementRegistrations").document("${uid}_${opportunity.id}")
            val profile = getCurrentUserProfile()
            val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            val regData = hashMapOf<String, Any?>(
                "id" to regRef.id,
                "registrationId" to regRef.id,
                "driveId" to opportunity.id,
                "placementDriveId" to opportunity.id,
                "opportunityId" to opportunity.id,
                "userId" to uid,
                "uid" to uid,
                "collegeId" to colId,
                "companyName" to opportunity.companyName,
                "company" to opportunity.companyName,
                "role" to opportunity.title,
                "opportunityTitle" to opportunity.title,
                "studentName" to (profile?.name ?: user.displayName ?: "Student"),
                "studentEmail" to (profile?.email ?: user.email ?: ""),
                "registrationNumber" to (profile?.registrationNumber ?: ""),
                "branch" to (profile?.branch ?: ""),
                "cgpa" to (profile?.cgpa ?: 0.0),
                "status" to "Registered",
                "registeredAt" to System.currentTimeMillis(),
                "appliedDate" to dateStr
            )
            regRef.set(regData).await()

            val appRef = firestore.collection("applications").document("${uid}_${opportunity.id}")
            appRef.set(mapOf(
                "id" to appRef.id,
                "userId" to uid,
                "collegeId" to colId,
                "opportunityId" to opportunity.id,
                "opportunityTitle" to opportunity.title,
                "companyName" to opportunity.companyName,
                "appliedDate" to dateStr,
                "status" to "Applied",
                "ctc" to opportunity.ctc
            )).await()

            Result.success(regRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Publish & Review Placement Drive
    suspend fun publishDrive(data: Map<String, String>) = withContext(Dispatchers.IO) {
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

            if (!isDraft) {
                firestore.collection("opportunities").document(driveId).set(driveData).await()
            }
        }
    }

    suspend fun reviewDrive(driveId: String, approved: Boolean, note: String) = withContext(Dispatchers.IO) {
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

    // Fetch ALL campus drives available in dataset sorted by deadline descending
    suspend fun getAllCampusDrives(): List<PlacementOpportunity> = withContext(Dispatchers.IO) {
        val colId = collegeId()
        val oppSnap = try {
            firestore.collection("opportunities").whereEqualTo("collegeId", colId).get(Source.DEFAULT).await()
        } catch (_: Exception) { null }

        val driveSnap = try {
            firestore.collection("placementDrives").whereEqualTo("collegeId", colId).get(Source.DEFAULT).await()
        } catch (_: Exception) { null }

        val oppList = oppSnap?.documents.orEmpty().mapNotNull { doc ->
            doc.toObject(PlacementOpportunity::class.java)?.copy(id = doc.id)
        }

        val driveList = driveSnap?.documents.orEmpty().map { doc ->
            val isVer = doc.getBoolean("isVerified") ?: (doc.getString("legalVerificationStatus") == "VERIFIED")
            val legalStat = doc.getString("legalVerificationStatus").orEmpty().ifBlank { if (isVer) "VERIFIED" else "UNVERIFIED" }
            val verLevel = doc.getString("verificationLevel").orEmpty().ifBlank {
                if (legalStat == "VERIFIED" || isVer) "GREAT" else "UNVERIFIED"
            }
            PlacementOpportunity(
                id = doc.id,
                companyName = doc.getString("companyName").orEmpty().ifBlank { doc.getString("company").orEmpty() },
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

        val mergedMap = LinkedHashMap<String, PlacementOpportunity>()
        (oppList + driveList).forEach { item ->
            if (item.id.isNotBlank() && item.companyName.isNotBlank()) {
                mergedMap[item.id] = item
            }
        }
        val list = mergedMap.values.toList()
        return@withContext sortByDeadlineDescending(list)
    }

    suspend fun requestKit(companyId: String, role: String): String = withContext(Dispatchers.IO) {
        val result = functions.getHttpsCallable("requestPreparationKit")
            .call(mapOf("companyId" to companyId, "role" to role)).await().getData() as Map<*, *>
        return@withContext result["kitId"] as String
    }

    fun preparationKitId(companyId: String, role: String): String {
        val normalized = Normalizer.normalize(role, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim().replace(Regex("\\s+"), " ")
        return MessageDigest.getInstance("SHA-256").digest("$companyId|$normalized".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun database() = firestore

    suspend fun getInterviewCompanies(): List<PlacementOpportunity> = withContext(Dispatchers.IO) {
        return@withContext getAllCampusDrives()
    }

    suspend fun getInterviewResearch(opportunityId: String): InterviewResearch? = withContext(Dispatchers.IO) {
        firestore.collection("interviewResearch").document(opportunityId).get(Source.DEFAULT).await()
            .toObject(InterviewResearch::class.java)
    }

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
                trySend(sortByDeadlineDescending(list))
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun getOpportunities(): List<PlacementOpportunity> = withContext(Dispatchers.IO) {
        return@withContext getAllCampusDrives()
    }

    suspend fun getOfficerDrives(): List<PlacementOpportunity> = withContext(Dispatchers.IO) {
        val snapshot = firestore.collection("placementDrives").whereEqualTo("collegeId", collegeId())
            .get(Source.DEFAULT).await()
        val list = snapshot.documents.map { doc ->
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
        return@withContext sortByDeadlineDescending(list)
    }

    suspend fun addOpportunity(opportunity: PlacementOpportunity) = withContext(Dispatchers.IO) {
        try {
            firestore.collection("opportunities").document(opportunity.id).set(opportunity).await()
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun deleteDrive(driveId: String) = withContext(Dispatchers.IO) {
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

    suspend fun getApplications(): List<ApplicationItem> = withContext(Dispatchers.IO) {
        val snapshot = firestore.collection("applications").whereEqualTo("collegeId", collegeId()).whereEqualTo("userId", auth.currentUser?.uid).get(Source.DEFAULT).await()
        return@withContext snapshot.documents.mapNotNull { doc ->
            doc.toObject(ApplicationItem::class.java)?.copy(id = doc.id)
        }
    }

    suspend fun addApplication(application: ApplicationItem) = withContext(Dispatchers.IO) {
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

    suspend fun getMisinformationReports(): List<MisinformationReport> = withContext(Dispatchers.IO) {
        val snapshot = firestore.collection("misinformationReports").whereEqualTo("collegeId", collegeId()).get(Source.DEFAULT).await()
        return@withContext snapshot.documents.mapNotNull { doc ->
            doc.toObject(MisinformationReport::class.java)?.copy(id = doc.id)
        }
    }

    suspend fun addMisinformationReport(report: MisinformationReport) = withContext(Dispatchers.IO) {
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

    suspend fun getVerificationRequests(): List<VerificationRequest> = withContext(Dispatchers.IO) {
        val snapshot = firestore.collection("verificationRequests").whereEqualTo("collegeId", collegeId()).whereEqualTo("status", "Pending").get(Source.DEFAULT).await()
        return@withContext snapshot.documents.mapNotNull { doc ->
            doc.toObject(VerificationRequest::class.java)?.copy(id = doc.id)
        }
    }

    suspend fun updateVerificationRequestStatus(id: String, status: String) = withContext(Dispatchers.IO) {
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

    suspend fun getNotifications(): List<NotificationItem> = withContext(Dispatchers.IO) {
        val snapshot = firestore.collection("notifications").whereEqualTo("collegeId", collegeId()).whereEqualTo("userId", auth.currentUser?.uid).get(Source.DEFAULT).await()
        return@withContext snapshot.documents.mapNotNull { doc ->
            doc.toObject(NotificationItem::class.java)?.copy(id = doc.id)
        }
    }
}
