package com.example.placeverify.ui.admin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.placeverify.data.UniversityStudent
import com.example.placeverify.data.UserProfile
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.components.PVSquareLoader
import com.example.placeverify.ui.theme.*
import kotlinx.coroutines.launch

enum class RosterTab {
    STUDENTS,
    OFFICERS
}

enum class AddUserCategory {
    STUDENT,
    OFFICER
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversityStudentsScreen(
    onBack: () -> Unit = {}
) {
    val repository = remember { PlaceVerifyRepository() }
    val scope = rememberCoroutineScope()

    var activeRosterTab by remember { mutableStateOf(RosterTab.STUDENTS) }
    var students by remember { mutableStateOf<List<UniversityStudent>>(emptyList()) }
    var officers by remember { mutableStateOf<List<UserProfile>>(emptyList()) }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var showAddBottomSheet by remember { mutableStateOf(false) }
    var selectedStudentForDetail by remember { mutableStateOf<UniversityStudent?>(null) }

    // Lifted Form State preserved across accidental bottom sheet dismissals
    var formCategory by remember { mutableStateOf<AddUserCategory>(AddUserCategory.STUDENT) }
    var formName by remember { mutableStateOf("") }
    var formRegistrationNumber by remember { mutableStateOf("") }
    var formPhoneNumber by remember { mutableStateOf("") }
    var formEmail by remember { mutableStateOf("") }
    var formBranch by remember { mutableStateOf("Computer Science") }
    var formCgpaStr by remember { mutableStateOf("8.0") }
    var formBatchStr by remember { mutableStateOf("2025") }
    var formBacklogsStr by remember { mutableStateOf("0") }

    fun clearForm() {
        formName = ""
        formRegistrationNumber = ""
        formPhoneNumber = ""
        formEmail = ""
        formBranch = "Computer Science"
        formCgpaStr = "8.0"
        formBatchStr = "2025"
        formBacklogsStr = "0"
    }

    fun loadData() {
        scope.launch {
            isLoading = true
            errorMessage = null
            students = repository.getUniversityStudents()
            officers = repository.getPlacementOfficers()
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadData()
    }

    val filteredStudents = remember(students, searchQuery) {
        students.filter { student ->
            student.name.contains(searchQuery, ignoreCase = true) ||
                    student.registrationNumber.contains(searchQuery, ignoreCase = true) ||
                    student.phoneNumber.contains(searchQuery) ||
                    student.branch.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredOfficers = remember(officers, searchQuery) {
        officers.filter { officer ->
            officer.name.contains(searchQuery, ignoreCase = true) ||
                    officer.email.contains(searchQuery, ignoreCase = true) ||
                    officer.phoneNumber.contains(searchQuery)
        }
    }

    val totalStudentsCount = students.size
    val activeStudentsCount = students.count { it.isPlacementRegistered }

    if (showAddBottomSheet) {
        AddUserModalBottomSheet(
            activeCategory = formCategory,
            onCategoryChange = { formCategory = it; errorMessage = null },
            name = formName,
            onNameChange = { formName = it; errorMessage = null },
            registrationNumber = formRegistrationNumber,
            onRegistrationNumberChange = { formRegistrationNumber = it; errorMessage = null },
            phoneNumber = formPhoneNumber,
            onPhoneNumberChange = { formPhoneNumber = it; errorMessage = null },
            email = formEmail,
            onEmailChange = { formEmail = it; errorMessage = null },
            branch = formBranch,
            onBranchChange = { formBranch = it; errorMessage = null },
            cgpaStr = formCgpaStr,
            onCgpaStrChange = { formCgpaStr = it; errorMessage = null },
            batchStr = formBatchStr,
            onBatchStrChange = { formBatchStr = it; errorMessage = null },
            backlogsStr = formBacklogsStr,
            onBacklogsStrChange = { formBacklogsStr = it; errorMessage = null },
            errorMessage = errorMessage,
            onClearForm = { clearForm() },
            onDismiss = { showAddBottomSheet = false; errorMessage = null },
            onSubmit = {
                scope.launch {
                    isLoading = true
                    errorMessage = null
                    val result = if (formCategory == AddUserCategory.STUDENT) {
                        repository.addUniversityStudent(
                            UniversityStudent(
                                name = formName,
                                registrationNumber = formRegistrationNumber,
                                phoneNumber = formPhoneNumber,
                                email = formEmail,
                                branch = formBranch,
                                cgpa = formCgpaStr.toDoubleOrNull() ?: 8.0,
                                graduationYear = formBatchStr.toIntOrNull() ?: 2025,
                                activeBacklogs = formBacklogsStr.toIntOrNull() ?: 0,
                                isPlacementRegistered = false
                            )
                        )
                    } else {
                        repository.addUserByAdminOrOfficer(
                            name = formName,
                            phoneNumber = formPhoneNumber,
                            email = formEmail,
                            role = "PLACEMENT_OFFICER"
                        )
                    }

                    if (result.isSuccess) {
                        clearForm()
                        showAddBottomSheet = false
                        loadData()
                    } else {
                        isLoading = false
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to add user."
                    }
                }
            }
        )
    }

    // Student Detailed View Modal Bottom Sheet
    selectedStudentForDetail?.let { student ->
        StudentDetailModalBottomSheet(
            student = student,
            onDismiss = { selectedStudentForDetail = null },
            onToggleRegistration = { isRegistered ->
                scope.launch {
                    repository.togglePlacementRegistration(student.id, isRegistered)
                    selectedStudentForDetail = null
                    loadData()
                }
            },
            onDelete = {
                scope.launch {
                    repository.deleteUniversityStudent(student.id)
                    selectedStudentForDetail = null
                    loadData()
                }
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddBottomSheet = true },
                containerColor = DarkCharcoal,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null, tint = PrimaryAmberYellow) },
                text = { Text("Add Roster User", color = PrimaryAmberYellow, fontWeight = FontWeight.Bold) }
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
                // Top Executive Header Card (Replaces old top bar)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "University Roster Management",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.3.sp
                                    ),
                                    color = DarkCharcoal
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$activeStudentsCount Placement Activated of $totalStudentsCount Students",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlateGray
                                )
                            }

                            IconButton(onClick = { showAddBottomSheet = true }) {
                                Icon(Icons.Default.PersonAdd, contentDescription = "Add User", tint = DarkCharcoal)
                            }
                        }

