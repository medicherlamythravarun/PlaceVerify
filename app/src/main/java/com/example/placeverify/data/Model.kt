package com.example.placeverify.data

enum class UserRole {
    STUDENT,
    PLACEMENT_OFFICER,
    SUPER_ADMIN
}

data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val role: String = "STUDENT",
    val institution: String = "",
    val registrationNumber: String = "",
    val branch: String = "",
    val graduationYear: Int = 0,
    val cgpa: Double = 0.0,
    val activeBacklogs: Int = 0,
    val collegeId: String = "univ_main",
)

data class UniversityStudent(
    val id: String = "",
    val registrationNumber: String = "",
    val name: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val branch: String = "",
    val cgpa: Double = 0.0,
    val graduationYear: Int = 2025,
    val activeBacklogs: Int = 0,
    val collegeId: String = "univ_main",
    val isPlacementRegistered: Boolean = false,
    val addedBy: String = "",
    val addedAt: String = ""
)

data class DriveCriteria(val branches: List<String> = emptyList(), val minimumCgpa: Double? = null, val graduationYear: Int? = null, val maxBacklogs: Int? = null)

data class PlacementOpportunity(
    val id: String = "",
    val title: String = "",
    val companyName: String = "",
    val location: String = "",
    val ctc: String = "",
    val roleType: String = "",
    val deadline: String = "",
    val credibilityScore: Int = 0,
    val isVerified: Boolean = false,
    val verificationEvidence: String = "",
    val approvalStatus: String = "",
    val legalVerificationStatus: String = "",
    val verificationLevel: String = "",
    val recruitmentRiskStatus: String = "",
    val annualCompensationInr: Double? = null,
    val eligibilityCriteria: String = "",
    val criteria: DriveCriteria? = null,
    val registryIdentifier: String = "",
    val registryRecordId: String = "",
    val registryRetrievedAt: String = "",
    val companyWebsite: String = "",
    val applicationLink: String = "",
    val hiringRounds: String = "",
    val skills: String = "",
    val description: String = "",
    val appliedStatus: String? = null,
    val logoUrl: String = ""
)

data class ApplicationItem(
    val id: String = "",
    val opportunityId: String = "",
    val opportunityTitle: String = "",
    val companyName: String = "",
    val appliedDate: String = "",
    val status: String = "",
    val ctc: String = ""
)

data class MisinformationReport(
    val id: String = "",
    val title: String = "",
    val companyName: String = "",
    val reportedBy: String = "",
    val reason: String = "",
    val status: String = "",
    val date: String = ""
)

data class VerificationRequest(
    val id: String = "",
    val title: String = "",
    val companyName: String = "",
    val submittedBy: String = "",
    val date: String = "",
    val status: String = "",
    val credibilityScoreCheck: Int = 0
)

data class NotificationItem(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val time: String = "",
    val isRead: Boolean = false,
    val type: String = ""
)

// Legacy isVerified records administrative approval, not legal verification or risk.
fun PlacementOpportunity.isLegallyVerified() = legalVerificationStatus == "VERIFIED" || isGreatSecurity()
fun PlacementOpportunity.isRiskFlagged() = recruitmentRiskStatus == "FLAGGED" || isRisky()
fun PlacementOpportunity.hasHighCompensation() = (annualCompensationInr ?: 0.0) >= 2_000_000.0

fun PlacementOpportunity.getSecurityLevel(): String {
    val level = verificationLevel.uppercase(java.util.Locale.ROOT)
    if (level in listOf("GREAT", "MEDIUM", "RISKY", "UNVERIFIED")) return level

    val status = legalVerificationStatus.uppercase(java.util.Locale.ROOT)
    if (status == "GREAT" || status == "VERIFIED" || isVerified) return "GREAT"
    if (status == "MEDIUM" || status == "MEDIUM_RISK") return "MEDIUM"
    if (status == "RISKY" || status == "HIGH_RISK") return "RISKY"
    return "UNVERIFIED"
}

fun PlacementOpportunity.isGreatSecurity() = getSecurityLevel() == "GREAT"
fun PlacementOpportunity.isMediumRisk() = getSecurityLevel() == "MEDIUM"
fun PlacementOpportunity.isRisky() = getSecurityLevel() == "RISKY"
fun PlacementOpportunity.isUnverified() = getSecurityLevel() == "UNVERIFIED"

fun PlacementOpportunity.isDeadlineExpired(): Boolean {
    if (deadline.isBlank()) return false
    return try {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        val deadlineDate = sdf.parse(deadline.trim())
        val todayStr = sdf.format(java.util.Date())
        val todayDate = sdf.parse(todayStr)
        deadlineDate != null && deadlineDate.before(todayDate)
    } catch (_: Exception) {
        false
    }
}

fun PlacementOpportunity.isClosed(): Boolean = approvalStatus == "CLOSED" || isDeadlineExpired()

fun PlacementOpportunity.matchesSearch(query: String): Boolean =
    title.contains(query, ignoreCase = true) || companyName.contains(query, ignoreCase = true) || location.contains(query, ignoreCase = true)
