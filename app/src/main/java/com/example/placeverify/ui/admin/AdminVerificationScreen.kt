package com.example.placeverify.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.VerificationRequest
import com.example.placeverify.data.repository.PlaceVerifyRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.theme.SuccessGreen
import com.google.firebase.functions.FirebaseFunctions

@Composable
fun AdminVerificationScreen(
    requests: List<VerificationRequest>,
    onReviewed: () -> Unit = {}
) {
    val repository = remember { PlaceVerifyRepository() }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf(mapOf<String, String>()) }
    var notes by remember { mutableStateOf(mapOf<String, String>()) }
    var reviewed by remember { mutableStateOf(setOf<String>()) }
    var pending by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    if (showHistory) { AdminVerificationHistoryScreen { showHistory=false }; return }
    val requestList = requests.filterNot { it.id in reviewed }.filter { query.isBlank() || it.companyName.contains(query,true) || it.title.contains(query,true) }
    fun review(id: String, approved: Boolean) {
        scope.launch {
            pending = id
            error = null
            try {
                repository.reviewDrive(id, approved, notes[id].orEmpty())
                reviewed = reviewed + id
                onReviewed()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message }
            finally { pending = null }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Verification Queue",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold
            ),
            color = DeepNavy
        )
        Text(
            text = "Review and approve campus recruitment announcements",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick={showHistory=true}) { Text("Company verification history") }

        OutlinedTextField(query,{query=it},label={Text("Search company or role")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(modifier = Modifier.height(16.dp))

        if (requestList.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                Text(
                    text = "No pending verification requests.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(requestList) { req ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = req.companyName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = DeepNavy
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SuccessGreen.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = "Awaiting administrative review",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = SuccessGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = req.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Submitted by: ${req.submittedBy}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            TextButton(enabled=pending==null,onClick={scope.launch {
                                pending=req.id; error=null
                                try {
                                    val data=com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1").getHttpsCallable("getPlacementCompanyEvidence").call(mapOf("driveId" to req.id)).await().getData() as Map<*, *>
                                    val submission=data["submission"] as? Map<*, *>; val latest=data["latest"] as? Map<*, *>; val history=(data["history"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
                                    evidence=evidence + (req.id to ("Submission: ${submission?.get("legalName") ?: "Unavailable"}; status ${submission?.get("registrationStatus") ?: "Unavailable"}; retrieved ${submission?.get("retrievedAt") ?: "Unavailable"}. Latest: ${latest?.get("registrationStatus") ?: "Unavailable"}; dataset date ${latest?.get("resourceUpdatedAt") ?: "Unavailable"}; ${data["state"]}. Source: data.gov.in MCA.\n" + history.joinToString("\n") { "${it["retrievedAt"]}: ${it["registrationStatus"]}" }))
                                } catch(e: kotlinx.coroutines.CancellationException) { throw e } catch(e: Exception) { error=com.example.placeverify.ui.safeError(e).message } finally { pending=null }
                            }}) { Text("Review company evidence and history") }
                            evidence[req.id]?.let { Text(it) }
                            Text("Administrative review does not verify the recruiter or offer.",style=MaterialTheme.typography.bodySmall)
                            OutlinedTextField(
                                value = notes[req.id].orEmpty(),
                                onValueChange = { notes = notes + (req.id to it) },
                                label = { Text("Supporting evidence or rejection reason") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = { review(req.id, false) }, enabled = pending == null && notes[req.id].orEmpty().isNotBlank(), modifier = Modifier.weight(1f)) { Text("Reject") }
                                Button(onClick = { review(req.id, true) }, enabled = pending == null && notes[req.id].orEmpty().isNotBlank(), modifier = Modifier.weight(1f)) { Text("Approve") }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ReviewHistoryRow(val driveId:String,val company:String,val role:String,val status:String,val evidence:String,val reason:String,val reviewedAt:String)

@Composable
private fun AdminVerificationHistoryScreen(onBack:()->Unit) {
    val scope=rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<ReviewHistoryRow>>(emptyList()) }
    var cursor by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var associated by remember { mutableStateOf("") }
    fun load(next:String="") { if(loading)return;scope.launch {
        loading=true;error=null
        try {
            val response=FirebaseFunctions.getInstance("us-central1").getHttpsCallable("listCollegeVerificationHistory").call(mapOf("cursor" to next)).await().getData() as Map<*,*>
            val page=(response["reviews"] as? List<*>)?.mapNotNull { it as? Map<*,*> }?.map { d ->
                fun get(key:String)=d[key]?.toString().orEmpty()
                ReviewHistoryRow(get("driveId"),get("companyName"),get("role"),get("status"),get("evidence"),get("rejectionReason"),get("reviewedAt"))
            }.orEmpty()
            rows=if(next.isBlank())page else rows+page
            cursor=response["nextCursor"]?.toString().orEmpty()
        } catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(e:Exception){error=com.example.placeverify.ui.safeError(e).message}
        finally{loading=false}
    } }
    LaunchedEffect(Unit){load()}
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TextButton(onClick=onBack){Text("Back to review queue")}
        Text("Company verification history",style=MaterialTheme.typography.titleLarge)
        error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
        if(loading) com.example.placeverify.ui.components.PVSquareLoader(message = "Loading verification history...")
        TextButton(enabled=!loading,onClick={load()}){Text("Refresh")}
        if(!loading && error==null && rows.isEmpty())Text("No reviewed drives in this college.")
        associated.takeIf{it.isNotBlank()}?.let{Text(it)}
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(rows,key={it.driveId}) { row -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                Text("${row.company} — ${row.role}",style=MaterialTheme.typography.titleMedium)
                Text("${row.status} · ${row.reviewedAt.ifBlank { "Not reviewed" }}")
                if(row.evidence.isNotBlank())Text("Evidence: ${row.evidence}")
                if(row.reason.isNotBlank())Text("Rejection reason: ${row.reason}")
                TextButton(onClick={scope.launch {
                    try {val response=FirebaseFunctions.getInstance("us-central1").getHttpsCallable("listAssociatedCompanyDrives").call(mapOf("driveId" to row.driveId)).await().getData() as Map<*,*>
                        val drives=(response["drives"] as? List<*>)?.mapNotNull{it as? Map<*,*>}.orEmpty()
                        associated=if(drives.isEmpty())"No associated drives." else drives.joinToString("\n") { "${it["role"]}: ${it["status"]}" }
                    }catch(e:Exception){associated=com.example.placeverify.ui.safeError(e).message}
                }}){Text("Associated drives")}
            } } }
            if(cursor.isNotBlank()) item {TextButton(enabled=!loading,onClick={load(cursor)}){Text("Load more")}}
        }
    }
}
