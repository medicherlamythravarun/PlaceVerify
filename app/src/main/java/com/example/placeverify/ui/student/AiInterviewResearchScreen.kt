package com.example.placeverify.ui.student

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.safeError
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
    var driveDate by remember { mutableStateOf("") }
    var focus by remember { mutableStateOf("All") }
    var report by remember { mutableStateOf<Map<*, *>?>(null) }
    var reportId by remember { mutableStateOf("") }
    var bookmarks by remember { mutableStateOf<List<Pair<String, Map<String, Any>>>>(emptyList()) }
    var bookmarkRevision by remember { mutableIntStateOf(0) }
    var history by remember { mutableStateOf<List<Pair<String, Map<String, Any>>>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope(); val uri=LocalUriHandler.current; val clipboard=LocalClipboardManager.current
    val uid=FirebaseAuth.getInstance().currentUser?.uid
    val reports=remember(uid) { uid?.let { repository.database().collection("users").document(it).collection("interviewReports") } }
    fun loadHistory() { scope.launch { try { history=reports?.whereEqualTo("collegeId",repository.collegeId())?.limit(50)?.get(Source.SERVER)?.await()?.documents?.mapNotNull { d -> d.data?.let { d.id to it } }.orEmpty() } catch(e: CancellationException) { throw e } catch(e: Exception) { error=safeError(e).message } } }
    LaunchedEffect(uid) { loadHistory(); try { drives=repository.getOpportunities().filter { it.approvalStatus == "APPROVED" && it.isVerified } } catch(e: CancellationException) { throw e } catch(e: Exception) { error=safeError(e).message } finally { loadingDrives=false } }
    LaunchedEffect(selectedId) { driveDate=""; if(selectedId.isNotBlank()) try { val d=repository.database().collection("placementDrives").document(selectedId).get(Source.SERVER).await(); driveDate=d.getString("recruitmentDate").orEmpty() } catch(e: CancellationException) { throw e } catch(e: Exception) { error=safeError(e).message } }
    LaunchedEffect(reportId, bookmarkRevision) {
        if (reportId.isBlank()) { bookmarks=emptyList(); return@LaunchedEffect }
        try { bookmarks=reports?.document(reportId)?.collection("bookmarks")?.get(Source.SERVER)?.await()?.documents?.mapNotNull { d -> d.data?.let { d.id to it } }.orEmpty() }
        catch(e: CancellationException) { throw e } catch(e: Exception) { error=safeError(e).message }
    }
    fun generate(refresh: Boolean) { scope.launch {
        busy=true; error=null
        try {
            val input=mapOf("placementDriveId" to selectedId,"focus" to focus,"refresh" to refresh)
            val callable=FirebaseFunctions.getInstance("us-central1").getHttpsCallable("generateInterviewResearch")
            callable.setTimeout(180,TimeUnit.SECONDS)
            val response=callable.call(input).await().getData() as Map<*, *>
            reportId=response["reportId"]?.toString().orEmpty(); report=response["report"] as? Map<*, *>; loadHistory()
        } catch(e: CancellationException) { throw e } catch(e: Exception) { error=safeError(e).message } finally { busy=false }
    } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("AI interview preparation",style=MaterialTheme.typography.headlineSmall)
        Text("Public reports are unverified. Practice questions are generated and are not claims about actual interviews.")
        Text("Choose an approved campus placement drive",style=MaterialTheme.typography.titleMedium)
        if(loadingDrives) CircularProgressIndicator() else if(drives.isEmpty()) Text("No published campus placement drives are available.") else {
            OutlinedTextField(driveQuery,{driveQuery=it},label={Text("Search published companies or roles")},modifier=Modifier.fillMaxWidth())
            drives.filter { it.companyName.contains(driveQuery,true) || it.title.contains(driveQuery,true) }.forEach { drive ->
                Row(Modifier.fillMaxWidth()) { RadioButton(selected=selectedId==drive.id,onClick={selectedId=drive.id}); Column { Text("${drive.companyName} ? ${drive.title}"); Text("Package: ${drive.ctc.ifBlank { "Unavailable" }} | Deadline: ${drive.deadline.ifBlank { "Unavailable" }}",style=MaterialTheme.typography.bodySmall) } }
            }
            drives.find { it.id==selectedId }?.let { drive -> Text("On-Campus | Registry: ${drive.registryIdentifier.ifBlank { "Unavailable" }} | Drive date: ${driveDate.ifBlank { "Unavailable" }}"); Text("Job description: ${drive.description.ifBlank { "Unavailable" }}") }
        }
        Text("Preparation focus"); Row { listOf("All","Online Assessment","Technical","HR").forEach { FilterChip(focus==it,{focus=it},label={Text(it,style=MaterialTheme.typography.labelSmall)},modifier=Modifier.padding(end=3.dp)) } }
        Button(enabled=!busy && drives.any { it.id==selectedId },onClick={generate(false)}) { Text("Generate interview preparation") }
        if (busy) { CircularProgressIndicator(); Text("Researching public sources and preparing practice questions…") }
        error?.let { Text(it,color=MaterialTheme.colorScheme.error); TextButton(enabled=!busy,onClick={generate(false)}) { Text("Retry") } }
        report?.let { current ->
            TextButton(enabled=!busy && drives.any { it.id==selectedId },onClick={generate(true)}) { Text("Refresh research") }
            val overview=current["overview"] as? Map<*, *>
            if(overview!=null) { Text("Company and role overview",style=MaterialTheme.typography.titleLarge); Text("${overview["company"]} ? ${overview["role"]} | On-Campus"); Text("Package: ${overview["package"] ?: "Unavailable"}"); Text("Job description: ${overview["description"] ?: "Unavailable"}"); Text("Suggested skills: ${(overview["skills"] as? List<*>)?.joinToString() ?: "Unavailable"} (AI-generated)") }
            Text("Campus selection rounds",style=MaterialTheme.typography.titleLarge)
            if((current["rounds"] as? List<*>)?.isNotEmpty() != true) Text("Supported campus selection rounds are unavailable; processes vary by campus and year.") else Text("Source-backed campus rounds are listed in the reports below; processes vary by campus and year.")
            Text("Previous campus interview experiences and reported questions",style=MaterialTheme.typography.titleLarge)
            val sourced=(current["sourced"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
            if(sourced.none { it["category"]=="Candidate experience" }) Text("No reliable on-campus interview experiences were found for this company and role.")
            val practice=(current["practice"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
            fun bookmark(item: Map<*, *>) { scope.launch { try {
                val text=item["text"]?.toString().orEmpty(); val hash=MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
                reports?.document(reportId)?.collection("bookmarks")?.document(hash)?.set(mapOf("text" to text,"answer" to item["answer"]?.toString().orEmpty(),"origin" to item["origin"]?.toString().orEmpty(),"updatedAt" to FieldValue.serverTimestamp()))?.await(); bookmarkRevision++
            } catch(e: CancellationException) {throw e} catch(e: Exception) {error=safeError(e).message} } }
            @Composable fun Item(item: Map<*, *>) {
                var expanded by remember { mutableStateOf(false) }; val text=item["text"]?.toString().orEmpty(); val answer=item["answer"]?.toString().orEmpty(); val link=item["sourceUrl"]?.toString().orEmpty()
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                    Text(item["origin"]?.toString().orEmpty(),style=MaterialTheme.typography.labelMedium); Text(item["category"]?.toString().orEmpty()); Text(text)
                    if(answer.isNotBlank()) { TextButton(onClick={expanded=!expanded}) {Text(if(expanded) "Hide answer" else "Show answer")}; if(expanded) { Text(answer); listOf("followUp" to "Follow-up", "sampleInput" to "Sample input", "sampleOutput" to "Sample output", "approach" to "Approach", "timeComplexity" to "Time complexity", "spaceComplexity" to "Space complexity").forEach { (key,label) -> item[key]?.toString()?.takeIf { it.isNotBlank() }?.let { Text("$label: $it") } } } }
                    if(link.startsWith("https://") || link.startsWith("http://")) TextButton(onClick={runCatching { uri.openUri(link) }}) { Text("Open source: ${item["sourceTitle"] ?: "Public source"}") }
                    Row { TextButton(onClick={clipboard.setText(AnnotatedString("$text\n$answer"))}) {Text("Copy")}; TextButton(onClick={bookmark(item)}) {Text("Bookmark")} }
                } }
            }
            sourced.forEach { Item(it) }
            Text("Saved questions",style=MaterialTheme.typography.titleLarge)
            if(bookmarks.isEmpty()) Text("No bookmarked questions in this report.") else bookmarks.forEach { (id,item) ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text(item["origin"]?.toString().orEmpty()); Text(item["text"]?.toString().orEmpty()); TextButton(onClick={ scope.launch { try { reports?.document(reportId)?.collection("bookmarks")?.document(id)?.delete()?.await(); bookmarkRevision++ } catch(e: CancellationException) { throw e } catch(e: Exception) { error=safeError(e).message } } }) { Text("Remove bookmark") } } }
            }
            Text("Recent campus interview questions",style=MaterialTheme.typography.titleLarge)
            val recent=(current["recentQuestions"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
            if(recent.isEmpty()) Text("No dated campus questions are available in this report.") else recent.forEach { item -> Text("Reported ${item["date"]}: ${item["text"]}"); val url=item["sourceUrl"]?.toString().orEmpty(); if(url.startsWith("https://") || url.startsWith("http://")) TextButton(onClick={runCatching { uri.openUri(url) }}) {Text("Open source")} }
            val sections=current["sections"] as? Map<*, *>
            if(sections==null) { Text("AI-generated practice (legacy report)",style=MaterialTheme.typography.titleLarge); if(practice.isEmpty()) Text("Practice questions unavailable.") else practice.forEach { Item(it) } }
            else listOf("quantitative" to "Quantitative aptitude", "logical" to "Logical reasoning", "verbal" to "Verbal ability", "mcq" to "Programming MCQs", "coding" to "Coding questions", "technical" to "Technical interviews", "hr" to "HR interviews", "roadmap" to "Seven-day preparation roadmap").forEach { (key,title) ->
                Text(title,style=MaterialTheme.typography.titleLarge); val rows=(sections[key] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty(); if(rows.isEmpty()) Text("AI-generated material unavailable.") else rows.forEach { Item(it) }
            }
        }
        Text("Saved preparation history",style=MaterialTheme.typography.titleLarge)
        if(history.isEmpty()) Text("No saved reports available.")
        history.filter { it.second["status"]=="READY" }.forEach { (id,data) ->
            val input=data["input"] as? Map<*, *>
            TextButton(onClick={reportId=id; report=data; selectedId=input?.get("placementDriveId")?.toString().orEmpty(); focus=input?.get("focus")?.toString() ?: "All"}) {Text("${input?.get("company")} — ${input?.get("role")}")}
        }
    }
}
