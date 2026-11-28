package com.example.placeverify

import com.example.placeverify.data.*
import org.junit.Assert.*
import org.junit.Test

class OpportunityStatusTest {
    @Test fun legacyApprovalDoesNotImplyVerificationOrRisk() {
        val legacy = PlacementOpportunity(isVerified = true, credibilityScore = 0, ctc = "?20 LPA")
        assertFalse(legacy.isLegallyVerified())
        assertFalse(legacy.isRiskFlagged())
        assertFalse(legacy.hasHighCompensation())
    }
    @Test fun explicitStatusesAndStructuredCompensationAreIndependent() {
        val item = PlacementOpportunity(legalVerificationStatus = "VERIFIED", recruitmentRiskStatus = "FLAGGED", annualCompensationInr = 2000000.0)
        assertTrue(item.isLegallyVerified())
        assertTrue(item.isRiskFlagged())
        assertTrue(item.hasHighCompensation())
    }
    @Test fun searchReturnsNoFalseMatches() {
        val records = listOf(PlacementOpportunity(title = "Developer", companyName = "Example", location = "Pune"))
        assertTrue(records.filter { it.matchesSearch("no such company") }.isEmpty())
        assertEquals(1, records.filter { it.matchesSearch("pUnE") }.size)
    }
    @Test fun missingAndBoundaryValuesDoNotInventEvidence() {
        assertFalse(PlacementOpportunity(approvalStatus = "APPROVED").isLegallyVerified())
        assertFalse(PlacementOpportunity(recruitmentRiskStatus = "UNASSESSED").isRiskFlagged())
        assertFalse(PlacementOpportunity(annualCompensationInr = 1999999.0).hasHighCompensation())
        assertFalse(PlacementOpportunity(ctc = "20 LPA").hasHighCompensation())
        assertTrue(PlacementOpportunity(annualCompensationInr = 2000000.0).hasHighCompensation())
        assertFalse(PlacementOpportunity(legalVerificationStatus = "PENDING").isLegallyVerified())
    }
}
