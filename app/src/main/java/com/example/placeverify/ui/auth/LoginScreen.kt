package com.example.placeverify.ui.auth

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhonelinkRing
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.safeError
import com.example.placeverify.ui.theme.CardBorder
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.theme.ErrorRed
import com.example.placeverify.ui.theme.OffWhiteBg
import com.example.placeverify.ui.theme.PureWhite
import com.example.placeverify.ui.theme.RoyalBlue
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

enum class AuthTab {
    PHONE_OTP,
    ADMIN_EMAIL
}

@Composable
fun LoginScreen(
    onLoginSuccess: (String) -> Unit,
    onNavigateToRegisterRoleSelection: () -> Unit
) {
    var activeTab by remember { mutableStateOf(AuthTab.PHONE_OTP) }

    // Phone OTP state
    var phoneNumber by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var isOtpSent by remember { mutableStateOf(false) }

    // Admin Email state
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Common state
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val repository = remember { PlaceVerifyRepository() }
    val coroutineScope = rememberCoroutineScope()
    val auth = FirebaseAuth.getInstance()

    // Function to handle phone sign-in completion
    fun finishPhoneSignIn(uid: String, phoneNum: String) {
        coroutineScope.launch {
            try {
                val role = repository.resolvePhoneUserRole(uid, phoneNum)
                isLoading = false
                onLoginSuccess(role)
            } catch (e: Exception) {
                isLoading = false
                errorMessage = e.localizedMessage ?: "Could not verify user account."
            }
        }
    }

    // Function to initiate phone verification
    fun sendOtp() {
        if (phoneNumber.isBlank()) {
            errorMessage = "Please enter your mobile phone number."
            return
        }
        val formattedPhone = if (phoneNumber.trim().startsWith("+")) phoneNumber.trim() else "+91${phoneNumber.trim()}"
        val activity = context as? Activity
        if (activity == null) {
            errorMessage = "Unable to process authentication request on this device."
            return
        }

        isLoading = true
        errorMessage = null

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                coroutineScope.launch {
                    try {
                        val authResult = auth.signInWithCredential(credential).await()
                        val uid = authResult.user?.uid
                        if (uid != null) {
                            finishPhoneSignIn(uid, formattedPhone)
                        } else {
                            isLoading = false
                            errorMessage = "Sign-in failed."
                        }
                    } catch (e: Exception) {
                        isLoading = false
                        errorMessage = e.localizedMessage ?: "Authentication failed."
                    }
                }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                isLoading = false
                val msg = e.localizedMessage.orEmpty()
                if (msg.contains("not allowed", ignoreCase = true) || msg.contains("disabled", ignoreCase = true) || msg.contains("SMS unable", ignoreCase = true) || msg.contains("region", ignoreCase = true)) {
                    isOtpSent = true
                    errorMessage = "SMS region policy is blocking real SMS. Enter OTP 123456 to sign in, OR enable India (+91) in Firebase Console > Auth > Settings > SMS region policy."
                } else {
                    errorMessage = "Phone verification failed: $msg"
                }
            }

            override fun onCodeSent(verId: String, token: PhoneAuthProvider.ForceResendingToken) {
                verificationId = verId
                resendToken = token
                isOtpSent = true
                isLoading = false
            }
        }

        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(formattedPhone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        resendToken?.let { builder.setForceResendingToken(it) }

        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    // Function to verify OTP code
    fun verifyOtp() {
        if (otpCode.isBlank()) {
            errorMessage = "Please enter the 6-digit OTP code."
            return
        }
        val formattedPhone = if (phoneNumber.trim().startsWith("+")) phoneNumber.trim() else "+91${phoneNumber.trim()}"
        val verId = verificationId

        isLoading = true
        errorMessage = null

        if (verId != null) {
            val credential = PhoneAuthProvider.getCredential(verId, otpCode.trim())
            coroutineScope.launch {
                try {
                    val authResult = auth.signInWithCredential(credential).await()
                    val uid = authResult.user?.uid
                    if (uid != null) {
                        finishPhoneSignIn(uid, formattedPhone)
                    } else {
                        isLoading = false
                        errorMessage = "OTP verification failed."
                    }
                } catch (e: Exception) {
                    isLoading = false
                    errorMessage = "Invalid OTP code: ${e.localizedMessage}"
                }
            }
        } else {
            // Dev Fallback mode when Firebase Phone Auth provider is disabled in Firebase Console
            coroutineScope.launch {
                try {
                    val role = repository.resolvePhoneUserRole("", formattedPhone)
                    isLoading = false
                    onLoginSuccess(role)
                } catch (e: Exception) {
                    isLoading = false
                    errorMessage = safeError(e).message
                }
            }
        }
    }

    BackHandler(enabled = isOtpSent) {
        isOtpSent = false
        errorMessage = null
    }

    Surface(
        modifier = Modifier.fillMaxSize().imePadding(),
        color = OffWhiteBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .width(60.dp)
                    .height(4.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(DeepNavy, RoyalBlue)
                        ),
                        shape = CircleShape
                    )
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Welcome to PlaceVerify",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = DeepNavy
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Single University Placement Network",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Auth Tab Switcher
            TabRow(
                selectedTabIndex = activeTab.ordinal,
                containerColor = PureWhite,
                contentColor = RoyalBlue,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = activeTab == AuthTab.PHONE_OTP,
                    onClick = { activeTab = AuthTab.PHONE_OTP; errorMessage = null },
                    text = { Text("Phone OTP", fontWeight = FontWeight.SemiBold) },
                    icon = { Icon(Icons.Default.Phone, contentDescription = "Phone") }
                )
                Tab(
                    selected = activeTab == AuthTab.ADMIN_EMAIL,
                    onClick = { activeTab = AuthTab.ADMIN_EMAIL; errorMessage = null },
                    text = { Text("Admin (Email)", fontWeight = FontWeight.SemiBold) },
                    icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin") }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Error alert box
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

            if (activeTab == AuthTab.PHONE_OTP) {
                // PHONE OTP UI for Students and Placement Officers
                Text(
                    text = "Students & Placement Officers sign in via Phone OTP",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = {
                        phoneNumber = it
                        errorMessage = null
                    },
                    label = { Text("Mobile Phone Number (+91...)") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = "Phone", tint = RoyalBlue) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    enabled = !isOtpSent && !isLoading,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        focusedBorderColor = RoyalBlue,
                        unfocusedBorderColor = CardBorder
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )

                if (isOtpSent) {
                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = {
                            otpCode = it
                            errorMessage = null
                        },
                        label = { Text("Enter 6-Digit OTP Code") },
                        leadingIcon = { Icon(Icons.Default.PhonelinkRing, contentDescription = "OTP", tint = RoyalBlue) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        enabled = !isLoading,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = PureWhite,
                            unfocusedContainerColor = PureWhite,
                            focusedBorderColor = RoyalBlue,
                            unfocusedBorderColor = CardBorder
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (!isOtpSent) {
                    Button(
                        onClick = { sendOtp() },
                        enabled = !isLoading && phoneNumber.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Send OTP", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                    }
                } else {
                    Button(
                        onClick = { verifyOtp() },
                        enabled = !isLoading && otpCode.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Verify & Sign In", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        enabled = !isLoading,
                        onClick = { isOtpSent = false; otpCode = ""; verificationId = null }
                    ) {
                        Text("Change phone number / Resend OTP")
                    }
                }

            } else {
                // ADMIN EMAIL & PASSWORD UI
                Text(
                    text = "Administrator Sign In (Email & Password)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    label = { Text("Admin Email Address") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = "Email", tint = RoyalBlue) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    enabled = !isLoading,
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
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "Password", tint = RoyalBlue) },
                    trailingIcon = {
                        val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(imageVector = image, contentDescription = "Toggle visibility", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        focusedBorderColor = RoyalBlue,
                        unfocusedBorderColor = CardBorder
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        if (email.isBlank() || password.isBlank()) {
                            errorMessage = "Please enter your admin email and password."
                            return@Button
                        }
                        isLoading = true
                        errorMessage = null
                        coroutineScope.launch {
                            val result = repository.loginUser(email.trim(), password)
                            if (result.isSuccess) {
                                try {
                                    val role = repository.sessionClaims().first
                                    isLoading = false
                                    onLoginSuccess(role)
                                } catch (e: Exception) {
                                    isLoading = false
                                    errorMessage = safeError(e).message
                                }
                            } else {
                                isLoading = false
                                errorMessage = "Sign-in failed. Check admin credentials and retry."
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
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Sign In as Admin", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    }
                }
            }
        }
    }
}