                        // Segmented Control Switcher (Students vs Officers)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF1F5F9)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                            ) {
                                // Students Tab
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (activeRosterTab == RosterTab.STUDENTS) DarkCharcoal else Color.Transparent)
                                        .clickable { activeRosterTab = RosterTab.STUDENTS },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.School,
                                            contentDescription = null,
                                            tint = if (activeRosterTab == RosterTab.STUDENTS) PrimaryAmberYellow else MutedSlateGray,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Students (${students.size})",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (activeRosterTab == RosterTab.STUDENTS) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (activeRosterTab == RosterTab.STUDENTS) PrimaryAmberYellow else MutedSlateGray
                                        )
                                    }
                                }

                                // Officers Tab
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (activeRosterTab == RosterTab.OFFICERS) DarkCharcoal else Color.Transparent)
                                        .clickable { activeRosterTab = RosterTab.OFFICERS },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.SupervisorAccount,
                                            contentDescription = null,
                                            tint = if (activeRosterTab == RosterTab.OFFICERS) PrimaryAmberYellow else MutedSlateGray,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Officers (${officers.size})",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (activeRosterTab == RosterTab.OFFICERS) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (activeRosterTab == RosterTab.OFFICERS) PrimaryAmberYellow else MutedSlateGray
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Search Bar Only (No filter chips)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(if (activeRosterTab == RosterTab.STUDENTS) "Search students by name, roll no, phone..." else "Search officers by name, email, phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = DarkCharcoal) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        focusedBorderColor = DarkCharcoal,
                        unfocusedBorderColor = CardBorder,
                        focusedLabelColor = DarkCharcoal
                    )
                )

                AnimatedVisibility(
                    visible = errorMessage != null,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut() + slideOutVertically()
                ) {
                    errorMessage?.let { msg ->
                        Surface(
                            color = ErrorRed.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ErrorRed.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                color = ErrorRed,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (activeRosterTab == RosterTab.STUDENTS) {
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredStudents, key = { it.id }) { student ->
                                CompactStudentHorizontalCard(
                                    student = student,
                                    onClick = { selectedStudentForDetail = student }
                                )
                            }
                        }
                    }
                } else {
                    if (filteredOfficers.isEmpty() && !isLoading) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite)
                        ) {
                            Box(modifier = Modifier.padding(28.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (officers.isEmpty()) "No Placement Officers added yet. Tap + to add." else "No officers match your search.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSlateGray
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredOfficers, key = { it.uid }) { officer ->
                                CompactOfficerHorizontalCard(officer = officer)
                            }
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

// Compact Horizontal Student Card
@Composable
private fun CompactStudentHorizontalCard(
    student: UniversityStudent,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = SoftBlueBg,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = student.registrationNumber.takeLast(3).ifBlank { student.name.take(1).uppercase() },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkCharcoal
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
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
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (student.isPlacementRegistered) SoftGreenBg else Color(0xFFF1F5F9)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (student.isPlacementRegistered) Icons.Default.CheckCircle else Icons.Default.Close,
                        contentDescription = null,
                        tint = if (student.isPlacementRegistered) SuccessGreen else MutedSlateGray,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (student.isPlacementRegistered) "Registered" else "Unregistered",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (student.isPlacementRegistered) SuccessGreen else MutedSlateGray
                    )
                }
            }
        }
    }
}

