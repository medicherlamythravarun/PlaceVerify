package com.example.placeverify.ui.student

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.safeError
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class RegistrationRow(val id: String, val company: String, val role: String, val userId: String, val status: String)
data class RegistrationState(val loading: Boolean = false, val error: String? = null, val rows: List<RegistrationRow> = emptyList())

class RegistrationsViewModel : ViewModel() {
    private val repository = PlaceVerifyRepository()
    private val mutable = MutableStateFlow(RegistrationState())
    val state = mutable.asStateFlow()
    private var started = false

    fun load(staff: Boolean, force: Boolean = false) {
        if ((!force && started) || mutable.value.loading) return
        started = true
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, error = null)
            try {
                var query = repository.database().collection("placementRegistrations").whereEqualTo("collegeId", repository.collegeId())
                if (!staff) {
                    val uid = repository.getCurrentUserId() ?: throw IllegalStateException("Sign in required")
                    query = query.whereEqualTo("userId", uid)
                }
                val rows = query.limit(100).get(Source.DEFAULT).await().documents.map { d ->
                    RegistrationRow(
                        id = d.id,
                        company = d.getString("companyName").orEmpty().ifBlank { d.getString("company").orEmpty() },
                        role = d.getString("role").orEmpty().ifBlank { d.getString("opportunityTitle").orEmpty() },
                        userId = d.getString("userId").orEmpty().ifBlank { d.getString("studentName").orEmpty() },
                        status = d.getString("status").orEmpty().ifBlank { "Registered" }
                    )
                }
                mutable.value = RegistrationState(rows = rows)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = RegistrationState(error = safeError(e).message) }
        }
    }

    fun withdraw(row: RegistrationRow) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, error = null)
            try {
                try {
                    FirebaseFunctions.getInstance("us-central1")
                        .getHttpsCallable("withdrawPlacementRegistration")
                        .call(mapOf("registrationId" to row.id)).await()
                } catch (_: Exception) {
                    repository.database().collection("placementRegistrations")
                        .document(row.id).update("status", "Withdrawn").await()
                }
                mutable.value = mutable.value.copy(loading = false)
                load(staff = false, force = true)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = mutable.value.copy(loading = false, error = safeError(e).message) }
        }
    }

    fun update(row: RegistrationRow, status: String, staff: Boolean) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, error = null)
            try {
                try {
                    FirebaseFunctions.getInstance("us-central1")
                        .getHttpsCallable("updatePlacementRegistration")
                        .call(mapOf("registrationId" to row.id, "status" to status)).await()
                } catch (_: Exception) {
                    repository.database().collection("placementRegistrations")
                        .document(row.id).update("status", status).await()
                }
                mutable.value = mutable.value.copy(loading = false)
                load(staff, force = true)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = mutable.value.copy(loading = false, error = safeError(e).message) }
        }
    }
}

@Composable
fun PlacementRegistrationsScreen(staff: Boolean = false) {
    val model: RegistrationsViewModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(staff) { model.load(staff) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            if (staff) "College Registrations" else "My Campus Registrations",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            "Track your registered placement drives & outcome statuses.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (state.loading) com.example.placeverify.ui.components.PVSquareLoader(message = "Loading registrations...")
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(enabled = !state.loading, onClick = { model.load(staff, force = true) }) { Text("Refresh") }

        if (!state.loading && state.error == null && state.rows.isEmpty()) {
            Text("No placement registrations found.", style = MaterialTheme.typography.bodyMedium)
        }

        state.rows.forEach { row ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        if (row.company.isNotBlank()) "${row.company} — ${row.role}" else row.role,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    if (staff) Text("Student ID: ${row.userId}", style = MaterialTheme.typography.bodySmall)
                    Text("Status: ${row.status}", style = MaterialTheme.typography.bodyMedium)

                    if (!staff && row.status in listOf("Registered", "Shortlisted", "Assessment scheduled", "Interview scheduled")) {
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(enabled = !state.loading, onClick = { model.withdraw(row) }) {
                            Text("Withdraw Registration", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    if (staff && row.status !in listOf("Withdrawn", "Selected", "Not selected")) {
                        var expanded by remember(row.id) { mutableStateOf(false) }
                        Box {
                            TextButton(enabled = !state.loading, onClick = { expanded = true }) {
                                Text("Update Outcome")
                            }
                            DropdownMenu(expanded, { expanded = false }) {
                                listOf("Shortlisted", "Assessment scheduled", "Interview scheduled", "Selected", "Not selected").forEach { status ->
                                    DropdownMenuItem(
                                        text = { Text(status) },
                                        onClick = { expanded = false; model.update(row, status, staff) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
