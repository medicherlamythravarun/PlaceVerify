package com.example.placeverify.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class CollegeUser(
    val id: String,
    val name: String,
    val email: String,
    val phoneNumber: String = "",
    val registration: String = "",
    val branch: String = "",
    val cgpa: String = "",
    val year: String = "",
    val backlogs: String = "",
    val status: String = "ACTIVE",
    val syncState: String = "",
    val desired: String = "",
    val role: String = "UNKNOWN",
    val authDisabled: Boolean = false
)

data class CollegeUsersState(
    val loading: Boolean = false,
    val error: String? = null,
    val users: List<CollegeUser> = emptyList(),
    val nextCursor: String = ""
)

class CollegeUsersViewModel : ViewModel() {
    private val repo = PlaceVerifyRepository()
    private val mutable = MutableStateFlow(CollegeUsersState())
    val state = mutable.asStateFlow()

    fun load(admin: Boolean, cursor: String = "", search: String = "", role: String = "ALL", status: String = "ALL") {
        if (mutable.value.loading) return
        viewModelScope.launch {
            val previous = if (cursor.isNotBlank()) mutable.value.users else emptyList()
            mutable.value = CollegeUsersState(loading = true, users = previous)
            try {
                // Fetch directly from Firestore for real-time collective database access
                val docs = repo.database().collection("users")
                    .get(Source.SERVER).await()

                val users = docs.documents.map { d ->
                    CollegeUser(
                        id = d.id,
                        name = d.getString("name").orEmpty(),
                        email = d.getString("email").orEmpty(),
                        phoneNumber = d.getString("phoneNumber").orEmpty(),
                        registration = d.getString("registrationNumber").orEmpty(),
                        branch = d.getString("branch").orEmpty(),
                        cgpa = d.get("cgpa")?.toString().orEmpty(),
                        year = d.get("graduationYear")?.toString().orEmpty(),
                        backlogs = d.get("activeBacklogs")?.toString().orEmpty(),
                        status = d.getString("status") ?: "ACTIVE",
                        role = d.getString("role") ?: "STUDENT"
                    )
                }.filter { user ->
                    val matchesSearch = search.isBlank() ||
                        user.name.contains(search, ignoreCase = true) ||
                        user.email.contains(search, ignoreCase = true) ||
                        user.phoneNumber.contains(search, ignoreCase = true) ||
                        user.registration.contains(search, ignoreCase = true)
                    val matchesRole = role == "ALL" || user.role.equals(role, ignoreCase = true)
                    val matchesStatus = status == "ALL" || user.status.equals(status, ignoreCase = true)
                    matchesSearch && matchesRole && matchesStatus
                }.sortedBy { it.name.lowercase() }

                mutable.value = CollegeUsersState(users = users)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.value = CollegeUsersState(error = safeError(e).message, users = previous)
            }
        }
    }

    fun setStatus(uid: String, status: String, reason: String) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, error = null)
            try {
                repo.database().collection("users").document(uid).update(mapOf("status" to status, "statusReason" to reason)).await()
                mutable.value = mutable.value.copy(loading = false)
                load(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.value = mutable.value.copy(loading = false, error = safeError(e).message)
            }
        }
    }
}

