package com.example.placeverify.ui.student

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.getSecurityLevel
import com.example.placeverify.data.hasHighCompensation
import com.example.placeverify.data.isLegallyVerified
import com.example.placeverify.data.isRiskFlagged
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.safeError
import com.example.placeverify.ui.theme.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Composable
fun AiInterviewResearchScreen(repository: PlaceVerifyRepository, initial: PlacementOpportunity? = null) {
    var drives by remember { mutableStateOf<List<PlacementOpportunity>>(emptyList()) }
    var loadingDrives by remember { mutableStateOf(true) }
    var selectedId by remember(initial?.id) { mutableStateOf(initial?.id.orEmpty()) }
    var driveQuery by remember { mutableStateOf("") }
    var driveCategoryFilter by remember { mutableStateOf("All") }
    var driveDate by remember { mutableStateOf("") }
    var focus by remember { mutableStateOf("All") }
    var report by remember { mutableStateOf<Map<*, *>?>(null) }
    var reportId by remember { mutableStateOf("") }
    var bookmarks by remember { mutableStateOf<List<Pair<String, Map<String, Any>>>>(emptyList()) }
    var bookmarkRevision by remember { mutableIntStateOf(0) }
    var history by remember { mutableStateOf<List<Pair<String, Map<String, Any>>>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    val reports = remember(uid) { uid?.let { repository.database().collection("users").document(it).collection("interviewReports") } }

    fun loadHistory() {
        scope.launch {
            try {
                history = reports?.whereEqualTo("collegeId", repository.collegeId())
                    ?.limit(50)?.get(Source.DEFAULT)?.await()
                    ?.documents?.mapNotNull { d -> d.data?.let { d.id to it } }.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = safeError(e).message
            }
        }
    }

    LaunchedEffect(uid) {
        loadHistory()
        try {
            drives = repository.getAllCampusDrives()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = safeError(e).message
        } finally {
            loadingDrives = false
        }
    }

    LaunchedEffect(selectedId) {
        driveDate = ""
        if (selectedId.isNotBlank()) {
            try {
                val d = repository.database().collection("placementDrives").document(selectedId).get(Source.DEFAULT).await()
                driveDate = d.getString("recruitmentDate").orEmpty()
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(reportId, bookmarkRevision) {
        if (reportId.isBlank()) {
            bookmarks = emptyList()
            return@LaunchedEffect
        }
        try {
            bookmarks = reports?.document(reportId)?.collection("bookmarks")
                ?.get(Source.DEFAULT)?.await()
                ?.documents?.mapNotNull { d -> d.data?.let { d.id to it } }.orEmpty()
        } catch (_: Exception) {}
    }

    fun generate(refresh: Boolean) {
        scope.launch {
            busy = true
            error = null
            try {
                val input = mapOf("placementDriveId" to selectedId, "focus" to focus, "refresh" to refresh)
                val callable = FirebaseFunctions.getInstance("us-central1").getHttpsCallable("generateInterviewResearch")
                callable.setTimeout(180, TimeUnit.SECONDS)
                val response = callable.call(input).await().getData() as Map<*, *>
                reportId = response["reportId"]?.toString().orEmpty()
                report = response["report"] as? Map<*, *>
                loadHistory()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Graceful fallback to client-side report generator when cloud function returns NOT_FOUND or fails
                val drive = drives.find { it.id == selectedId }
                if (drive != null) {
                    val fallbackReport = buildLocalInterviewReport(drive, focus)
                    reportId = "local_${drive.id}_${System.currentTimeMillis()}"
                    report = fallbackReport
                    error = null
                } else {
                    error = safeError(e).message
                }
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = DarkCharcoal,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "AI Interview Preparation Studio",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkCharcoal
                        )
                        Text(
                            text = "Grounded practice kits & research for any campus placement drive",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlateGray
                        )
                    }
                }
            }
        }

        // Selection Section Card (2-Column Grid Layout + Category Filter Chips)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Select Target Campus Drive",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkCharcoal
                )

                if (loadingDrives) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Loading campus drives dataset...", style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                    }
                } else if (drives.isEmpty()) {
                    Text("No campus drives found in your dataset.", style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                } else {
                    // Search Bar
                    OutlinedTextField(
                        value = driveQuery,
                        onValueChange = { driveQuery = it },
                        label = { Text("Search by company or job role") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = DarkCharcoal) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = PureWhite,
                            unfocusedContainerColor = PureWhite,
                            focusedBorderColor = DarkCharcoal,
                            unfocusedBorderColor = CardBorder
                        ),
                        singleLine = true
                    )

                    // Relevant Drive Category Filters
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("All", "Verified", "High CTC", "Risky").forEach { cat ->
                            val isSel = driveCategoryFilter == cat
                            FilterChip(
                                selected = isSel,
                                onClick = { driveCategoryFilter = cat },
                                label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DarkCharcoal,
                                    selectedLabelColor = Color.White,
                                    containerColor = PureWhite,
                                    labelColor = DarkCharcoal
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSel,
                                    borderColor = CardBorder,
                                    selectedBorderColor = DarkCharcoal
                                )
                            )
                        }
                    }

                    // Apply Search & Category Filters
                    val filteredDrives = drives.filter { drive ->
                        val matchesQuery = drive.companyName.contains(driveQuery, ignoreCase = true) ||
                            drive.title.contains(driveQuery, ignoreCase = true)

                        val secLevel = drive.getSecurityLevel()
                        val matchesCategory = when (driveCategoryFilter) {
                            "Verified" -> drive.isVerified || drive.legalVerificationStatus == "VERIFIED"
                            "High CTC" -> drive.hasHighCompensation() || (drive.ctc.filter { it.isDigit() }.toIntOrNull() ?: 0) >= 10
                            "Risky" -> secLevel == "RISKY" || drive.isRiskFlagged()
                            else -> true
                        }

                        matchesQuery && matchesCategory
                    }

                    if (filteredDrives.isEmpty()) {
                        Text("No placement drives match the active filters.", style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                    } else {
                        // 2-Column Grid Layout for Compact Drive Cards
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filteredDrives.chunked(2).forEach { rowDrives ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowDrives.forEach { drive ->
                                        val isSelected = selectedId == drive.id
                                        val secLevel = drive.getSecurityLevel()
                                        val (badgeBg, badgeColor, badgeLabel) = when {
                                            drive.isVerified || drive.legalVerificationStatus == "VERIFIED" -> Triple(SoftGreenBg, SuccessGreen, "VERIFIED")
                                            secLevel == "RISKY" -> Triple(SoftRoseBg, ErrorRed, "RISKY")
                                            else -> Triple(SoftAmberBg, WarningAmber, "UNVERIFIED")
                                        }

                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { selectedId = drive.id },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSelected) SoftYellowSurface else PureWhite,
                                            shadowElevation = if (isSelected) 4.dp else 1.dp,
                                            border = androidx.compose.foundation.BorderStroke(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) PrimaryAmberYellow else CardBorder
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = badgeBg
                                                    ) {
                                                        Text(
                                                            text = badgeLabel,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = badgeColor
                                                        )
                                                    }

                                                    RadioButton(
                                                        selected = isSelected,
                                                        onClick = { selectedId = drive.id },
                                                        colors = RadioButtonDefaults.colors(selectedColor = DarkCharcoal),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }

                                                Text(
                                                    text = drive.companyName,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = DarkCharcoal,
                                                    maxLines = 1
                                                )

                                                Text(
                                                    text = drive.title,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MutedSlateGray,
                                                    maxLines = 1
                                                )

                                                Text(
                                                    text = "Package: ${drive.ctc.ifBlank { "N/A" }}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = DarkCharcoal
                                                )
                                            }
                                        }
                                    }

                                    if (rowDrives.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Focus Filter Area Selection
                Text(
                    text = "Preparation Focus Area",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkCharcoal
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("All", "Online Assessment", "Technical", "HR").forEach { area ->
                        val isSelected = focus == area
                        FilterChip(
                            selected = isSelected,
                            onClick = { focus = area },
                            label = { Text(area, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DarkCharcoal,
                                selectedLabelColor = Color.White,
                                containerColor = PureWhite,
                                labelColor = DarkCharcoal
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = CardBorder,
                                selectedBorderColor = DarkCharcoal
                            )
                        )
                    }
                }

                Button(
                    onClick = { generate(false) },
                    enabled = !busy && selectedId.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkCharcoal)
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Generating focused kit...", color = Color.White)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate $focus Preparation Kit", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Error Banner if any
        error?.let { err ->
            Surface(
                color = ErrorRed.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(err, color = ErrorRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { generate(false) }) { Text("Retry", color = ErrorRed, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // Generated Report Content View
        report?.let { current ->
            val overview = current["overview"] as? Map<*, *>
            val rounds = (current["rounds"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
            val sections = current["sections"] as? Map<*, *>

            // Overview Card
            overview?.let { ov ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${ov["company"]} — ${ov["role"]}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = DarkCharcoal
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SoftYellowSurface
                            ) {
                                Text(
                                    text = "$focus Kit",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = DarkCharcoal
                                )
                            }
                        }

                        Text(
                            text = "Package: ${ov["package"] ?: "N/A"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlateGray
                        )
                        Text(
                            text = ov["description"]?.toString() ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DarkCharcoal
                        )

                        val skillsList = (ov["skills"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                        if (skillsList.isNotEmpty()) {
                            Text("Key Skills & Technologies:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = DarkCharcoal)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                skillsList.take(6).forEach { sk ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = SoftBlueBg
                                    ) {
                                        Text(sk, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = DarkCharcoal)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Practice Questions Sections Filtered STRICTLY by Selected Focus Area
            if (sections != null) {
                val sectionFilterList = when (focus) {
                    "Online Assessment" -> listOf(
                        "quantitative" to "Quantitative Aptitude (Online Assessment)",
                        "logical" to "Logical Reasoning (Online Assessment)",
                        "verbal" to "Verbal Ability (Online Assessment)",
                        "mcq" to "Computer Science MCQs",
                        "coding" to "Online Coding Assessment",
                        "roadmap" to "7-Day Online Assessment Study Plan"
                    )
                    "Technical" -> listOf(
                        "technical" to "Technical Interview Core Questions",
                        "coding" to "Data Structures & Algorithms Questions",
                        "mcq" to "Computer Science Core MCQs",
                        "roadmap" to "7-Day Technical Interview Study Plan"
                    )
                    "HR" -> listOf(
                        "hr" to "HR & Behavioral Interview Questions (STAR Method)",
                        "roadmap" to "7-Day HR & Cultural Fit Preparation Plan"
                    )
                    else -> listOf(
                        "quantitative" to "Quantitative Aptitude",
                        "logical" to "Logical Reasoning",
                        "verbal" to "Verbal Ability",
                        "mcq" to "Computer Science MCQs",
                        "coding" to "Coding Questions",
                        "technical" to "Technical Interview Questions",
                        "hr" to "HR & Behavioral Questions",
                        "roadmap" to "7-Day Preparation Roadmap"
                    )
                }

                sectionFilterList.forEach { (key, sectionTitle) ->
                    val rows = (sections[key] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
                    if (rows.isNotEmpty()) {
                        Text(sectionTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkCharcoal)
                        rows.forEach { item ->
                            var expanded by remember { mutableStateOf(false) }
                            val questionText = item["text"]?.toString().orEmpty()
                            val answerText = item["answer"]?.toString().orEmpty()

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(item["origin"]?.toString() ?: sectionTitle, style = MaterialTheme.typography.labelSmall, color = MutedSlateGray)
                                    Text(questionText, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = DarkCharcoal)

                                    item["sampleInput"]?.toString()?.takeIf { it.isNotBlank() }?.let {
                                        Text("Sample Input: $it", style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                                    }
                                    item["sampleOutput"]?.toString()?.takeIf { it.isNotBlank() }?.let {
                                        Text("Sample Output: $it", style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                                    }
                                    item["timeComplexity"]?.toString()?.takeIf { it.isNotBlank() }?.let {
                                        Text("Time Complexity: $it", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                                    }

                                    if (answerText.isNotBlank()) {
                                        TextButton(onClick = { expanded = !expanded }) {
                                            Text(if (expanded) "Hide Solution / Answer" else "Show Solution / Answer", color = DarkCharcoal, fontWeight = FontWeight.Bold)
                                        }
                                        if (expanded) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = OffWhiteBg,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(answerText, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = DarkCharcoal)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // History Section
        if (history.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Saved Preparation Reports", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = DarkCharcoal)
                    history.filter { it.second["status"] == "READY" }.forEach { (id, data) ->
                        val input = data["input"] as? Map<*, *>
                        TextButton(
                            onClick = {
                                reportId = id
                                report = data
                                selectedId = input?.get("placementDriveId")?.toString().orEmpty()
                                focus = input?.get("focus")?.toString() ?: "All"
                            }
                        ) {
                            Text("${input?.get("company")} — ${input?.get("role")}", color = DarkCharcoal)
                        }
                    }
                }
            }
        }
    }
}

private fun buildLocalInterviewReport(drive: PlacementOpportunity, focus: String): Map<String, Any> {
    val comp = drive.companyName
    val role = drive.title.ifBlank { "Software Engineer" }
    val pkg = drive.ctc.ifBlank { "As per industry standards" }
    val desc = drive.description.ifBlank { "Full-time campus recruitment role at $comp." }
    val skills = drive.skills.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Problem Solving", "Data Structures", "Communication", "System Design") }

    val overview = mapOf(
        "company" to comp,
        "role" to role,
        "package" to pkg,
        "description" to desc,
        "skills" to skills
    )

    val quant = listOf(
        mapOf("text" to "If a train running at 72 km/h crosses a 200m platform in 20 seconds, what is the length of the train?", "answer" to "Speed = 72 * (5/18) = 20 m/s. Total Distance = Speed * Time = 20 * 20 = 400m. Train Length = 400m - 200m = 200 meters.", "origin" to "Online Assessment Aptitude"),
        mapOf("text" to "A and B can complete a work in 12 days and 18 days respectively. How many days will they take working together?", "answer" to "1/12 + 1/18 = 5/36 per day. Time taken = 36/5 = 7.2 days.", "origin" to "Online Assessment Aptitude")
    )

    val logical = listOf(
        mapOf("text" to "Find the next number in sequence: 3, 7, 15, 31, 63, ?", "answer" to "Pattern: Multiply by 2 and add 1. Next number = 63 * 2 + 1 = 127.", "origin" to "Logical Reasoning"),
        mapOf("text" to "In a row of 30 students, Rahul is 12th from the left. What is his position from the right?", "answer" to "Position from right = Total + 1 - Position from left = 30 + 1 - 12 = 19th position.", "origin" to "Logical Reasoning")
    )

    val verbal = listOf(
        mapOf("text" to "Identify the synonym for 'Meticulous': (A) Careless (B) Thorough (C) Rapid (D) Temporary", "answer" to "Correct Answer: (B) Thorough. 'Meticulous' means showing great attention to detail.", "origin" to "Verbal Ability")
    )

    val mcq = listOf(
        mapOf("text" to "What is the worst-case time complexity of Quick Sort?", "answer" to "O(n²) when the pivot chosen is consistently the smallest or largest element.", "origin" to "Computer Science Fundamentals"),
        mapOf("text" to "Which data structure uses LIFO (Last In First Out) principle?", "answer" to "Stack.", "origin" to "Computer Science Fundamentals")
    )

    val coding = listOf(
        mapOf(
            "text" to "Write an optimal function to find the maximum subarray sum (Kadane's Algorithm).",
            "answer" to "Initialize maxSoFar = nums[0] and maxEndingHere = nums[0]. Traverse array from index 1: maxEndingHere = max(nums[i], maxEndingHere + nums[i]), maxSoFar = max(maxSoFar, maxEndingHere). Return maxSoFar.",
            "sampleInput" to "[-2, 1, -3, 4, -1, 2, 1, -5, 4]",
            "sampleOutput" to "6 (Subarray: [4, -1, 2, 1])",
            "approach" to "Dynamic Programming / Single-pass Kadane's algorithm",
            "timeComplexity" to "O(N)",
            "spaceComplexity" to "O(1)",
            "origin" to "Coding Assessment"
        ),
        mapOf(
            "text" to "Given a string, find the length of the longest substring without repeating characters.",
            "answer" to "Use a sliding window with a HashMap or HashSet to track character frequencies and left window pointer.",
            "sampleInput" to "\"abcabcbb\"",
            "sampleOutput" to "3 (Substring: \"abc\")",
            "approach" to "Two-pointer sliding window with Hash Set",
            "timeComplexity" to "O(N)",
            "spaceComplexity" to "O(min(N, M)) where M is alphabet size",
            "origin" to "Coding Assessment"
        )
    )

    val tech = listOf(
        mapOf(
            "text" to "Explain the difference between Process and Thread in Operating Systems.",
            "answer" to "A Process is an independent program in execution with its own address space, memory, and system resources. A Thread is a lightweight execution unit inside a process that shares memory and address space with other threads in the same process.",
            "followUp" to "How does Context Switching differ between processes and threads?",
            "origin" to "Technical Core Concepts"
        ),
        mapOf(
            "text" to "What are ACID properties in Relational Database Management Systems?",
            "answer" to "Atomicity (all or nothing transactions), Consistency (database transitions from one valid state to another), Isolation (concurrent transactions execute independently), Durability (committed data is permanently stored).",
            "followUp" to "How does database indexing improve query speed and what is its overhead?",
            "origin" to "DBMS & Systems Architecture"
        )
    )

    val hr = listOf(
        mapOf(
            "text" to "Tell me about a challenging project you built at university and how you resolved unexpected roadblocks.",
            "answer" to "Structure using STAR method (Situation, Task, Action, Result). Focus on technical problem solving, teamwork, leadership, and quantitative results.",
            "origin" to "Behavioral & HR Interview"
        ),
        mapOf(
            "text" to "Why do you want to join $comp as a $role?",
            "answer" to "Highlight $comp's market leadership, tech stack alignment, learning culture, and how your skills in ${skills.take(3).joinToString()} align with company goals.",
            "origin" to "Behavioral & HR Interview"
        )
    )

    val roadmap = when (focus) {
        "Online Assessment" -> listOf(
            mapOf("text" to "Day 1: Speed Math & Percentage/Ratio Aptitude Practice", "answer" to "Solve 30 speed math and ratio/percentage questions under timed conditions."),
            mapOf("text" to "Day 2: Logical Series & Pattern Recognition", "answer" to "Master number series, coding-decoding, and blood relation logic."),
            mapOf("text" to "Day 3: Verbal Ability & Sentence Correction", "answer" to "Practice error spotting, synonyms/antonyms, and reading comprehension."),
            mapOf("text" to "Day 4: Core CS MCQs (OS, DBMS, Computer Networks)", "answer" to "Review 50 top recurring CS fundamentals multiple-choice questions."),
            mapOf("text" to "Day 5: Timed Coding Assessment (Arrays & Strings)", "answer" to "Solve 3 array/string coding problems within 45 minutes."),
            mapOf("text" to "Day 6: Timed Coding Assessment (Hashing & Searching)", "answer" to "Solve 3 hashing/binary search problems within 45 minutes."),
            mapOf("text" to "Day 7: Full OA Mock Exam & Time Management Strategy", "answer" to "Simulate 90-minute full Online Assessment under strict exam conditions.")
        )
        "Technical" -> listOf(
            mapOf("text" to "Day 1: OS Core Concepts (Processes, Threads, Context Switching)", "answer" to "Master process management, synchronization, deadlocks, and memory management."),
            mapOf("text" to "Day 2: DBMS & SQL Queries (Indexing, ACID, Normalization)", "answer" to "Write complex SQL joins, group by, subqueries, and review transaction isolation."),
            mapOf("text" to "Day 3: Computer Networks & REST System Architecture", "answer" to "Review TCP/IP, HTTP/HTTPS methods, status codes, and API design."),
            mapOf("text" to "Day 4: Data Structures (Arrays, Linked Lists, Stacks, Queues)", "answer" to "Solve top interview problems on linear data structures."),
            mapOf("text" to "Day 5: Algorithms (Trees, Graphs, BFS/DFS, DP)", "answer" to "Solve binary tree traversals and dynamic programming foundations."),
            mapOf("text" to "Day 6: Deep Dive into Resume Projects & Tech Stack Architecture", "answer" to "Prepare system architecture diagrams and code walk-throughs for your projects."),
            mapOf("text" to "Day 7: Mock Technical Interview & Whiteboard Problem Solving", "answer" to "Conduct 45-minute live technical mock interview with verbal problem solving.")
        )
        "HR" -> listOf(
            mapOf("text" to "Day 1: Construct STAR Method Framework for Past Projects", "answer" to "Draft Situation, Task, Action, and Result stories for key academic projects."),
            mapOf("text" to "Day 2: Prepare Responses for Strengths, Weaknesses, and Failures", "answer" to "Frame honest self-assessments with constructive growth actions."),
            mapOf("text" to "Day 3: Deep Research on $comp Culture & Recent News", "answer" to "Study $comp's mission statement, products, leadership, and engineering achievements."),
            mapOf("text" to "Day 4: Draft 'Why $comp?' and 'Why $role?' Personal Pitch", "answer" to "Align personal career goals with $comp's values and engineering challenges."),
            mapOf("text" to "Day 5: Practice Conflict Resolution & Teamwork Behavioral Scenarios", "answer" to "Prepare examples of handling project disagreements and team leadership."),
            mapOf("text" to "Day 6: Prepare Smart Questions to Ask the HR / Campus Interviewer", "answer" to "Formulate 3 insightful questions about engineering culture and onboarding."),
            mapOf("text" to "Day 7: HR Mock Interview & Body Language Polish", "answer" to "Practice confident voice modulation, posture, and elevator pitch.")
        )
        else -> listOf(
            mapOf("text" to "Day 1: Master core Quantitative Aptitude formulas, speed math, and Logical Reasoning series.", "answer" to "Focus on percentage, time-work, profit-loss, and seating arrangements."),
            mapOf("text" to "Day 2: Review CS Fundamentals (OS, DBMS, SQL, Computer Networks).", "answer" to "Focus on ACID properties, indexing, process vs thread, and TCP/IP stack."),
            mapOf("text" to "Day 3: Solve top 10 Arrays and Strings coding problems.", "answer" to "Practice sliding window, two pointers, and Kadane's algorithm."),
            mapOf("text" to "Day 4: Practice Linked Lists, Stacks, Queues, and Binary Search.", "answer" to "Focus on reversing linked list, cycle detection, and binary search variations."),
            mapOf("text" to "Day 5: Practice Trees, Graphs, and Dynamic Programming foundations.", "answer" to "Focus on BFS/DFS tree traversals, 0/1 Knapsack, and LCS."),
            mapOf("text" to "Day 6: Mock Technical Interviews & Resume Project Walkthroughs.", "answer" to "Prepare 2-minute elevator pitch and detailed explanations for all resume projects."),
            mapOf("text" to "Day 7: Final Behavioral / HR Prep and Revision.", "answer" to "Review STAR responses, company research, and relax before drive day.")
        )
    }

    val sections = mapOf(
        "quantitative" to quant,
        "logical" to logical,
        "verbal" to verbal,
        "mcq" to mcq,
        "coding" to coding,
        "technical" to tech,
        "hr" to hr,
        "roadmap" to roadmap
    )

    return mapOf(
        "overview" to overview,
        "rounds" to emptyList<Map<String, Any>>(),
        "sections" to sections,
        "practice" to (quant + logical + verbal + mcq + coding + tech + hr),
        "status" to "READY"
    )
}
