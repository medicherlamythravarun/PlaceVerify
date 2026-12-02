package com.example.placeverify.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.placeverify.data.UniversityStudent
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.components.PVSquareLoader
import com.example.placeverify.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversityStudentsScreen(
    onBack: () -> Unit
) {
    val repository = remember { PlaceVerifyRepository() }
    val scope = rememberCoroutineScope()

    var students by remember { mutableStateOf<List<UniversityStudent>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, PLACEMENT_ACTIVE, NOT_ACTIVE

    var showAddDialog by remember { mutableStateOf(false) }

    fun loadStudents() {
        scope.launch {
            isLoading = true
            errorMessage = null
            students = repository.getUniversityStudents()
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadStudents()
    }

    val filteredStudents = remember(students, searchQuery, selectedFilter) {
        students.filter { student ->
            val matchesQuery = student.name.contains(searchQuery, ignoreCase = true) ||
                    student.registrationNumber.contains(searchQuery, ignoreCase = true) ||
                    student.phoneNumber.contains(searchQuery) ||
                    student.branch.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (selectedFilter) {
                "PLACEMENT_ACTIVE" -> student.isPlacementRegistered
                "NOT_ACTIVE" -> !student.isPlacementRegistered
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    val totalCount = students.size
    val activeCount = students.count { it.isPlacementRegistered }

    if (showAddDialog) {
        AddUniversityStudentDialog(
            onDismiss = { showAddDialog = false },
            onAddStudent = { student ->
                scope.launch {
                    isLoading = true
                    val result = repository.addUniversityStudent(student)
                    if (result.isSuccess) {
                        showAddDialog = false
                        loadStudents()
                    } else {
                        isLoading = false
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to add student."
                    }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "University Student Roster",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkCharcoal
                        )
                        Text(
                            text = "$activeCount Placement Active of $totalCount Total",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlateGray
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.Close, contentDescription = "Back", tint = DarkCharcoal)
                    }
                },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add Student", tint = DarkCharcoal)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = DarkCharcoal,
                contentColor = PrimaryAmberYellow,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Student", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(OffWhiteBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by name, roll no, phone, branch...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = DarkCharcoal) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        focusedBorderColor = DarkCharcoal,
                        unfocusedBorderColor = CardBorder
                    )
                )

                // Filter Category Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedFilter == "ALL",
                            onClick = { selectedFilter = "ALL" },
                            label = { Text("All ($totalCount)") },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedFilter == "PLACEMENT_ACTIVE",
                            onClick = { selectedFilter = "PLACEMENT_ACTIVE" },
                            label = { Text("Placement Activated ($activeCount)") },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedFilter == "NOT_ACTIVE",
                            onClick = { selectedFilter = "NOT_ACTIVE" },
                            label = { Text("Unactivated (${totalCount - activeCount})") },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                errorMessage?.let { msg ->
                    Surface(
                        color = ErrorRed.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            color = ErrorRed,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (filteredStudents.isEmpty() && !isLoading) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite)
                    ) {
                        Box(modifier = Modifier.padding(28.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (students.isEmpty()) "No students in University Database yet. Tap + to add." else "No students match your search.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlateGray
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredStudents, key = { it.id }) { student ->
                            UniversityStudentCard(
                                student = student,
                                onToggleRegistration = { isRegistered ->
                                    scope.launch {
                                        repository.togglePlacementRegistration(student.id, isRegistered)
                                        loadStudents()
                                    }
                                },
                                onDelete = {
                                    scope.launch {
                                        repository.deleteUniversityStudent(student.id)
                                        loadStudents()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                PVSquareLoader(message = "Syncing University Database...")
            }
        }
    }
}

@Composable
private fun UniversityStudentCard(
    student: UniversityStudent,
    onToggleRegistration: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CardBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextCharcoal
                    )
                    Text(
                        text = "Roll No: ${student.registrationNumber.ifBlank { "N/A" }} · ${student.branch}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlateGray
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (student.isPlacementRegistered) SoftGreenBg else Color(0xFFF1F5F9)
                ) {
                    Text(
                        text = if (student.isPlacementRegistered) "Placement Activated" else "University Only",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (student.isPlacementRegistered) SuccessGreen else MutedSlateGray
                    )
                }
            }

            HorizontalDivider(color = BorderColor.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CGPA: ${student.cgpa} · Backlogs: ${student.activeBacklogs} · Batch: ${student.graduationYear}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = TextCharcoal
                    )
                    Text(
                        text = "Phone: ${student.phoneNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlateGray
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed)
                    }

                    Button(
                        onClick = { onToggleRegistration(!student.isPlacementRegistered) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (student.isPlacementRegistered) Color(0xFFDC2626) else DarkCharcoal,
                            contentColor = PureWhite
                        )
                    ) {
                        Text(
                            text = if (student.isPlacementRegistered) "Deactivate" else "Activate Placement",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddUniversityStudentDialog(
    onDismiss: () -> Unit,
    onAddStudent: (UniversityStudent) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var registrationNumber by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("Computer Science") }
    var cgpaStr by remember { mutableStateOf("8.0") }
    var batchStr by remember { mutableStateOf("2025") }
    var backlogsStr by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add Student to University Database", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Students added here are in the University Database. You can activate placement features for them when eligible.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlateGray
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = registrationNumber,
                    onValueChange = { registrationNumber = it },
                    label = { Text("Registration / Roll Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("Mobile Phone Number (+91...) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = branch,
                    onValueChange = { branch = it },
                    label = { Text("Branch / Department") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cgpaStr,
                        onValueChange = { cgpaStr = it },
                        label = { Text("CGPA") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = batchStr,
                        onValueChange = { batchStr = it },
                        label = { Text("Graduation Year") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = backlogsStr,
                    onValueChange = { backlogsStr = it },
                    label = { Text("Active Backlogs") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && registrationNumber.isNotBlank() && phoneNumber.isNotBlank()) {
                        onAddStudent(
                            UniversityStudent(
                                name = name,
                                registrationNumber = registrationNumber,
                                phoneNumber = phoneNumber,
                                email = email,
                                branch = branch,
                                cgpa = cgpaStr.toDoubleOrNull() ?: 8.0,
                                graduationYear = batchStr.toIntOrNull() ?: 2025,
                                activeBacklogs = backlogsStr.toIntOrNull() ?: 0,
                                isPlacementRegistered = false
                            )
                        )
                    }
                },
                enabled = name.isNotBlank() && registrationNumber.isNotBlank() && phoneNumber.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = DarkCharcoal)
            ) {
                Text("Add to Database", color = PureWhite, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DarkCharcoal)
            }
        }
    )
}