@Composable
fun CollegeUsersScreen(admin: Boolean = false, canAddUser: Boolean = true) {
    val model: CollegeUsersViewModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    val repo = remember { PlaceVerifyRepository() }
    val scope = rememberCoroutineScope()

    var selected by remember { mutableStateOf<CollegeUser?>(null) }
    var query by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("ALL") }
    var status by remember { mutableStateOf("ALL") }
    var reason by remember { mutableStateOf("") }

    // Dialog state for adding new user
    var showAddUserDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf(if (admin) "PLACEMENT_OFFICER" else "STUDENT") }
    var newRegNo by remember { mutableStateOf("") }
    var newBranch by remember { mutableStateOf("") }
    var newYear by remember { mutableStateOf("") }
    var newCgpa by remember { mutableStateOf("") }
    var newBacklogs by remember { mutableStateOf("") }
    var addUserError by remember { mutableStateOf<String?>(null) }
    var isAddingUser by remember { mutableStateOf(false) }

    LaunchedEffect(admin) { model.load(admin) }

    // Add User Dialog
    if (showAddUserDialog) {
        AlertDialog(
            onDismissRequest = { if (!isAddingUser) showAddUserDialog = false },
            title = { Text(if (admin) "Add User (Student / Officer)" else "Add Student to University") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    addUserError?.let { err ->
                        Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    if (admin) {
                        Text("Select User Role:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = newRole == "STUDENT",
                                onClick = { newRole = "STUDENT" },
                                label = { Text("Student") }
                            )
                            FilterChip(
                                selected = newRole == "PLACEMENT_OFFICER",
                                onClick = { newRole = "PLACEMENT_OFFICER" },
                                label = { Text("Placement Officer") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it; addUserError = null },
                        label = { Text("Full Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it; addUserError = null },
                        label = { Text("Phone Number (+91...) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newEmail,
                        onValueChange = { newEmail = it },
                        label = { Text("Email Address") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (newRole == "STUDENT") {
                        OutlinedTextField(
                            value = newRegNo,
                            onValueChange = { newRegNo = it },
                            label = { Text("Registration / Roll Number") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = newBranch,
                            onValueChange = { newBranch = it },
                            label = { Text("Branch (e.g. CSE, ECE)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newYear,
                                onValueChange = { newYear = it },
                                label = { Text("Graduation Year") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = newCgpa,
                                onValueChange = { newCgpa = it },
                                label = { Text("CGPA") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = newBacklogs,
                            onValueChange = { newBacklogs = it },
                            label = { Text("Active Backlogs") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isAddingUser && newName.isNotBlank() && newPhone.isNotBlank(),
                    onClick = {
                        scope.launch {
                            isAddingUser = true
                            val result = repo.addUserByAdminOrOfficer(
                                name = newName,
                                phoneNumber = newPhone,
                                email = newEmail,
                                role = newRole,
                                registrationNumber = newRegNo,
                                branch = newBranch,
                                graduationYear = newYear.toIntOrNull() ?: 0,
                                cgpa = newCgpa.toDoubleOrNull() ?: 0.0,
                                backlogs = newBacklogs.toIntOrNull() ?: 0
                            )
                            isAddingUser = false
                            result.fold(
                                onSuccess = {
                                    showAddUserDialog = false
                                    newName = ""; newPhone = ""; newEmail = ""; newRegNo = ""; newBranch = ""; newYear = ""; newCgpa = ""; newBacklogs = ""
                                    model.load(admin)
                                },
                                onFailure = { err ->
                                    addUserError = err.localizedMessage ?: "Failed to add user."
                                }
                            )
                        }
                    }
                ) {
                    Text(if (isAddingUser) "Saving..." else "Add User")
                }
            },
            dismissButton = {
                TextButton(enabled = !isAddingUser, onClick = { showAddUserDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    selected?.let { user ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(if (user.status == "SUSPENDED") "Reactivate account" else "Suspend account") },
            text = {
                Column {
                    Text("${user.name}: provide a reason.")
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") })
                }
            },
            confirmButton = {
                Button(
                    enabled = reason.isNotBlank() && !state.loading,
                    onClick = {
                        model.setStatus(user.id, if (user.status == "SUSPENDED") "ACTIVE" else "SUSPENDED", reason)
                        selected = null
                        reason = ""
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text("Cancel") }
            }
        )
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("University User Directory", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

            if (canAddUser) {
                Button(
                    onClick = { showAddUserDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = "Add User", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (admin) "Add User" else "Add Student")
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            if (admin) "Manage Students and Placement Officers in the collective University database."
            else "Collective Student database for University placement drives."
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search by name, email, phone or roll no.") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("ALL", "STUDENT", "PLACEMENT_OFFICER", "SUPER_ADMIN").forEach { option ->
                FilterChip(
                    selected = role == option,
                    onClick = { role = option; model.load(admin, "", query, option, status) },
                    label = { Text(option, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (state.loading) CircularProgressIndicator()
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Total: ${state.users.size} profiles", style = MaterialTheme.typography.labelMedium)
            TextButton(enabled = !state.loading, onClick = { model.load(admin, "", query, role, status) }) {
                Text("Refresh List")
            }
        }

        if (!state.loading && state.error == null && state.users.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("No matching profiles found in the University database.")
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.users, key = { it.id }) { user ->
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(user.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            SuggestionChip(
                                onClick = {},
                                label = { Text(user.role, style = MaterialTheme.typography.labelSmall) }
                            )
                        }

                        if (user.phoneNumber.isNotBlank()) {
                            Text("Phone: ${user.phoneNumber}", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (user.email.isNotBlank()) {
                            Text("Email: ${user.email}", style = MaterialTheme.typography.bodySmall)
                        }

                        if (user.role == "STUDENT" || user.registration.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Roll No: ${user.registration.ifBlank { "N/A" }} | Branch: ${user.branch.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall)
                            Text("CGPA: ${user.cgpa.ifBlank { "N/A" }} | Grad Year: ${user.year.ifBlank { "N/A" }} | Backlogs: ${user.backlogs.ifBlank { "0" }}", style = MaterialTheme.typography.bodySmall)
                        }

                        if (admin) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Account Status: ${user.status}", style = MaterialTheme.typography.labelSmall)
                            TextButton(
                                enabled = !state.loading,
                                onClick = { selected = user }
                            ) {
                                Text(if (user.status == "SUSPENDED") "Reactivate Account" else "Suspend Account")
                            }
                        }
                    }
                }
            }
        }
    }
}
