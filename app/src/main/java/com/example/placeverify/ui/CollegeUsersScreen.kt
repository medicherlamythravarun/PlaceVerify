package com.example.placeverify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.*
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
    val role: String = "STUDENT"
)

data class CollegeUsersState(
    val loading: Boolean = false,
    val error: String? = null,
    val users: List<CollegeUser> = emptyList()
)

class CollegeUsersViewModel : ViewModel() {
    private val repo = PlaceVerifyRepository()
    private val mutable = MutableStateFlow(CollegeUsersState())
    val state = mutable.asStateFlow()

    fun load(admin: Boolean, search: String = "", role: String = "ALL") {
        if (mutable.value.loading) return
        viewModelScope.launch {
            val previous = mutable.value.users
            mutable.value = CollegeUsersState(loading = true, users = previous)
            try {
                val currentProfile = repo.getCurrentUserProfile()
                val isSuperAdmin = admin || currentProfile?.role == "SUPER_ADMIN"
                val db = repo.database()

                val adminDocs = if (isSuperAdmin) db.collection("admins").get(Source.DEFAULT).await().documents else emptyList()
                val officerDocs = if (isSuperAdmin) db.collection("PlacementOfficers").get(Source.DEFAULT).await().documents else emptyList()
                val studentDocs = db.collection("students").get(Source.DEFAULT).await().documents

                val adminUsers = adminDocs.map { d ->
                    CollegeUser(
                        id = d.id,
                        name = d.getString("name").orEmpty(),
                        email = d.getString("email").orEmpty(),
                        phoneNumber = d.getString("phoneNumber").orEmpty(),
                        status = d.getString("status") ?: "ACTIVE",
                        role = "SUPER_ADMIN"
                    )
                }

                val officerUsers = officerDocs.map { d ->
                    CollegeUser(
                        id = d.id,
                        name = d.getString("name").orEmpty(),
                        email = d.getString("email").orEmpty(),
                        phoneNumber = d.getString("phoneNumber").orEmpty(),
                        status = d.getString("status") ?: "ACTIVE",
                        role = "PLACEMENT_OFFICER"
                    )
                }

                val studentUsers = studentDocs.map { d ->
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
                        role = "STUDENT"
                    )
                }

                val allUsers = adminUsers + officerUsers + studentUsers

                val users = allUsers.filter { user ->
                    val matchesSearch = search.isBlank() ||
                        user.name.contains(search, ignoreCase = true) ||
                        user.email.contains(search, ignoreCase = true) ||
                        user.phoneNumber.contains(search, ignoreCase = true) ||
                        user.registration.contains(search, ignoreCase = true)

                    val matchesRole = role == "ALL" || user.role.equals(role, ignoreCase = true)

                    matchesSearch && matchesRole
                }.sortedBy { it.name.lowercase() }

                mutable.value = CollegeUsersState(users = users)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.value = CollegeUsersState(error = safeError(e).message, users = previous)
            }
        }
    }

    fun setStatus(uid: String, role: String, status: String, reason: String) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, error = null)
            try {
                val collectionName = when (role.uppercase()) {
                    "SUPER_ADMIN", "ADMIN" -> "admins"
                    "PLACEMENT_OFFICER", "OFFICER" -> "PlacementOfficers"
                    else -> "students"
                }
                repo.database().collection(collectionName).document(uid).update(mapOf("status" to status, "statusReason" to reason)).await()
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
    var selectedRoleFilter by remember { mutableStateOf("ALL") }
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

    // Stylish Pure White Add User Dialog
    if (showAddUserDialog) {
        AlertDialog(
            onDismissRequest = { if (!isAddingUser) showAddUserDialog = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = PureWhite,
            titleContentColor = DarkCharcoal,
            textContentColor = DarkCharcoal,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SoftYellowSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, tint = DarkCharcoal, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (admin) "Add New University User" else "Register Student Profile",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    addUserError?.let { err ->
                        Surface(
                            color = ErrorRed.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = ErrorRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (admin) {
                        Text("Target Account Role:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = DarkCharcoal)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = newRole == "STUDENT",
                                onClick = { newRole = "STUDENT" },
                                label = { Text("Student") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DarkCharcoal,
                                    selectedLabelColor = Color.White
                                )
                            )
                            FilterChip(
                                selected = newRole == "PLACEMENT_OFFICER",
                                onClick = { newRole = "PLACEMENT_OFFICER" },
                                label = { Text("Placement Officer") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DarkCharcoal,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SoftYellowSurface
                        ) {
                            Text(
                                text = "Creating Student Profile for University Campus",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = DarkCharcoal
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it; addUserError = null },
                        label = { Text("Full Name *") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = DarkCharcoal) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DarkCharcoal,
                            unfocusedBorderColor = CardBorder
                        )
                    )

                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it; addUserError = null },
                        label = { Text("Phone Number (+91...) *") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = DarkCharcoal) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DarkCharcoal,
                            unfocusedBorderColor = CardBorder
                        )
                    )

                    OutlinedTextField(
                        value = newEmail,
                        onValueChange = { newEmail = it },
                        label = { Text("Email Address") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = DarkCharcoal) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DarkCharcoal,
                            unfocusedBorderColor = CardBorder
                        )
                    )

                    if (newRole == "STUDENT") {
                        OutlinedTextField(
                            value = newRegNo,
                            onValueChange = { newRegNo = it },
                            label = { Text("Registration / Roll Number") },
                            leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, tint = DarkCharcoal) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkCharcoal,
                                unfocusedBorderColor = CardBorder
                            )
                        )

                        OutlinedTextField(
                            value = newBranch,
                            onValueChange = { newBranch = it },
                            label = { Text("Branch / Department (e.g. CSE, ECE)") },
                            leadingIcon = { Icon(Icons.Default.School, contentDescription = null, tint = DarkCharcoal) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkCharcoal,
                                unfocusedBorderColor = CardBorder
                            )
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newYear,
                                onValueChange = { newYear = it },
                                label = { Text("Grad Year") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkCharcoal,
                                    unfocusedBorderColor = CardBorder
                                )
                            )
                            OutlinedTextField(
                                value = newCgpa,
                                onValueChange = { newCgpa = it },
                                label = { Text("CGPA") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkCharcoal,
                                    unfocusedBorderColor = CardBorder
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isAddingUser && newName.isNotBlank() && newPhone.isNotBlank(),
                    onClick = {
                        scope.launch {
                            isAddingUser = true
                            val targetRole = if (admin) newRole else "STUDENT"
                            val result = repo.addUserByAdminOrOfficer(
                                name = newName,
                                phoneNumber = newPhone,
                                email = newEmail,
                                role = targetRole,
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
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkCharcoal)
                ) {
                    if (isAddingUser) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Add User Profile", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(enabled = !isAddingUser, onClick = { showAddUserDialog = false }) {
                    Text("Cancel", color = DarkCharcoal)
                }
            }
        )
    }

    selected?.let { user ->
        AlertDialog(
            onDismissRequest = { selected = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = PureWhite,
            title = { Text(if (user.status == "SUSPENDED") "Reactivate Account" else "Suspend Account", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Account: ${user.name} (${user.role})", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason for status change") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reason.isNotBlank() && !state.loading,
                    onClick = {
                        model.setStatus(user.id, user.role, if (user.status == "SUSPENDED") "ACTIVE" else "SUSPENDED", reason)
                        selected = null
                        reason = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DarkCharcoal)
                ) {
                    Text("Confirm", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text("Cancel", color = DarkCharcoal) }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Screen Header
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (admin) "University User Management" else "Student Directory",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkCharcoal
                        )
                        Text(
                            text = if (admin) "Manage Students & Placement Officers" else "Registered Student Profiles",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlateGray
                        )
                    }

                    if (canAddUser) {
                        Button(
                            onClick = { showAddUserDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkCharcoal),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Add User", tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (admin) "Add User" else "Add Student", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Search & Filter Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        model.load(admin, it, selectedRoleFilter)
                    },
                    label = { Text("Search by name, email, phone or roll no.") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = DarkCharcoal) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DarkCharcoal,
                        unfocusedBorderColor = CardBorder
                    ),
                    singleLine = true
                )

                if (admin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ALL", "STUDENT", "PLACEMENT_OFFICER").forEach { option ->
                            val isSel = selectedRoleFilter == option
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedRoleFilter = option
                                    model.load(admin, query, option)
                                },
                                label = { Text(if (option == "PLACEMENT_OFFICER") "Officers" else option, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DarkCharcoal,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        if (state.loading) com.example.placeverify.ui.components.PVSquareLoader(message = "Loading user accounts...")
        if (isAddingUser) com.example.placeverify.ui.components.PVSquareLoader(message = "Adding user profile...")
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Total: ${state.users.size} profiles", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = DarkCharcoal)
            TextButton(enabled = !state.loading, onClick = { model.load(admin, query, selectedRoleFilter) }) {
                Text("Refresh List", color = DarkCharcoal, fontWeight = FontWeight.Bold)
            }
        }

        if (!state.loading && state.error == null && state.users.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No matching profiles found in the University database.", style = MaterialTheme.typography.bodyMedium, color = MutedSlateGray)
                }
            }
        }

        state.users.forEach { user ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(user.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkCharcoal)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (user.role == "PLACEMENT_OFFICER" || user.role == "OFFICER") SoftAmberBg else SoftBlueBg
                        ) {
                            Text(
                                text = user.role,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (user.role == "PLACEMENT_OFFICER" || user.role == "OFFICER") WarningAmber else DarkCharcoal
                            )
                        }
                    }

                    if (user.phoneNumber.isNotBlank()) {
                        Text("Phone: ${user.phoneNumber}", style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                    }
                    if (user.email.isNotBlank()) {
                        Text("Email: ${user.email}", style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                    }

                    if (user.role == "STUDENT" || user.registration.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Roll No: ${user.registration.ifBlank { "N/A" }} | Branch: ${user.branch.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall, color = DarkCharcoal)
                        Text("CGPA: ${user.cgpa.ifBlank { "N/A" }} | Grad Year: ${user.year.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                    }

                    if (admin) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Account Status: ${user.status}", style = MaterialTheme.typography.labelSmall, color = if (user.status == "ACTIVE") SuccessGreen else ErrorRed)
                        TextButton(
                            enabled = !state.loading,
                            onClick = { selected = user }
                        ) {
                            Text(if (user.status == "SUSPENDED") "Reactivate Account" else "Suspend Account", color = DarkCharcoal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
