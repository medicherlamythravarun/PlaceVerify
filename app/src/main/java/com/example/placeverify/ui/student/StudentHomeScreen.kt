package com.example.placeverify.ui.student

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.*
import com.example.placeverify.ui.theme.*

private data class FilterCategory(val id: String, val label: String, val icon: ImageVector)

@Composable
fun StudentHomeScreen(
    opportunities: List<PlacementOpportunity>,
    onOpportunityClick: (PlacementOpportunity) -> Unit,
    onProfileClick: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    val filterCategories = remember {
        listOf(
            FilterCategory("All", "All Drives", Icons.Default.Work),
            FilterCategory("Verified Only", "Verified", Icons.Default.Verified),
            FilterCategory("CTC at least 20L INR/year", "High CTC (>20L)", Icons.Default.MonetizationOn),
            FilterCategory("Flagged", "Risk Alerts", Icons.Default.GppBad)
        )
    }

    val filteredOpportunities = remember(searchQuery, selectedFilter, opportunities) {
        opportunities.filter { opp ->
            val matchesSearch = opp.matchesSearch(searchQuery)
            val matchesFilter = when (selectedFilter) {
                "Verified Only" -> opp.isLegallyVerified()
                "CTC at least 20L INR/year" -> opp.hasHighCompensation()
                "Flagged" -> opp.isRiskFlagged()
                else -> true
            }
            matchesSearch && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(OffWhiteBg)
            .padding(16.dp)
    ) {
        // Top Header Banner with Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Campus Placement Feed",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkCharcoal
                )
                Text(
                    text = "College-reviewed corporate recruitment opportunities",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search company, role or location...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = DarkCharcoal) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = PureWhite,
                unfocusedContainerColor = PureWhite,
                focusedBorderColor = DarkCharcoal,
                unfocusedBorderColor = CardBorder
            )
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Category Icon Selector Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filterCategories, key = { it.id }) { cat ->
                val isSelected = selectedFilter == cat.id
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) DarkCharcoal else PureWhite,
                    border = if (!isSelected) androidx.compose.foundation.BorderStroke(1.dp, CardBorder) else null,
                    shadowElevation = if (isSelected) 3.dp else 1.dp,
                    modifier = Modifier.clickable { selectedFilter = cat.id }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = cat.icon,
                            contentDescription = cat.label,
                            tint = if (isSelected) PrimaryAmberYellow else DarkCharcoal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (isSelected) PureWhite else TextPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (filteredOpportunities.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No drives match the selected filters.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        } else {
            // Opportunities List
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredOpportunities, key = { it.id }) { opp ->
                    OpportunityCard(opportunity = opp, onClick = { onOpportunityClick(opp) })
                }
            }
        }
    }
}

@Composable
fun OpportunityCard(
    opportunity: PlacementOpportunity,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CardBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = opportunity.companyName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkCharcoal
                )

                val secLevel = opportunity.getSecurityLevel()
                val label = when (secLevel) {
                    "GREAT" -> "Great Security"
                    "MEDIUM" -> "Medium Risk"
                    "RISKY" -> "Risky"
                    else -> "Unverified"
                }
                val bg = when (secLevel) {
                    "GREAT" -> SoftGreenBg
                    "MEDIUM" -> SoftAmberBg
                    else -> SoftRoseBg
                }
                val color = when (secLevel) {
                    "GREAT" -> SuccessGreen
                    "MEDIUM" -> WarningAmber
                    else -> ErrorRed
                }

                // AI Security Badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (secLevel == "GREAT") {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified",
                                tint = SuccessGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = color
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = opportunity.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SoftYellowSurface
                ) {
                    Text(
                        text = "CTC: ${opportunity.ctc}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkCharcoal
                    )
                }

                Text(
                    text = "Deadline: ${opportunity.deadline}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}
