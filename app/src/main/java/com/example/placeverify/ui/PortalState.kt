package com.example.placeverify.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.placeverify.data.*
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.components.PVSquareLoader
import com.example.placeverify.ui.theme.*
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data object Empty : LoadState<Nothing>
    data class Success<T>(val data: T) : LoadState<T>
    data class Error(val message: String, val unauthorized: Boolean = false) : LoadState<Nothing>
}

fun safeError(error: Throwable): LoadState.Error = when (error) {
    is FirebaseNetworkException -> LoadState.Error("Network unavailable. Check your connection and retry.")
    is FirebaseAuthException -> LoadState.Error(error.message?.ifBlank { null } ?: "Your session could not be authenticated. Sign in again.", true)
    is FirebaseFirestoreException -> when (error.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> LoadState.Error("You do not have permission to access this data.", true)
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> LoadState.Error("Your session has expired. Sign in again.", true)
        FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> LoadState.Error("The service is unavailable. Check your connection and retry.")
        FirebaseFirestoreException.Code.INVALID_ARGUMENT, FirebaseFirestoreException.Code.DATA_LOSS -> LoadState.Error(error.message?.ifBlank { null } ?: "The data could not be read. Contact support.")
        else -> LoadState.Error(error.message?.ifBlank { null } ?: "Unable to load data. Please retry.")
    }
    is FirebaseFunctionsException -> when (error.code) {
        FirebaseFunctionsException.Code.PERMISSION_DENIED, FirebaseFunctionsException.Code.UNAUTHENTICATED -> LoadState.Error("You do not have permission to perform this action.", true)
        FirebaseFunctionsException.Code.INVALID_ARGUMENT -> LoadState.Error(error.message?.ifBlank { null } ?: "Check the information entered and try again.")
        FirebaseFunctionsException.Code.FAILED_PRECONDITION -> LoadState.Error(error.message?.ifBlank { null } ?: "This item may already have been reviewed. Refresh and try again.")
        FirebaseFunctionsException.Code.UNAVAILABLE, FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> LoadState.Error("The service is unavailable. Check your connection and retry.")
        else -> LoadState.Error(error.message?.ifBlank { null } ?: "The action could not be completed. Please retry.")
    }
    is IllegalArgumentException -> LoadState.Error(error.message?.ifBlank { null } ?: "Invalid data entered. Please check all fields.")
    is IllegalStateException -> LoadState.Error(error.message?.ifBlank { null } ?: "Your session or college membership is unavailable. Sign in again or contact an administrator.", true)
    else -> LoadState.Error(error.message?.ifBlank { null } ?: "Unable to process action. Please retry.")
}

class PortalViewModel : ViewModel() {
    private val repo = PlaceVerifyRepository()

    private val _opportunities = MutableStateFlow<LoadState<List<PlacementOpportunity>>>(LoadState.Loading)
    val opportunities: StateFlow<LoadState<List<PlacementOpportunity>>> = _opportunities

    private val _applications = MutableStateFlow<LoadState<List<ApplicationItem>>>(LoadState.Loading)
    val applications: StateFlow<LoadState<List<ApplicationItem>>> = _applications

    private val _notifications = MutableStateFlow<LoadState<List<NotificationItem>>>(LoadState.Loading)
    val notifications: StateFlow<LoadState<List<NotificationItem>>> = _notifications

    private val _reports = MutableStateFlow<LoadState<List<MisinformationReport>>>(LoadState.Loading)
    val reports: StateFlow<LoadState<List<MisinformationReport>>> = _reports

    private val _requests = MutableStateFlow<LoadState<List<VerificationRequest>>>(LoadState.Loading)
    val requests: StateFlow<LoadState<List<VerificationRequest>>> = _requests

    private val _profile = MutableStateFlow<LoadState<UserProfile>>(LoadState.Loading)
    val profile: StateFlow<LoadState<UserProfile>> = _profile

    private var oppJob: Job? = null
    private var appJob: Job? = null
    private var notifJob: Job? = null
    private var reportJob: Job? = null
    private var requestJob: Job? = null

    fun opportunities(student: Boolean, force: Boolean = false) {
        if (!force && oppJob?.isActive == true) return
        oppJob?.cancel()
        oppJob = viewModelScope.launch(Dispatchers.IO) {
            if (_opportunities.value !is LoadState.Success) {
                _opportunities.value = LoadState.Loading
            }
            repo.getOpportunitiesFlow(student)
                .catch { e -> _opportunities.value = safeError(e) }
                .collect { list ->
                    _opportunities.value = if (list.isEmpty()) LoadState.Empty else LoadState.Success(list)
                }
        }
    }

    fun applications(force: Boolean = false) {
        if (!force && appJob?.isActive == true) return
        appJob?.cancel()
        appJob = viewModelScope.launch(Dispatchers.IO) {
            if (_applications.value !is LoadState.Success) {
                _applications.value = LoadState.Loading
            }
            repo.getApplicationsFlow()
                .catch { e -> _applications.value = safeError(e) }
                .collect { list ->
                    _applications.value = if (list.isEmpty()) LoadState.Empty else LoadState.Success(list)
                }
        }
    }

    fun notifications(force: Boolean = false) {
        if (!force && notifJob?.isActive == true) return
        notifJob?.cancel()
        notifJob = viewModelScope.launch(Dispatchers.IO) {
            if (_notifications.value !is LoadState.Success) {
                _notifications.value = LoadState.Loading
            }
            repo.getNotificationsFlow()
                .catch { e -> _notifications.value = safeError(e) }
                .collect { list ->
                    _notifications.value = if (list.isEmpty()) LoadState.Empty else LoadState.Success(list)
                }
        }
    }

    fun reports(force: Boolean = false) {
        if (!force && reportJob?.isActive == true) return
        reportJob?.cancel()
        reportJob = viewModelScope.launch(Dispatchers.IO) {
            if (_reports.value !is LoadState.Success) {
                _reports.value = LoadState.Loading
            }
            repo.getReportsFlow()
                .catch { e -> _reports.value = safeError(e) }
                .collect { list ->
                    _reports.value = if (list.isEmpty()) LoadState.Empty else LoadState.Success(list)
                }
        }
    }

    fun requests(force: Boolean = false) {
        if (!force && requestJob?.isActive == true) return
        requestJob?.cancel()
        requestJob = viewModelScope.launch(Dispatchers.IO) {
            if (_requests.value !is LoadState.Success) {
                _requests.value = LoadState.Loading
            }
            repo.getRequestsFlow()
                .catch { e -> _requests.value = safeError(e) }
                .collect { list ->
                    _requests.value = if (list.isEmpty()) LoadState.Empty else LoadState.Success(list)
                }
        }
    }

    fun profile(force: Boolean = false) {
        if (!force && _profile.value is LoadState.Success) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val p = repo.getCurrentUserProfile() ?: throw IllegalStateException("Profile unavailable")
                _profile.value = LoadState.Success(p)
            } catch (e: Exception) {
                _profile.value = safeError(e)
            }
        }
    }
}

@Composable
fun <T> LoadContent(state: LoadState<List<T>>, onRetry: () -> Unit, content: @Composable (List<T>) -> Unit) {
    when (state) {
        LoadState.Loading -> PVSquareLoader()
        LoadState.Empty -> content(emptyList())
        is LoadState.Success -> content(state.data)
        is LoadState.Error -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = DarkCharcoal)) {
                Text("Retry", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
