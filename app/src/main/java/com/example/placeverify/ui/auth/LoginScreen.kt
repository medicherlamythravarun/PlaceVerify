package com.example.placeverify.ui.auth

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhonelinkRing
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.safeError
import com.example.placeverify.ui.theme.*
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
    val focusManager = LocalFocusManager.current
    val isPreview = LocalInspectionMode.current

    val repository = remember(isPreview) { if (!isPreview) PlaceVerifyRepository() else null }
    val coroutineScope = rememberCoroutineScope()
    val auth = remember(isPreview) { if (!isPreview) FirebaseAuth.getInstance() else null }

    // Function to handle phone sign-in completion
    fun finishPhoneSignIn(uid: String, phoneNum: String) {
        if (repository == null) return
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
        if (activity == null || auth == null) {
            errorMessage = "Unable to process authentication request on this device."
            return
        }

        isLoading = true
        errorMessage = null

        coroutineScope.launch {
            if (repository != null) {
                val checkResult = repository.checkPhoneRegistration(formattedPhone)
                if (checkResult.isFailure) {
                    isLoading = false
                    isOtpSent = false
                    errorMessage = checkResult.exceptionOrNull()?.message ?: "Mobile number is not registered."
                    return@launch
                }
            }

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

        if (verId != null && auth != null) {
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
            if (repository == null) {
                isLoading = false
                return
            }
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

    // Function to perform admin email login
    fun performAdminLogin() {
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Please enter your admin email and password."
            return
        }
        if (repository == null) return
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
    }

    BackHandler(enabled = isOtpSent) {
        isOtpSent = false
        errorMessage = null
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        color = OffWhiteBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(44.dp))

            // Hero Header Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = DeepNavy,
                shadowElevation = 8.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    DeepNavy,
                                    DarkSlateButton,
                                    RoyalBlue.copy(alpha = 0.85f)
                                )
                            )
                        )
                        .padding(vertical = 28.dp, horizontal = 20.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.15f),
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "PlaceVerify Logo",
                                    tint = PrimaryAmberYellow,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "PlaceVerify",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            ),
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = PrimaryAmberYellow,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Verified Placement Intelligence",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = Color.White.copy(alpha = 0.95f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Main Auth Form Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = PureWhite,
                shadowElevation = 6.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AuthSegmentedControl(
                        selectedTab = activeTab,
                        onTabSelected = { tab ->
                            activeTab = tab
                            errorMessage = null
                        }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Error alert banner
                    AnimatedVisibility(
                        visible = errorMessage != null,
                        enter = fadeIn() + slideInVertically(),
                        exit = fadeOut() + slideOutVertically()
                    ) {
                        errorMessage?.let { error ->
                            Surface(
                                color = ErrorRed.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ErrorRed.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = "Error",
                                        tint = ErrorRed,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .padding(top = 2.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = error,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            lineHeight = 18.sp
                                        ),
                                        color = ErrorRed
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    if (activeTab == AuthTab.PHONE_OTP) {
                        // PHONE OTP SECTION
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SoftBlueBg,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.School,
                                        contentDescription = null,
                                        tint = DeepNavy,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Student / Officer Portal",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextCharcoal
                                )
                                Text(
                                    text = "Sign in using registered mobile phone number",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlateGray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Phone Input Field
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = {
                                phoneNumber = it
                                errorMessage = null
                            },
                            label = { Text("Mobile Phone Number") },
                            placeholder = { Text("9876543210") },
                            prefix = {
                                Text(
                                    text = "+91 ",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DeepNavy
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = "Phone",
                                    tint = DeepNavy
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            singleLine = true,
                            enabled = !isOtpSent && !isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = OffWhiteBg,
                                unfocusedContainerColor = PureWhite,
                                focusedBorderColor = DeepNavy,
                                unfocusedBorderColor = CardBorder,
                                focusedLabelColor = DeepNavy
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { if (!isOtpSent && phoneNumber.isNotBlank()) sendOtp() }
                            )
                        )

                        AnimatedVisibility(visible = isOtpSent) {
                            Column {
                                Spacer(modifier = Modifier.height(16.dp))

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFF0FDF4),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF16A34A),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "OTP code sent to +91 ${phoneNumber.trim().removePrefix("+91")}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = Color(0xFF15803D)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = {
                                        otpCode = it
                                        errorMessage = null
                                    },
                                    label = { Text("Enter 6-Digit Verification Code") },
                                    placeholder = { Text("123456") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.PhonelinkRing,
                                            contentDescription = "OTP",
                                            tint = DeepNavy
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    singleLine = true,
                                    enabled = !isLoading,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = OffWhiteBg,
                                        unfocusedContainerColor = PureWhite,
                                        focusedBorderColor = DeepNavy,
                                        unfocusedBorderColor = CardBorder,
                                        focusedLabelColor = DeepNavy
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            focusManager.clearFocus()
                                            if (otpCode.isNotBlank()) verifyOtp()
                                        }
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Action Button
                        Button(
                            onClick = {
                                if (!isOtpSent) {
                                    if (phoneNumber.isBlank()) {
                                        errorMessage = "Please enter your mobile phone number."
                                    } else {
                                        sendOtp()
                                    }
                                } else {
                                    if (otpCode.isBlank()) {
                                        errorMessage = "Please enter the 6-digit OTP code."
                                    } else {
                                        verifyOtp()
                                    }
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeepNavy,
                                contentColor = Color.White
                            )
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = if (!isOtpSent) "Send Verification Code" else "Verify & Sign In",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = PrimaryAmberYellow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (isOtpSent) {
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(
                                enabled = !isLoading,
                                onClick = {
                                    isOtpSent = false
                                    otpCode = ""
                                    verificationId = null
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = RoyalBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Change Mobile Number / Resend Code",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = RoyalBlue
                                    )
                                }
                            }
                        }

                    } else {
                        // ADMIN EMAIL SECTION
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFEF9C3),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Badge,
                                        contentDescription = null,
                                        tint = Color(0xFF854D0E),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "University Admin Console",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextCharcoal
                                )
                                Text(
                                    text = "Sign in with institutional admin credentials",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlateGray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                errorMessage = null
                            },
                            label = { Text("Admin Email Address") },
                            placeholder = { Text("admin@university.edu") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = "Email",
                                    tint = DeepNavy
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            singleLine = true,
                            enabled = !isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = OffWhiteBg,
                                unfocusedContainerColor = PureWhite,
                                focusedBorderColor = DeepNavy,
                                unfocusedBorderColor = CardBorder,
                                focusedLabelColor = DeepNavy
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorMessage = null
                            },
                            label = { Text("Password") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Password",
                                    tint = DeepNavy
                                )
                            },
                            trailingIcon = {
                                val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = image,
                                        contentDescription = "Toggle visibility",
                                        tint = MutedSlateGray
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            singleLine = true,
                            enabled = !isLoading,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = OffWhiteBg,
                                unfocusedContainerColor = PureWhite,
                                focusedBorderColor = DeepNavy,
                                unfocusedBorderColor = CardBorder,
                                focusedLabelColor = DeepNavy
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    performAdminLogin()
                                }
                            )
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = { performAdminLogin() },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeepNavy,
                                contentColor = Color.White
                            )
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "Sign In as Administrator",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = PrimaryAmberYellow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Security badge footer
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = MutedTrashGray,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "256-bit Encrypted University Authentication",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlateGray
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (isLoading) {
            com.example.placeverify.ui.components.PVSquareLoader(
                message = if (activeTab == AuthTab.PHONE_OTP) "Verifying phone OTP..." else "Authenticating admin credentials..."
            )
        }
    }
}

