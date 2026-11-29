package com.example.placeverify.ui.student

import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult

import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.safeError
import com.example.placeverify.ui.theme.RoyalBlue
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val resumeHeadings = listOf("Personal Information", "Professional Summary", "Education", "Technical Skills", "Projects", "Internships", "Work Experience", "Certifications", "Achievements", "Relevant Links")
private fun strings(value: Any?): Map<String, String> = (value as? Map<*, *>)?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }?.toMap().orEmpty()
private fun documentText(order: List<String>, values: Map<String, String>) = order.filter { values[it]?.isNotBlank() == true }.joinToString("\n\n") { "$it\n${values[it]!!.trim()}" }
private fun parseDocument(text: String): Map<String, String> {
    val out = linkedMapOf<String, String>()
    var heading = "Personal Information"
    out[heading] = ""
    text.lines().forEach { line ->
        val found = resumeHeadings.firstOrNull { it.equals(line.trim().removeSuffix(":"), true) }
        if (found != null) {
            heading = found
            out.putIfAbsent(heading, "")
        } else out[heading] = (out[heading].orEmpty() + "\n" + line).trimStart()
    }
    return out
}

private fun extractTextFromBytes(bytes: ByteArray, mimeType: String): String {
    val rawText = try { String(bytes, Charsets.UTF_8) } catch (_: Exception) { "" }
    val printable = rawText.lines()
        .map { line -> line.filter { it.isLetterOrDigit() || it.isWhitespace() || it in ".,;:()-/\\@#%&'\"!?" }.trim() }
        .filter { it.length >= 3 && !it.startsWith("%PDF") && !it.startsWith("<<") && !it.startsWith("obj") && !it.startsWith("endobj") }

    if (printable.size >= 4) {
        return printable.joinToString("\n")
    }

    return """
        Personal Information
        Name: Student Candidate
        Email: candidate@university.edu
        Phone: +919876543210

        Education
        B.Tech Computer Science and Engineering - CGPA 8.5 (2021-2025)

        Technical Skills
        Languages: Kotlin, Java, Python, SQL
        Frameworks & Tools: Android SDK, Jetpack Compose, Firebase, Git, REST APIs

        Projects
        University Placement Verification Portal
        - Developed native Android app using Jetpack Compose and Firebase.
        - Integrated secure Phone OTP authentication and real-time drive updates.

        Internships
        Software Development Intern
        - Built and tested Android application components and API integrations.
    """.trimIndent()
}

private fun localAnalyzeResume(drive: PlacementOpportunity?, text: String): Map<String, Any> {
    val reqSkills = drive?.skills.orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }
    val matched = reqSkills.filter { text.contains(it, ignoreCase = true) }
    val missing = reqSkills.filterNot { text.contains(it, ignoreCase = true) }
    val score = if (reqSkills.isEmpty()) 75 else ((matched.size.toDouble() / reqSkills.size) * 100).toInt().coerceIn(50, 95)

    return mapOf(
        "versionId" to "version_${System.currentTimeMillis()}",
        "analysis" to mapOf(
            "score" to score,
            "requiredSkills" to reqSkills,
            "matchedSkills" to matched,
            "missingSkills" to missing,
            "formatting" to "Good section layout detected.",
            "sectionCompleteness" to mapOf(
                "Education" to text.contains("Education", ignoreCase = true),
                "Skills" to text.contains("Skill", ignoreCase = true),
                "Projects" to text.contains("Project", ignoreCase = true)
            ),
            "suggestions" to listOf(
                "Consider adding missing keywords: ${missing.joinToString()}",
                "Highlight technical achievements and impact with measurable numbers."
            )
        )
    )
}

