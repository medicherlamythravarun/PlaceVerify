package com.example.placeverify.ui.student

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
                if (!staff) query = query.whereEqualTo("userId", repository.getCurrentUserId() ?: throw IllegalStateException("Sign in required"))
                val rows = query.limit(100).get(Source.SERVER).await().documents.map { d -> RegistrationRow(d.id,d.getString("companyName").orEmpty(),d.getString("role").orEmpty(),d.getString("userId").orEmpty(),d.getString("status").orEmpty()) }
                mutable.value = RegistrationState(rows = rows)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = RegistrationState(error = safeError(e).message) }
        }
    }
    fun withdraw(row: RegistrationRow) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading=true,error=null)
            try { FirebaseFunctions.getInstance("us-central1").getHttpsCallable("withdrawPlacementRegistration").call(mapOf("registrationId" to row.id)).await(); mutable.value=mutable.value.copy(loading=false); load(false,true) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value=mutable.value.copy(loading=false,error=safeError(e).message) }
        }
    }
    fun update(row: RegistrationRow, status: String, staff: Boolean) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, error = null)
            try {
                FirebaseFunctions.getInstance("us-central1").getHttpsCallable("updatePlacementRegistration").call(mapOf("registrationId" to row.id, "status" to status)).await()
                mutable.value = mutable.value.copy(loading = false)
                load(staff, true)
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (staff) "College registrations" else "My college registrations", style = MaterialTheme.typography.headlineSmall)
        Text("These are college registrations, not applications submitted to employers. Showing up to 100 records.")
        if (state.loading) CircularProgressIndicator()
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(enabled = !state.loading, onClick = { model.load(staff, true) }) { Text("Refresh") }
        if (!state.loading && state.error == null && state.rows.isEmpty()) Text("No registrations found.")
        state.rows.forEach { row ->
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                Text("${row.company} - ${row.role}", style = MaterialTheme.typography.titleMedium)
                if (staff) Text("Student ID: ${row.userId}")
                Text("Status: ${row.status}")
                if (!staff && row.status in listOf("Registered", "Shortlisted", "Assessment scheduled", "Interview scheduled")) TextButton(enabled = !state.loading, onClick = { model.withdraw(row) }) { Text("Withdraw registration") }
                if (staff && row.status !in listOf("Withdrawn", "Selected", "Not selected")) {
                    var expanded by remember(row.id) { mutableStateOf(false) }
                    Box { TextButton(enabled = !state.loading, onClick = { expanded = true }) { Text("Update outcome") }
                        DropdownMenu(expanded, { expanded = false }) {
                            listOf("Shortlisted", "Assessment scheduled", "Interview scheduled", "Selected", "Not selected").forEach { status ->
                                DropdownMenuItem(text = { Text(status) }, onClick = { expanded = false; model.update(row, status, staff) })
                            }
                        }
                    }
                }
            } }
        }
    }
}