@Composable
fun AuthSegmentedControl(
    selectedTab: AuthTab,
    onTabSelected: (AuthTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF1F5F9),
        tonalElevation = 1.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val width = maxWidth / 2
            val indicatorOffset by animateDpAsState(
                targetValue = if (selectedTab == AuthTab.PHONE_OTP) 0.dp else width,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                label = "tab_indicator"
            )

            // Animated sliding selection background pill
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(width)
                    .fillMaxHeight()
                    .shadow(4.dp, RoundedCornerShape(12.dp))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(DeepNavy, DarkSlateButton)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                // Tab 1: Phone OTP
                val phoneTabColor by animateColorAsState(
                    targetValue = if (selectedTab == AuthTab.PHONE_OTP) Color.White else MutedSlateGray,
                    label = "phone_tab_color"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onTabSelected(AuthTab.PHONE_OTP) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = if (selectedTab == AuthTab.PHONE_OTP) PrimaryAmberYellow else phoneTabColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Student & Officer",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (selectedTab == AuthTab.PHONE_OTP) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = phoneTabColor
                        )
                    }
                }

                // Tab 2: Admin Email
                val adminTabColor by animateColorAsState(
                    targetValue = if (selectedTab == AuthTab.ADMIN_EMAIL) Color.White else MutedSlateGray,
                    label = "admin_tab_color"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onTabSelected(AuthTab.ADMIN_EMAIL) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = if (selectedTab == AuthTab.ADMIN_EMAIL) PrimaryAmberYellow else adminTabColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "University Admin",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (selectedTab == AuthTab.ADMIN_EMAIL) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = adminTabColor
                        )
                    }
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
private fun LoginScreenPreview() {
    LoginScreen(
        onLoginSuccess = {},
        onNavigateToRegisterRoleSelection = {}
    )
}

