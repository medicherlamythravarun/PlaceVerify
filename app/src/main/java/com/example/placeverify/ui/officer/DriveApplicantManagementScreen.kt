package com.example.placeverify.ui.officer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.UniversityStudent
import com.example.placeverify.data.UserProfile
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.components.PVSquareLoader
import com.example.placeverify.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveApplicantManagementScreen(
    driveId: String,
    driveTitle: String,
    companyName: String,
    onBack: () -> Unit
) {
    val repository = remember { PlaceVerifyRepository() }
    val scope = rememberCoroutineScope()

    var applicants by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var placementStudents by remember { mutableStateOf<List<UniversityStudent>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    fun loadData() {
        scope.launch {
            isLoading = true
            errorMessage = null
            applicants = repository.getDriveApplicants(driveId)
            placementStudents = repository.getUniversityStudents().filter { it.isPlacementRegistered }
            isLoading = false
        }
    }

    LaunchedEffect(driveId) {
        loadData()
    }

    val filteredApplicants = remember(applicants, searchQuery) {
        applicants.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                    it.registrationNumber.contains(searchQuery, ignoreCase = true) ||
                    it.branch.contains(searchQuery, ignoreCase = true)
        }
    }

    if (showAddDialog) {
        AddDriveApplicantModalBottomSheet(
            driveTitle = driveTitle,
            companyName = companyName,
            availableStudents = placementStudents.filter { student -> applicants.none { it.uid == student.id || it.registrationNumber == student.registrationNumber } },
            onDismiss = { showAddDialog = false },
            onAddStudent = { student ->
                scope.launch {
                    isLoading = true
                    val result = repository.addStudentToDrive(driveId, student)
                    if (result.isSuccess) {
                        showAddDialog = false
                        loadData()
                    } else {
                        isLoading = false
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to add applicant."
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
                            text = companyName.ifBlank { "Placement Drive" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkCharcoal
                        )
                        Text(
                            text = "$driveTitle · ${applicants.size} Applicants",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlateGray
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkCharcoal)
                    }
                },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add Applicant", tint = DarkCharcoal)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = DarkCharcoal,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null, tint = PrimaryAmberYellow) },
                text = { Text("Add Applicant", color = PrimaryAmberYellow, fontWeight = FontWeight.Bold) }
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search applicants by name, roll no...") },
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

                if (filteredApplicants.isEmpty() && !isLoading) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite)
                    ) {
                        Box(modifier = Modifier.padding(28.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (applicants.isEmpty()) "No students registered for this drive yet. Tap + to add." else "No applicants match search.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlateGray
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredApplicants, key = { it.uid }) { student ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, CardBorder, RoundedCornerShape(18.dp)),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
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
                                            text = "Roll: ${student.registrationNumber.ifBlank { "N/A" }} · ${student.branch}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSlateGray
                                        )
                                        if (student.phoneNumber.isNotBlank()) {
                                            Text(
                                                text = "Phone: ${student.phoneNumber}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedSlateGray
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                repository.removeStudentFromDrive(driveId, student.uid)
                                                loadData()
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = ErrorRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                PVSquareLoader(message = "Syncing drive applicants...")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDriveApplicantModalBottomSheet(
    driveTitle: String,
    companyName: String,
    availableStudents: List<UniversityStudent>,
    onDismiss: () -> Unit,
    onAddStudent: (UniversityStudent) -> Unit
) {
    var selectedStudent by remember { mutableStateOf<UniversityStudent?>(null) }
    var filterQuery by remember { mutableStateOf("") }

    val filteredAvailable = remember(availableStudents, filterQuery) {
        availableStudents.filter {
            it.name.contains(filterQuery, ignoreCase = true) ||
                    it.registrationNumber.contains(filterQuery, ignoreCase = true) ||
                    it.branch.contains(filterQuery, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PureWhite,
        dragHandle = { BottomSheetDefaults.DragHandle(color = DarkCharcoal) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Drive Applicant",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = DarkCharcoal
            )

            Text(
                text = "Select from Placement-Activated students to add to $companyName ($driveTitle):",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlateGray
            )

            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text("Filter placement students...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = PureWhite,
                    focusedBorderColor = DarkCharcoal,
                    unfocusedBorderColor = CardBorder,
                    focusedLabelColor = DarkCharcoal
                )
            )

            if (filteredAvailable.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No eligible placement students available to add.", style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredAvailable, key = { it.id }) { student ->
                        val isSelected = selectedStudent?.id == student.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) DarkCharcoal else PureWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedStudent = student }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) PureWhite else TextCharcoal
                                    )
                                    Text(
                                        text = "Roll: ${student.registrationNumber} · ${student.branch}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) PrimaryAmberYellow else MutedSlateGray
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    selectedStudent?.let { onAddStudent(it) }
                },
                enabled = selectedStudent != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DarkCharcoal,
                    contentColor = PureWhite
                )
            ) {
                Text(
                    text = "Add Student to Drive",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