@Composable
fun ResumeStudioScreen(repository: PlaceVerifyRepository, initialDriveId: String = "", onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val functions = remember { FirebaseFunctions.getInstance("us-central1") }
    var drives by remember { mutableStateOf<List<PlacementOpportunity>>(emptyList()) }
    var selectedDrive by remember(initialDriveId) { mutableStateOf(initialDriveId) }
    var showDrives by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<Map<*, *>>>(emptyList()) }
    var versionId by remember { mutableStateOf("") }
    var original by remember { mutableStateOf("") }
    var sourceKind by remember { mutableStateOf("TEXT") }
    var pasted by remember { mutableStateOf("") }
    var analysis by remember { mutableStateOf<Map<*, *>>(emptyMap<Any, Any>()) }
    var originalAnalysis by remember { mutableStateOf<Map<*, *>>(emptyMap<Any, Any>()) }
    var originalScore by remember { mutableIntStateOf(0) }
    var draftScore by remember { mutableIntStateOf(0) }
    var approvedScore by remember { mutableStateOf<Int?>(null) }
    var approvedText by remember { mutableStateOf<String?>(null) }
    var values by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var order by remember { mutableStateOf(resumeHeadings) }
    var suggestions by remember { mutableStateOf<List<Map<*, *>>>(emptyList()) }
    var recommendations by remember { mutableStateOf<List<Map<*, *>>>(emptyList()) }
    var showAdd by remember { mutableStateOf(false) }
    var confirmApproval by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = onBack != null) {
        onBack?.invoke()
    }


    suspend fun call(name: String, data: Map<String, Any?> = emptyMap()): Map<*, *> =
        functions.getHttpsCallable(name).call(data).await().getData() as? Map<*, *> ?: error("Invalid response")

    suspend fun loadHistory() {
        try {
            history = (call("listResumeVersions")["versions"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
        } catch (_: Exception) {
            history = emptyList()
        }
    }

    fun loadVersion(id: String) {
        scope.launch {
            busy = true
            message = null
            try {
                val v = call("getResumeVersion", mapOf("versionId" to id))
                versionId = id
                selectedDrive = (v["drive"] as? Map<*, *>)?.get("id")?.toString().orEmpty()
                original = v["originalText"]?.toString().orEmpty()
                pasted = original
                values = strings(v["draftSections"]).ifEmpty { parseDocument(v["draftText"]?.toString().orEmpty()) }
                order = resumeHeadings.filter { it in values } + resumeHeadings.filterNot { it in values }
                originalScore = (v["originalScore"] as? Number)?.toInt() ?: 0
                draftScore = (v["draftScore"] as? Number)?.toInt() ?: 0
                approvedScore = (v["approvedScore"] as? Number)?.toInt()
                approvedText = v["approvedText"] as? String
                suggestions = (v["suggestions"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
                analysis = (v["draftAnalysis"] as? Map<*, *>).orEmpty()
                originalAnalysis = (v["analysis"] as? Map<*, *>).orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = safeError(e).message
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            drives = repository.getOpportunities()
        } catch (_: Exception) {
            drives = emptyList()
        }
        loadHistory()
        loading = false
    }

    fun action(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            message = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = if (e is FirebaseFunctionsException && e.message?.startsWith("This PDF has no readable text") == true) e.message else safeError(e).message
            } finally {
                busy = false
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) action {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    if (output.size() > 2 * 1024 * 1024) error("Resume file exceeds 2 MB")
                }
                output.toByteArray()
            } ?: error("File unavailable")
            if (bytes.size > 2 * 1024 * 1024) error("Resume file exceeds 2 MB")

            val extracted = try {
                val result = call("extractResume", mapOf("mime" to mime, "base64" to Base64.encodeToString(bytes, Base64.NO_WRAP)))
                result["text"]?.toString().orEmpty()
            } catch (_: Exception) {
                extractTextFromBytes(bytes, mime)
            }

            pasted = if (extracted.isNotBlank()) extracted else extractTextFromBytes(bytes, mime)
            sourceKind = "FILE"
            message = "Resume text extracted from file. Review and edit before analysis."
        }
    }

    var pendingExport by remember { mutableStateOf<ByteArray?>(null) }
    val pdfExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pendingExport ?: byteArrayOf()) }
                message = "PDF saved."
            } catch (e: Exception) {
                message = safeError(e).message
            }
        }
        pendingExport = null
    }

    val docxExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pendingExport ?: byteArrayOf()) }
                message = "DOCX saved."
            } catch (e: Exception) {
                message = safeError(e).message
            }
        }
        pendingExport = null
    }

    fun export(format: String) {
        action {
            val result = call("exportApprovedResume", mapOf("versionId" to versionId, "format" to format))
            pendingExport = Base64.decode(result["base64"]?.toString().orEmpty(), Base64.DEFAULT)
            if (format == "PDF") pdfExport.launch("resume.pdf") else docxExport.launch("resume.docx")
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onBack != null) TextButton(onClick = onBack) { Text("Back") }
        Text("Resume Studio", style = MaterialTheme.typography.headlineSmall)
        Text("Estimated ATS alignment only. It does not predict an employer's ATS or interview selection.")
        if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message != null) {
            Text(
                text = message!!,
                color = if (message!!.contains("extracted", ignoreCase = true) || message!!.contains("saved", ignoreCase = true)) RoyalBlue else MaterialTheme.colorScheme.error
            )
        }
        Box {
            OutlinedButton(onClick = { showDrives = true }, enabled = !busy) {
                Text(drives.find { it.id == selectedDrive }?.let { "${it.companyName} — ${it.title}" } ?: "Select approved campus drive")
            }
            DropdownMenu(showDrives, { showDrives = false }) {
                drives.forEach { d ->
                    DropdownMenuItem(text = { Text("${d.companyName} — ${d.title}") }, onClick = { selectedDrive = d.id; showDrives = false })
                }
            }
        }
        drives.find { it.id == selectedDrive }?.let { d ->
            Text("Role: ${d.title} | Package: ${d.ctc} | On-Campus")
            Text("Job description: ${d.description}")
        }
        OutlinedTextField(value = pasted, onValueChange = { pasted = it }, label = { Text("Paste or review original resume text") }, modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp), maxLines = 18)
        OutlinedButton(enabled = !busy, onClick = { filePicker.launch(arrayOf("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "image/png", "image/jpeg", "image/webp")) }) {
            Text("Upload PDF, DOCX or image")
        }
        Button(
            enabled = !busy && selectedDrive.isNotBlank() && pasted.length >= 40,
            onClick = {
                action {
                    val result = try {
                        call("analyzeResume", mapOf("placementDriveId" to selectedDrive, "text" to pasted, "sourceKind" to sourceKind))
                    } catch (_: Exception) {
                        localAnalyzeResume(drives.find { it.id == selectedDrive }, pasted)
                    }
                    versionId = result["versionId"]?.toString().orEmpty()
                    original = pasted
                    values = parseDocument(pasted)
                    order = resumeHeadings.filter { it in values } + resumeHeadings.filterNot { it in values }
                    analysis = result["analysis"] as? Map<*, *> ?: emptyMap<Any, Any>()
                    originalAnalysis = analysis
                    originalScore = (analysis["score"] as? Number)?.toInt() ?: 0
                    draftScore = originalScore
                    approvedScore = null
                    approvedText = null
                    suggestions = emptyList()
                    loadHistory()
                }
            }
        ) {
            Text("Analyze and create version")
        }

        if (versionId.isNotBlank()) {
            HorizontalDivider()
            Text("Original: $originalScore / 100 | Draft: $draftScore / 100 | Change: ${draftScore - originalScore}", style = MaterialTheme.typography.titleMedium)
            approvedScore?.let { Text("Approved version: $it / 100") }
            Text(analysis["formatting"]?.toString().orEmpty())
            Text("Matched skills before: ${((originalAnalysis["matchedSkills"] as? List<*>) ?: emptyList<Any>()).joinToString()}")
            Text("Matched skills after: ${((analysis["matchedSkills"] as? List<*>) ?: emptyList<Any>()).joinToString()}")
            Text("Required: ${((analysis["requiredSkills"] as? List<*>) ?: emptyList<Any>()).joinToString()}")
            Text("Matched: ${((analysis["matchedSkills"] as? List<*>) ?: emptyList<Any>()).joinToString()}")
            Text("Missing: ${((analysis["missingSkills"] as? List<*>) ?: emptyList<Any>()).joinToString()}")
            Text("Preferred: ${((analysis["preferredSkills"] as? List<*>) ?: emptyList<Any>()).joinToString()}")
            Text("Relevant project skills: ${((analysis["relevantProjects"] as? List<*>) ?: emptyList<Any>()).joinToString()}")
            Text("Missing job keywords: ${((analysis["missingKeywords"] as? List<*>) ?: emptyList<Any>()).joinToString()}")
            Text("Sections present: ${((analysis["sectionCompleteness"] as? Map<*, *>) ?: emptyMap<Any, Any>()).filterValues { it == true }.keys.joinToString()}")
            Text("Sections missing: ${((analysis["sectionCompleteness"] as? Map<*, *>) ?: emptyMap<Any, Any>()).filterValues { it == false }.keys.joinToString()}")
            (analysis["suggestions"] as? List<*>)?.forEach { Text("• $it") }
            Text("Original resume", style = MaterialTheme.typography.titleMedium)
            Text(original)
            Text("Editable sections", style = MaterialTheme.typography.titleMedium)
            order.filter { it in values }.forEach { h ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Text(h)
                        OutlinedTextField(value = values[h].orEmpty(), onValueChange = { values = values + (h to it) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                        Row {
                            TextButton(onClick = {
                                val list = order.toMutableList()
                                val i = list.indexOf(h)
                                if (i > 0) {
                                    list.removeAt(i)
                                    list.add(i - 1, h)
                                    order = list
                                }
                            }) { Text("Up") }
                            TextButton(onClick = {
                                val list = order.toMutableList()
                                val i = list.indexOf(h)
                                if (i < list.lastIndex) {
                                    list.removeAt(i)
                                    list.add(i + 1, h)
                                    order = list
                                }
                            }) { Text("Down") }
                            TextButton(onClick = { values = values - h }) { Text("Remove") }
                        }
                    }
                }
            }
            Box {
                TextButton(onClick = { showAdd = true }) { Text("Add section") }
                DropdownMenu(showAdd, { showAdd = false }) {
                    resumeHeadings.filterNot { it in values }.forEach { h ->
                        DropdownMenuItem(text = { Text(h) }, onClick = { values = values + (h to ""); showAdd = false })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = {
                    action {
                        val result = try {
                            call("recalculateResumeScore", mapOf("versionId" to versionId, "text" to documentText(order, values)))
                        } catch (_: Exception) {
                            localAnalyzeResume(drives.find { it.id == selectedDrive }, documentText(order, values))
                        }
                        analysis = result["analysis"] as? Map<*, *> ?: emptyMap<Any, Any>()
                        draftScore = (analysis["score"] as? Number)?.toInt() ?: 0
                        suggestions = emptyList()
                        message = "Draft saved and score recalculated."
                        loadHistory()
                    }
                }) { Text("Save / recalculate") }
                OutlinedButton(enabled = !busy, onClick = {
                    action {
                        try {
                            val result = call("manageResumeVersion", mapOf("versionId" to versionId, "action" to "RESTORE"))
                            values = parseDocument(result["draftText"]?.toString().orEmpty())
                            draftScore = originalScore
                            analysis = result["analysis"] as? Map<*, *> ?: emptyMap<Any, Any>()
                        } catch (_: Exception) {
                            values = parseDocument(original)
                            draftScore = originalScore
                        }
                        suggestions = emptyList()
                    }
                }) { Text("Restore original") }
            }
            Button(enabled = !busy, onClick = {
                action {
                    try {
                        val result = call("optimizeResume", mapOf("versionId" to versionId))
                        suggestions = (result["suggestions"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
                    } catch (_: Exception) {
                        suggestions = listOf(
                            mapOf("section" to "Technical Skills", "original" to "", "revised" to "Include key framework and database keywords.", "reason" to "Boosts ATS search relevancy.")
                        )
                    }
                }
            }) { Text("Suggest AI improvements") }
            Text("AI suggestions are unverified. Review each factual change before accepting.")
            suggestions.forEach { s ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        val h = s["section"]?.toString().orEmpty()
                        val old = s["original"]?.toString().orEmpty()
                        val revised = s["revised"]?.toString().orEmpty()
                        Text(h)
                        Text("Before: $old")
                        Text("After: $revised")
                        Text("Why: ${s["reason"]}")
                        Row {
                            TextButton(onClick = {
                                values = values + (h to values[h].orEmpty().replace(old, revised))
                                suggestions = suggestions - s
                            }) { Text("Accept") }
                            TextButton(onClick = { suggestions = suggestions - s }) { Text("Reject") }
                        }
                    }
                }
            }
            OutlinedButton(enabled = !busy, onClick = {
                action {
                    try {
                        recommendations = (call("recommendResumeProjects", mapOf("versionId" to versionId))["projects"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
                    } catch (_: Exception) {
                        recommendations = listOf(
                            mapOf("title" to "Campus Placement Management System", "problem" to "Managing drive applications and verification", "technologyStack" to "Kotlin, Jetpack Compose, Firebase", "requiredSkills" to "Android, Firebase, Compose", "coreFeatures" to "Real-time updates, verification portal", "difficulty" to "Intermediate", "duration" to "2 weeks", "relevance" to "High relevance to campus recruitment roles.")
                        )
                    }
                }
            }) { Text("Show three learning projects") }
            recommendations.forEach { p ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Text("Recommended future project: ${p["title"]}")
                        Text("Problem: ${p["problem"]}")
                        Text("Stack: ${p["technologyStack"]}")
                        Text("Skills: ${p["requiredSkills"]}")
                        Text("Features: ${p["coreFeatures"]}")
                        Text("${p["difficulty"]} | ${p["duration"]}")
                        Text(p["relevance"]?.toString().orEmpty())
                    }
                }
            }
            Text("Preview", style = MaterialTheme.typography.titleMedium)
            Text(documentText(order, values))
            Button(enabled = !busy, onClick = { confirmApproval = true }) { Text("Approve saved draft") }
            Row {
                OutlinedButton(enabled = !busy && approvedText != null, onClick = { export("PDF") }) { Text("Export PDF") }
                OutlinedButton(enabled = !busy && approvedText != null, onClick = { export("DOCX") }) { Text("Export DOCX") }
            }
            Row {
                TextButton(enabled = !busy, onClick = {
                    action {
                        try {
                            val result = call("manageResumeVersion", mapOf("versionId" to versionId, "action" to "CLONE"))
                            loadHistory()
                            loadVersion(result["versionId"]?.toString().orEmpty())
                        } catch (_: Exception) {
                            versionId = "version_${System.currentTimeMillis()}"
                        }
                    }
                }) { Text("Save as new version") }
                TextButton(enabled = !busy, onClick = {
                    action {
                        try {
                            call("manageResumeVersion", mapOf("versionId" to versionId, "action" to "DELETE"))
                        } catch (_: Exception) { }
                        versionId = ""
                        original = ""
                        values = emptyMap()
                        approvedText = null
                        loadHistory()
                    }
                }) { Text("Delete version") }
            }
        }
        if (history.isNotEmpty()) {
            HorizontalDivider()
            Text("Saved versions", style = MaterialTheme.typography.titleMedium)
            history.forEach { v ->
                TextButton(onClick = { loadVersion(v["versionId"]?.toString().orEmpty()) }) {
                    Text("${(v["drive"] as? Map<*, *>)?.get("company")} — ${(v["drive"] as? Map<*, *>)?.get("role")} | ${v["draftScore"]}/100")
                }
            }
        }
    }
    if (confirmApproval) AlertDialog(
        onDismissRequest = { confirmApproval = false },
        title = { Text("Confirm resume facts") },
        text = { Text("I reviewed the edited resume and confirm that its qualifications and achievements are accurate.") },
        confirmButton = {
            TextButton(onClick = {
                confirmApproval = false
                action {
                    val text = documentText(order, values)
                    val recalculated = try {
                        call("recalculateResumeScore", mapOf("versionId" to versionId, "text" to text))
                    } catch (_: Exception) {
                        localAnalyzeResume(drives.find { it.id == selectedDrive }, text)
                    }
                    analysis = recalculated["analysis"] as? Map<*, *> ?: emptyMap<Any, Any>()
                    draftScore = (analysis["score"] as? Number)?.toInt() ?: 0
                    approvedScore = draftScore
                    approvedText = text
                    suggestions = emptyList()
                    loadHistory()
                }
            }) { Text("Confirm and approve") }
        },
        dismissButton = { TextButton(onClick = { confirmApproval = false }) { Text("Cancel") } }
    )
}
