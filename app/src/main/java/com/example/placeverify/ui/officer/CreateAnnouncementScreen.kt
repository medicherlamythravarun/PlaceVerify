package com.example.placeverify.ui.officer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.DeepNavy
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun CreateAnnouncementScreen(
    onPostSuccess: () -> Unit,
    draftId: String? = null
) {
    var registryIdentifier by remember { mutableStateOf("") }
    var companyWebsite by remember { mutableStateOf("") }
    var applicationLink by remember { mutableStateOf("") }
    var hiringRounds by remember { mutableStateOf("") }
    var registryResults by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var registryMessage by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var ctc by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("") }
    var eligibility by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var skills by remember { mutableStateOf("") }
    var recruitmentDate by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var registrationLimit by remember { mutableStateOf("") }
    var saveDraft by remember { mutableStateOf(false) }
    var publishing by remember { mutableStateOf(false) }
    var loadingDraft by remember { mutableStateOf(draftId != null) }
    var draftLoadFailed by remember { mutableStateOf(false) }
    var branches by remember { mutableStateOf("") }
    var minimumCgpa by remember { mutableStateOf("") }
    var graduationYear by remember { mutableStateOf("") }
    var maxBacklogs by remember { mutableStateOf("") }
    var annualCompensation by remember { mutableStateOf("") }
    var posted by remember { mutableStateOf(false) }

    val repository = remember { PlaceVerifyRepository() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(draftId) {
        if (draftId != null) {
            try {
                val doc = repository.database().collection("placementDrives").document(draftId).get(com.google.firebase.firestore.Source.SERVER).await()
                if (!doc.exists()) throw IllegalStateException("Draft unavailable")
                val fields = doc.get("draftFields") as? Map<*, *> ?: doc.data.orEmpty()
                val criteria = doc.get("criteria") as? Map<*, *>
                fun field(name: String): String {
                    val value = fields[name] ?: criteria?.get(name)
                    return if (value is List<*>) value.joinToString(", ") else value?.toString().orEmpty()
                }
                companyName = field("companyName"); title = field("role"); location = field("location"); ctc = field("package")
                deadline = field("deadline"); eligibility = field("eligibility"); description = field("details"); skills = field("skills")
                recruitmentDate = field("recruitmentDate"); registryIdentifier = field("registryIdentifier"); companyWebsite = field("companyWebsite")
                applicationLink = field("applicationLink"); hiringRounds = field("hiringRounds"); branches = field("branches")
                minimumCgpa = field("minimumCgpa"); graduationYear = field("graduationYear"); maxBacklogs = field("maxBacklogs")
                annualCompensation = field("annualCompensationInr"); registrationLimit = field("registrationLimit"); saveDraft = true
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { draftLoadFailed = true; error = com.example.placeverify.ui.safeError(e).message }
            finally { loadingDraft = false }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Post Recruitment Drive",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold
            ),
            color = DeepNavy
        )
        Text(
            text = "Submit a placement announcement for Super Admin review",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = companyName,
            onValueChange = { companyName = it },
            label = { Text("Company Name") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Job Title / Role") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = ctc,
                onValueChange = { ctc = it },
                label = { Text("CTC (e.g. â‚¹ 20 LPA)") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Location") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )
        }

        OutlinedTextField(
            value = deadline,
            onValueChange = { deadline = it },
            label = { Text("Application Deadline") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        OutlinedTextField(
            value = eligibility,
            onValueChange = { eligibility = it },
            label = { Text("Eligibility Criteria") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Job Description") },
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Required skills") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = recruitmentDate, onValueChange = { recruitmentDate = it }, label = { Text("Recruitment date") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(registryIdentifier, { registryIdentifier = it }, label = { Text("CIN / LLPIN (optional)") }, modifier = Modifier.fillMaxWidth())
        TextButton(enabled = !publishing && (registryIdentifier.isNotBlank() || companyName.isNotBlank()), onClick = {
            coroutineScope.launch {
                publishing = true; registryMessage = ""; registryResults = emptyList()
                try {
                    val byIdentifier = registryIdentifier.isNotBlank()
                    val result = com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1").getHttpsCallable("searchCompanyRegistry").call(mapOf("mode" to if (byIdentifier) "identifier" else "name", "query" to if (byIdentifier) registryIdentifier else companyName, "expectedName" to companyName)).await().getData() as Map<*, *>
                    registryMessage = result["message"] as? String ?: ""
                    registryResults = (result["records"] as? List<*>)?.mapNotNull { row -> (row as? Map<*, *>)?.entries?.filter { it.key is String }?.associate { it.key as String to it.value } }.orEmpty()
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { registryMessage = com.example.placeverify.ui.safeError(e).message }
                finally { publishing = false }
            }
        }) { Text("Search registry") }
        if (registryMessage.isNotBlank()) Text(registryMessage)
        registryResults.forEach { record ->
            TextButton(onClick = { companyName = record["legalName"]?.toString().orEmpty(); registryIdentifier = record["identifier"]?.toString().orEmpty() }) {
                Text("Use ${record["legalName"]} (${record["identifier"]}) - ${record["registrationStatus"]}; retrieved ${record["retrievedAt"] ?: "unavailable"}")
            }
        }
        OutlinedTextField(companyWebsite, { companyWebsite = it }, label = { Text("Company website (HTTPS, optional)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(applicationLink, { applicationLink = it }, label = { Text("External application link (HTTPS, optional)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(hiringRounds, { hiringRounds = it }, label = { Text("Hiring rounds") }, modifier = Modifier.fillMaxWidth())
        Text("Structured registration criteria (all fields required for in-app registration)")
        OutlinedTextField(branches, { branches = it }, label = { Text("Eligible branches, comma separated") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(minimumCgpa, { minimumCgpa = it }, label = { Text("Minimum CGPA") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(graduationYear, { graduationYear = it }, label = { Text("Graduation year") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(maxBacklogs, { maxBacklogs = it }, label = { Text("Maximum active backlogs") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(annualCompensation, { annualCompensation = it }, label = { Text("Annual compensation in INR (optional)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(registrationLimit, { registrationLimit = it }, label = { Text("Registration limit (optional)") }, modifier = Modifier.fillMaxWidth())
        Text("Use YYYY-MM-DD for the application deadline; registration closes at the end of that date in UTC. Eligibility uses student self-reported data.", style = MaterialTheme.typography.bodySmall)
        Row { Checkbox(checked = saveDraft, onCheckedChange = { saveDraft = it }); Text("Save as draft") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                coroutineScope.launch {
                    publishing = true
                    error = null
                    try {
                        val fields = mapOf("companyName" to companyName, "role" to title, "location" to location, "package" to ctc, "deadline" to deadline, "eligibility" to eligibility, "skills" to skills, "recruitmentDate" to recruitmentDate, "details" to description, "branches" to branches, "minimumCgpa" to minimumCgpa, "graduationYear" to graduationYear, "maxBacklogs" to maxBacklogs, "annualCompensationInr" to annualCompensation, "registrationLimit" to registrationLimit, "registryIdentifier" to registryIdentifier, "companyWebsite" to companyWebsite, "applicationLink" to applicationLink, "hiringRounds" to hiringRounds)
                        if (saveDraft || draftId != null) {
                            val functions = com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1")
                            val result = functions.getHttpsCallable("savePlacementDraft").call(mapOf("driveId" to (draftId ?: ""), "fields" to fields)).await().getData() as Map<*, *>
                            if (!saveDraft) functions.getHttpsCallable("managePlacementDrive").call(mapOf("driveId" to result["driveId"], "action" to "SUBMIT")).await()
                        } else repository.publishDrive(fields + ("saveDraft" to "false"))
                        posted = true
                        onPostSuccess()
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                        error = com.example.placeverify.ui.safeError(e).message
                    } finally { publishing = false }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            enabled = !publishing && !loadingDraft && !draftLoadFailed && (saveDraft || (companyName.isNotBlank() && title.isNotBlank())),
            colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
        ) {
            Text(
                text = if (posted) "Submitted for Review âœ“" else if (saveDraft) "Save draft" else "Submit for review",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = androidx.compose.ui.graphics.Color.White
            )
        }
    }
}

