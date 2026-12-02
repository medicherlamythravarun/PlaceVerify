package com.example.placeverify.ui.student

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.ui.safeError
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class RegistryUiState(val loading: Boolean = false, val message: String = "", val records: List<Map<String, Any?>> = emptyList())
class RegistryViewModel : ViewModel() {
    private val functions = FirebaseFunctions.getInstance("us-central1")
    private val mutable = MutableStateFlow(RegistryUiState())
    val state = mutable.asStateFlow()
    fun search(query: String, mode: String, expected: String, force: Boolean = false) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = RegistryUiState(loading = true)
            try {
                val result = functions.getHttpsCallable("searchCompanyRegistry").call(mapOf("query" to query, "mode" to mode, "expectedName" to expected, "force" to force)).await().getData() as Map<*, *>
                val rows = (result["records"] as? List<*>)?.mapNotNull { item ->
                    (item as? Map<*, *>)?.entries?.filter { it.key is String }?.associate { it.key as String to it.value }
                }.orEmpty()
                mutable.value = RegistryUiState(message = result["message"] as? String ?: "", records = rows)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = RegistryUiState(message = safeError(e).message) }
        }
    }
    fun record(data: Map<String, String>) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = RegistryUiState(loading = true)
            try {
                functions.getHttpsCallable("importCompanyRegistryRecord").call(data).await()
                mutable.value = RegistryUiState(message = "Official-source evidence recorded. Check its source and date before relying on it.")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = RegistryUiState(message = safeError(e).message) }
        }
    }
}

@Composable
fun CompanyRegistryScreen(admin: Boolean = false) {
    val model: RegistryViewModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var expected by remember { mutableStateOf("") }
    var identifierMode by remember { mutableStateOf(true) }
    var legalName by remember { mutableStateOf("") }
    var registrationStatus by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }
    var sourceAsOf by remember { mutableStateOf("") }
    var incorporationDate by remember { mutableStateOf("") }
    var registeredState by remember { mutableStateOf("") }
    val uri = LocalUriHandler.current
    val repository = remember { PlaceVerifyRepository() }
    val scope = rememberCoroutineScope()
    var history by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var historyError by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Company registry evidence", style = MaterialTheme.typography.headlineSmall)
        Text("Registry records do not prove a recruitment offer is genuine. A missing record does not indicate fraud.")
        Row { FilterChip(identifierMode, { identifierMode = true }, label = { Text("CIN / LLPIN") }); Spacer(Modifier.width(8.dp)); FilterChip(!identifierMode, { identifierMode = false }, label = { Text("Company name") }) }
        OutlinedTextField(query, { query = it }, label = { Text(if (identifierMode) "CIN or LLPIN" else "Exact legal company name") }, modifier = Modifier.fillMaxWidth())
        if (identifierMode) OutlinedTextField(expected, { expected = it }, label = { Text("Expected legal name (optional)") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { model.search(query, if (identifierMode) "identifier" else "name", expected) }, enabled = !state.loading && query.isNotBlank()) { Text("Search") }
        TextButton(onClick = { model.search(query, if (identifierMode) "identifier" else "name", expected, true) }, enabled = !state.loading && query.isNotBlank()) { Text("Re-verify") }
        TextButton(onClick = {
            scope.launch {
                try {
                    val uid = repository.getCurrentUserId() ?: throw IllegalStateException("Please sign in.")
                    val docs = repository.database().collection("companyVerificationHistory")
                        .whereEqualTo("collegeId", repository.collegeId()).whereEqualTo("userId", uid)
                        .limit(20).get(com.google.firebase.firestore.Source.SERVER).await()
                    history = docs.documents.map { (it.getString("query") ?: "") to (it.getString("mode") ?: "") }
                    historyError = if (history.isEmpty()) "No searches recorded." else null
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { historyError = safeError(e).message }
            }
        }) { Text("Show search history (up to 20)") }
        historyError?.let { Text(it) }
        history.forEach { (term, mode) -> TextButton(onClick = { query = term; identifierMode = mode == "identifier"; model.search(term, mode, "") }) { Text("Re-check: $term") } }
        if (state.loading) com.example.placeverify.ui.components.PVSquareLoader(message = "Searching registry...")
        if (state.message.isNotBlank()) Text(state.message)
        state.records.forEach { record ->
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(record["legalName"]?.toString().orEmpty(), style = MaterialTheme.typography.titleMedium)
                listOf("identifier" to "Identifier", "registrationStatus" to "Registry status", "incorporationDate" to "Incorporated", "registeredState" to "State", "sourceAsOf" to "Source date", "recordedAt" to "Recorded at", "registeredOfficeAddress" to "Registered office", "registrar" to "Registrar", "companyCategory" to "Category", "companyClass" to "Class", "resourceUpdatedAt" to "Dataset updated", "retrievedAt" to "Retrieved at").forEach { (key, label) -> Text("$label: ${record[key]?.toString().orEmpty().ifBlank { "Unavailable" }}") }
                if (record["nameMatches"] == false) Text("The expected name does not match this record.", color = MaterialTheme.colorScheme.error)
                if (record["evidenceType"] == "GOVERNMENT_API") {
                    Text(if (record["registrationStatus"]?.toString()?.equals("Active", true) == true) "Official registration record found" else "Official record found; check the registry status.")
                    Text("The resource update date does not establish real-time freshness.")
                } else Text("Manually recorded official-source evidence; review its source date.")
                val url = record["sourceUrl"] as? String ?: ""
                if (url.startsWith("https://")) TextButton(onClick = { runCatching { uri.openUri(url) } }) { Text("Open recorded official source") }
            } }
        }
        if (admin) {
            HorizontalDivider(); Text("Record official-source evidence", style = MaterialTheme.typography.titleMedium)
            Text("A registry administrator claim is required. Use an authorized MCA or data.gov.in source and its actual data date; entries record your identity.")
            OutlinedTextField(legalName, { legalName = it }, label = { Text("Legal name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(registrationStatus, { registrationStatus = it }, label = { Text("Registry status as published") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sourceUrl, { sourceUrl = it }, label = { Text("Official source URL") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sourceAsOf, { sourceAsOf = it }, label = { Text("Source date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(incorporationDate, { incorporationDate = it }, label = { Text("Incorporation date") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(registeredState, { registeredState = it }, label = { Text("Registered state") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !state.loading && identifierMode && query.isNotBlank(), onClick = { model.record(mapOf("identifier" to query, "legalName" to legalName, "registrationStatus" to registrationStatus, "sourceUrl" to sourceUrl, "sourceAsOf" to sourceAsOf, "incorporationDate" to incorporationDate, "registeredState" to registeredState)) }) { Text("Record evidence") }
        }
    }
}

