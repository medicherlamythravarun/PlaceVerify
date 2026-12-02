package com.example.placeverify.ui.officer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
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

    var showDeadlineDatePicker by remember { mutableStateOf(false) }
    var showRecruitmentDatePicker by remember { mutableStateOf(false) }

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

    if (showDeadlineDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDeadlineDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                            sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                            deadline = sdf.format(java.util.Date(millis))
                        }
                        showDeadlineDatePicker = false
                    }
                ) {
                    Text("OK", fontWeight = FontWeight.Bold, color = DeepNavy)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeadlineDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showRecruitmentDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showRecruitmentDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                            sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                            recruitmentDate = sdf.format(java.util.Date(millis))
                        }
                        showRecruitmentDatePicker = false
                    }
                ) {
                    Text("OK", fontWeight = FontWeight.Bold, color = DeepNavy)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecruitmentDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteBg)
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Screen Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DeepNavy),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Text(
                    text = if (draftId != null) "Edit Placement Drive" else "Post Recruitment Drive",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite
                )
                Text(
                    text = "Fill mandatory information first to post a drive for review",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite.copy(alpha = 0.8f)
                )
            }
        }

        // Section 1: MANDATORY INFORMATION FIRST (* Required)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "1. Mandatory Information",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepNavy
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SoftRoseBg
                    ) {
                        Text(
                            text = "* All fields required",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ErrorRed
                        )
                    }
                }

                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("Company Name *") },
                    leadingIcon = { Icon(Icons.Default.Business, contentDescription = null, tint = RoyalBlue) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    isError = error != null && companyName.isBlank() && !saveDraft
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Job Title / Role *") },
                    leadingIcon = { Icon(Icons.Default.Work, contentDescription = null, tint = RoyalBlue) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    isError = error != null && title.isBlank() && !saveDraft
                )

                // Mandatory Application Deadline / Last Date (with Calendar Picker)
                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it },
                    label = { Text("Registration Last Date (Deadline) *") },
                    placeholder = { Text("YYYY-MM-DD") },
                    leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null, tint = RoyalBlue) },
                    trailingIcon = {
                        IconButton(onClick = { showDeadlineDatePicker = true }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "Select Deadline Date", tint = RoyalBlue)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    isError = error != null && deadline.isBlank() && !saveDraft
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = ctc,
                        onValueChange = { ctc = it },
                        label = { Text("CTC (Package) *") },
                        placeholder = { Text("e.g. ₹ 12 LPA") },
                        leadingIcon = { Icon(Icons.Default.AttachMoney, contentDescription = null, tint = RoyalBlue) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        isError = error != null && ctc.isBlank() && !saveDraft
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Location *") },
                        placeholder = { Text("e.g. Bangalore") },
                        leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = RoyalBlue) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        isError = error != null && location.isBlank() && !saveDraft
                    )
                }

                OutlinedTextField(
                    value = branches,
                    onValueChange = { branches = it },
                    label = { Text("Eligible Branches * (e.g. CSE, ECE, IT)") },
                    leadingIcon = { Icon(Icons.Default.School, contentDescription = null, tint = RoyalBlue) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    isError = error != null && branches.isBlank() && !saveDraft
                )
            }
        }

        // Section 2: Schedule & Selection Process (Optional / Additional)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "2. Drive Schedule & Process (Optional)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepNavy
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = recruitmentDate,
                        onValueChange = { recruitmentDate = it },
                        label = { Text("Recruitment Drive Date") },
                        placeholder = { Text("YYYY-MM-DD") },
                        leadingIcon = { Icon(Icons.Default.Event, contentDescription = null, tint = RoyalBlue) },
                        trailingIcon = {
                            IconButton(onClick = { showRecruitmentDatePicker = true }) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = "Select Recruitment Date", tint = RoyalBlue)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = registrationLimit,
                        onValueChange = { registrationLimit = it },
                        label = { Text("Max Registrations") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = hiringRounds,
                    onValueChange = { hiringRounds = it },
                    label = { Text("Hiring Process / Selection Rounds") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
            }
        }

        // Section 3: Academic Criteria Thresholds (Optional)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "3. Academic Requirements (Optional)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepNavy
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = minimumCgpa,
                        onValueChange = { minimumCgpa = it },
                        label = { Text("Min CGPA") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = maxBacklogs,
                        onValueChange = { maxBacklogs = it },
                        label = { Text("Max Active Backlogs") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = graduationYear,
                        onValueChange = { graduationYear = it },
                        label = { Text("Graduation Year") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = annualCompensation,
                        onValueChange = { annualCompensation = it },
                        label = { Text("Annual CTC (INR)") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = eligibility,
                    onValueChange = { eligibility = it },
                    label = { Text("Additional Eligibility Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // Section 4: Description & Skills (Optional)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "4. Description & Required Skills (Optional)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepNavy
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Detailed Job Description") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = skills,
                    onValueChange = { skills = it },
                    label = { Text("Required Skills (e.g. Java, Python)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
            }
        }

        // Section 5: Verification & Application Links (Optional)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "5. Verification & Links (Optional)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepNavy
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = companyWebsite,
                        onValueChange = { companyWebsite = it },
                        label = { Text("Company Website") },
                        leadingIcon = { Icon(Icons.Default.Language, contentDescription = null, tint = RoyalBlue) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = applicationLink,
                        onValueChange = { applicationLink = it },
                        label = { Text("External App Link") },
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, tint = RoyalBlue) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = registryIdentifier,
                        onValueChange = { registryIdentifier = it },
                        label = { Text("CIN / LLPIN (Optional)") },
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    Button(
                        enabled = !publishing && (registryIdentifier.isNotBlank() || companyName.isNotBlank()),
                        onClick = {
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
                        },
                        modifier = Modifier
                            .weight(0.8f)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Verify", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = PureWhite)
                    }
                }

                if (registryMessage.isNotBlank()) {
                    Text(registryMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                registryResults.forEach { record ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                companyName = record["legalName"]?.toString().orEmpty()
                                registryIdentifier = record["identifier"]?.toString().orEmpty()
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = SoftGreenBg
                    ) {
                        Text(
                            text = "Use ${record["legalName"]} (${record["identifier"]}) - Status: ${record["registrationStatus"]}",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = SuccessGreen
                        )
                    }
                }
            }
        }

        // Section 6: Action Footer
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = saveDraft, onCheckedChange = { saveDraft = it })
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Save as draft (edit later before submitting)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepNavy
                    )
                }

                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    onClick = {
                        coroutineScope.launch {
                            publishing = true
                            error = null

                            // Validate mandatory fields when not saving as draft
                            if (!saveDraft && (companyName.isBlank() || title.isBlank() || deadline.isBlank() || ctc.isBlank() || location.isBlank() || branches.isBlank())) {
                                error = "Please fill in all mandatory fields (*): Company Name, Job Title, Deadline, CTC, Location, and Eligible Branches."
                                publishing = false
                                return@launch
                            }

                            try {
                                val fields = mapOf(
                                    "companyName" to companyName, "role" to title, "location" to location,
                                    "package" to ctc, "deadline" to deadline, "eligibility" to eligibility,
                                    "skills" to skills, "recruitmentDate" to recruitmentDate, "details" to description,
                                    "branches" to branches, "minimumCgpa" to minimumCgpa, "graduationYear" to graduationYear,
                                    "maxBacklogs" to maxBacklogs, "annualCompensationInr" to annualCompensation,
                                    "registrationLimit" to registrationLimit, "registryIdentifier" to registryIdentifier,
                                    "companyWebsite" to companyWebsite, "applicationLink" to applicationLink,
                                    "hiringRounds" to hiringRounds, "driveId" to (draftId ?: ""),
                                    "saveDraft" to saveDraft.toString()
                                )
                                repository.publishDrive(fields)
                                posted = true
                                onPostSuccess()
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                                error = com.example.placeverify.ui.safeError(e).message
                            } finally { publishing = false }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    enabled = !publishing && !loadingDraft && !draftLoadFailed && (saveDraft || (companyName.isNotBlank() && title.isNotBlank() && deadline.isNotBlank() && ctc.isNotBlank() && location.isNotBlank() && branches.isNotBlank())),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
                ) {
                    if (publishing) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = if (saveDraft) Icons.Default.Save else Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (posted) "Submitted for Review" else if (saveDraft) "Save Draft" else "Submit Drive Announcement",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }

            if (publishing) {
                com.example.placeverify.ui.components.PVSquareLoader(message = if (saveDraft) "Saving draft..." else "Publishing drive announcement...")
            }
        }
    }
}