// Compact Horizontal Officer Card
@Composable
private fun CompactOfficerHorizontalCard(
    officer: UserProfile
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFEF9C3),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.SupervisorAccount,
                            contentDescription = null,
                            tint = Color(0xFF854D0E),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = officer.name.ifBlank { "Placement Officer" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextCharcoal
                    )
                    Text(
                        text = officer.email.ifBlank { officer.phoneNumber },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlateGray
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SoftAmberBg
            ) {
                Text(
                    text = "Placement Officer",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = WarningAmber
                )
            }
        }
    }
}

// Student Detailed View Modal Bottom Sheet with Visual CGPA Progress Bar
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentDetailModalBottomSheet(
    student: UniversityStudent,
    onDismiss: () -> Unit,
    onToggleRegistration: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PureWhite,
        dragHandle = { BottomSheetDefaults.DragHandle(color = DarkCharcoal) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Student Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = DarkCharcoal
                    )
                    Text(
                        text = "Registration Roll No: ${student.registrationNumber.ifBlank { "N/A" }}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MutedSlateGray
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (student.isPlacementRegistered) SoftGreenBg else Color(0xFFF1F5F9)
                ) {
                    Text(
                        text = if (student.isPlacementRegistered) "Placement Active" else "University Only",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (student.isPlacementRegistered) SuccessGreen else MutedSlateGray
                    )
                }
            }

            HorizontalDivider(color = BorderColor)

            // Visualized CGPA Progress Bar Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = OffWhiteBg),
                border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Grade, contentDescription = null, tint = PrimaryAmberYellow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Academic CGPA",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = DarkCharcoal
                            )
                        }

                        Text(
                            text = "${student.cgpa} / 10.0",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (student.cgpa >= 7.5) SuccessGreen else if (student.cgpa >= 6.0) WarningAmber else ErrorRed
                        )
                    }

                    val progressFraction = (student.cgpa / 10.0).coerceIn(0.0, 1.0).toFloat()
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape),
                        color = if (student.cgpa >= 7.5) SuccessGreen else if (student.cgpa >= 6.0) WarningAmber else ErrorRed,
                        trackColor = Color(0xFFE2E8F0)
                    )
                }
            }

            // Academic & Contact Attributes Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailAttributeRow(icon = Icons.Default.School, label = "Department / Branch", value = student.branch)
                DetailAttributeRow(icon = Icons.Default.Badge, label = "Graduation Batch Year", value = student.graduationYear.toString())
                DetailAttributeRow(icon = Icons.Default.Close, label = "Active Backlogs", value = student.activeBacklogs.toString())
                DetailAttributeRow(icon = Icons.Default.Phone, label = "Mobile Phone Number", value = student.phoneNumber)
                DetailAttributeRow(icon = Icons.Default.Email, label = "Email Address", value = student.email.ifBlank { "Not Provided" })
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ErrorRed),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Delete",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = ErrorRed,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Button(
                    onClick = { onToggleRegistration(!student.isPlacementRegistered) },
                    modifier = Modifier
                        .weight(2.2f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (student.isPlacementRegistered) Color(0xFFDC2626) else DarkCharcoal,
                        contentColor = PureWhite
                    )
                ) {
                    Text(
                        text = if (student.isPlacementRegistered) "Deactivate Placement" else "Activate Placement Access",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DetailAttributeRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = OffWhiteBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = DarkCharcoal, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlateGray)
                Text(text = value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = TextCharcoal)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddUserModalBottomSheet(
    activeCategory: AddUserCategory,
    onCategoryChange: (AddUserCategory) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    registrationNumber: String,
    onRegistrationNumberChange: (String) -> Unit,
    phoneNumber: String,
    onPhoneNumberChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    branch: String,
    onBranchChange: (String) -> Unit,
    cgpaStr: String,
    onCgpaStrChange: (String) -> Unit,
    batchStr: String,
    onBatchStrChange: (String) -> Unit,
    backlogsStr: String,
    onBacklogsStrChange: (String) -> Unit,
    errorMessage: String? = null,
    onClearForm: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PureWhite,
        dragHandle = { BottomSheetDefaults.DragHandle(color = DarkCharcoal) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            // Header Row with Clear Option
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Add University Roster Account",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = DarkCharcoal
                )

                if (name.isNotBlank() || phoneNumber.isNotBlank()) {
                    TextButton(onClick = onClearForm) {
                        Text("Clear Form", color = ErrorRed, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ErrorRed.copy(alpha = 0.1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = "Warning", tint = ErrorRed, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = ErrorRed
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Category Segmented Control
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF1F5F9)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                ) {
                    // Student Tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (activeCategory == AddUserCategory.STUDENT) DarkCharcoal else Color.Transparent)
                            .clickable { onCategoryChange(AddUserCategory.STUDENT) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Student",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (activeCategory == AddUserCategory.STUDENT) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (activeCategory == AddUserCategory.STUDENT) PrimaryAmberYellow else MutedSlateGray
                        )
                    }

                    // Officer Tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (activeCategory == AddUserCategory.OFFICER) DarkCharcoal else Color.Transparent)
                            .clickable { onCategoryChange(AddUserCategory.OFFICER) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Placement Officer",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (activeCategory == AddUserCategory.OFFICER) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (activeCategory == AddUserCategory.OFFICER) PrimaryAmberYellow else MutedSlateGray
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Scrollable Form Area taking weight(1f) inside 75% height sheet
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (activeCategory == AddUserCategory.STUDENT)
                        "Students added here are stored in the University Database. You can activate placement registration for them when eligible."
                    else
                        "Placement Officers will be granted Officer Portal access to manage placement drives and student verifications.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlateGray
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Full Name *") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = DarkCharcoal) },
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

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = onPhoneNumberChange,
                    label = { Text("Mobile Phone Number (+91...) *") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = DarkCharcoal) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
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

                OutlinedTextField(
                    value = email,
                    onValueChange = onEmailChange,
                    label = { Text("Email Address") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = DarkCharcoal) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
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

                if (activeCategory == AddUserCategory.STUDENT) {
                    OutlinedTextField(
                        value = registrationNumber,
                        onValueChange = onRegistrationNumberChange,
                        label = { Text("Registration / Roll Number *") },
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

                    OutlinedTextField(
                        value = branch,
                        onValueChange = onBranchChange,
                        label = { Text("Branch / Department") },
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

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = cgpaStr,
                            onValueChange = onCgpaStrChange,
                            label = { Text("CGPA") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = PureWhite,
                                unfocusedContainerColor = PureWhite,
                                focusedBorderColor = DarkCharcoal,
                                unfocusedBorderColor = CardBorder,
                                focusedLabelColor = DarkCharcoal
                            )
                        )

                        OutlinedTextField(
                            value = batchStr,
                            onValueChange = onBatchStrChange,
                            label = { Text("Graduation Year") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = PureWhite,
                                unfocusedContainerColor = PureWhite,
                                focusedBorderColor = DarkCharcoal,
                                unfocusedBorderColor = CardBorder,
                                focusedLabelColor = DarkCharcoal
                            )
                        )
                    }

                    OutlinedTextField(
                        value = backlogsStr,
                        onValueChange = onBacklogsStrChange,
                        label = { Text("Active Backlogs") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onSubmit,
                enabled = name.isNotBlank() && phoneNumber.isNotBlank() && (activeCategory == AddUserCategory.OFFICER || registrationNumber.isNotBlank()),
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
                    text = if (activeCategory == AddUserCategory.STUDENT) "Add Student to Roster" else "Add Placement Officer",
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

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
private fun CompactStudentHorizontalCardPreview() {
    val sampleStudent = UniversityStudent(
        id = "1",
        name = "Alex Johnson",
        registrationNumber = "2022CS1042",
        branch = "Computer Science",
        phoneNumber = "+919876543210",
        email = "alex@univ.edu",
        cgpa = 8.75,
        graduationYear = 2025,
        activeBacklogs = 0,
        isPlacementRegistered = true
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(OffWhiteBg)
            .padding(16.dp)
    ) {
        CompactStudentHorizontalCard(
            student = sampleStudent,
            onClick = {}
        )
    }
}
