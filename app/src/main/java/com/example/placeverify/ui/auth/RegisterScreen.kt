package com.example.placeverify.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.UserRole
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.CardBorder
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.theme.ErrorRed
import com.example.placeverify.ui.theme.OffWhiteBg
import com.example.placeverify.ui.theme.PureWhite
import com.example.placeverify.ui.theme.RoyalBlue
import kotlinx.coroutines.launch

@Composable
fun RegisterScreen(
    role: UserRole,
    onRegisterSuccess: (UserRole) -> Unit,
    onBackToLogin: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var college by remember { mutableStateOf("") }
    var registrationNumber by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("") }
    var graduationYear by remember { mutableStateOf("") }
    var cgpa by remember { mutableStateOf("") }
    var backlogs by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val repository = remember { PlaceVerifyRepository() }
    val coroutineScope = rememberCoroutineScope()

    val roleTitle = when (role) {
        UserRole.STUDENT -> "Student Registration"
        UserRole.PLACEMENT_OFFICER -> "Placement Officer Registration"
        UserRole.SUPER_ADMIN -> "Super Admin Registration"
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = OffWhiteBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = roleTitle,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = DeepNavy
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Join the placement network",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            errorMessage?.let { error ->
                Surface(
                    color = ErrorRed.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = ErrorRed,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text("Full Name") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = "Name", tint = RoyalBlue) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = PureWhite,
                    focusedBorderColor = RoyalBlue,
                    unfocusedBorderColor = CardBorder
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    errorMessage = null
                },
                label = { Text("Email Address") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = "Email", tint = RoyalBlue) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = PureWhite,
                    focusedBorderColor = RoyalBlue,
                    unfocusedBorderColor = CardBorder
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = college,
                onValueChange = {
                    college = it
                    errorMessage = null
                },
                label = { Text(if (role == UserRole.STUDENT) "College / Institution" else "University / Organization") },
                leadingIcon = { Icon(Icons.Default.School, contentDescription = "College", tint = RoyalBlue) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = PureWhite,
                    focusedBorderColor = RoyalBlue,
                    unfocusedBorderColor = CardBorder
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(registrationNumber, { registrationNumber = it }, label = { Text("Registration number") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(branch, { branch = it }, label = { Text("Branch") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(graduationYear, { graduationYear = it }, label = { Text("Graduation year") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(cgpa, { cgpa = it }, label = { Text("CGPA (0-10)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(backlogs, { backlogs = it }, label = { Text("Active backlogs") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            Text("Academic details are self-reported; college membership requires separate approval.", style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = null
                },
                label = { Text("Password (min 6 characters)") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "Password", tint = RoyalBlue) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = PureWhite,
                    focusedBorderColor = RoyalBlue,
                    unfocusedBorderColor = CardBorder
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (name.isBlank() || email.isBlank() || password.isBlank() || college.isBlank()) {
                        errorMessage = "Please fill in all registration fields."
                        return@Button
                    }
                    val yearValue = graduationYear.toIntOrNull()
                    val cgpaValue = cgpa.toDoubleOrNull()
                    val backlogValue = backlogs.toIntOrNull()
                    if (registrationNumber.isBlank() || branch.isBlank() || yearValue == null || yearValue !in 1900..2100 || cgpaValue == null || cgpaValue !in 0.0..10.0 || backlogValue == null || backlogValue !in 0..100) {
                        errorMessage = "Enter valid academic details, CGPA and backlog count."
                        return@Button
                    }
                    if (password.length < 6) {
                        errorMessage = "Password must be at least 6 characters long."
                        return@Button
                    }
                    isLoading = true
                    errorMessage = null
                    coroutineScope.launch {
                        val result = repository.registerUser(
                            name = name.trim(),
                            email = email.trim(),
                            pass = password,
                            role = role.name,
                            institution = college.trim(), registrationNumber = registrationNumber.trim(), branch = branch.trim(), graduationYear = yearValue, cgpa = cgpaValue, backlogs = backlogValue
                        )
                        isLoading = false
                        if (result.isSuccess) {
                            onRegisterSuccess(role)
                        } else {
                            errorMessage = "Registration could not be completed. If this account already exists, sign in; if profile setup failed, retry registration with the same credentials."
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Create Account",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(onClick = onBackToLogin) {
                Text(
                    text = "Already have an account? Sign In",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RoyalBlue
                )
            }
        }
    }
}
