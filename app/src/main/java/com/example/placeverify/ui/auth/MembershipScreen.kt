package com.example.placeverify.ui.auth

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

data class MembershipItem(val uid: String, val collegeId: String, val name: String, val email: String, val role: String, val status: String, val note: String)
data class MembershipState(val loading: Boolean = false, val message: String = "", val colleges: List<Pair<String,String>> = emptyList(), val requests: List<MembershipItem> = emptyList())
class MembershipViewModel : ViewModel() {
    private val repo = PlaceVerifyRepository()
    private val functions = FirebaseFunctions.getInstance("us-central1")
    private val mutable = MutableStateFlow(MembershipState())
    val state = mutable.asStateFlow()
    fun load(admin: Boolean) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, message = "")
            try {
                val uid = repo.getCurrentUserId() ?: throw IllegalStateException("Sign in required")
                if (admin) {
                    val docs = repo.database().collection("membershipRequests").whereEqualTo("collegeId",repo.collegeId()).limit(100).get(Source.SERVER).await()
                    val requests = docs.documents.map { d -> MembershipItem(d.id,d.getString("collegeId").orEmpty(),d.getString("name").orEmpty(),d.getString("email").orEmpty(),d.getString("requestedRole").orEmpty(),d.getString("status").orEmpty(),d.getString("reviewNote").orEmpty()) }.filter { it.status == "PENDING" || it.status == "PROCESSING" }
                    mutable.value = MembershipState(requests = requests)
                } else {
                    val docs = repo.database().collection("colleges").whereEqualTo("active",true).limit(100).get(Source.SERVER).await()
                    val req = repo.database().collection("membershipRequests").document(uid).get(Source.SERVER).await()
                    val item = if (req.exists()) listOf(MembershipItem(req.id,req.getString("collegeId").orEmpty(),req.getString("collegeName").orEmpty(),"",req.getString("requestedRole").orEmpty(),req.getString("status").orEmpty(),req.getString("reviewNote").orEmpty())) else emptyList()
                    mutable.value = MembershipState(colleges=docs.documents.map { it.id to (it.getString("name") ?: it.id) },requests=item)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = mutable.value.copy(loading=false,message=safeError(e).message) }
        }
    }
    fun submit(collegeId: String, role: String) = action("requestCollegeMembership",mapOf("collegeId" to collegeId,"role" to role),false)
    fun review(uid: String, decision: String, note: String) = action("reviewCollegeMembership",mapOf("uid" to uid,"decision" to decision,"note" to note),true)
    private fun action(name: String, data: Map<String,String>, admin: Boolean) {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading=true,message="")
            try { functions.getHttpsCallable(name).call(data).await(); mutable.value=mutable.value.copy(loading=false); load(admin) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value=mutable.value.copy(loading=false,message=safeError(e).message) }
        }
    }
}

@Composable
fun MembershipScreen(admin: Boolean, onRefreshClaims: () -> Unit = {}, onSignOut: () -> Unit = {}) {
    val model: MembershipViewModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    var college by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("STUDENT") }
    var note by remember { mutableStateOf("") }
    LaunchedEffect(admin) { model.load(admin) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(if (admin) "Membership requests" else "College membership", style=MaterialTheme.typography.headlineSmall)
        if (!admin) Text("Membership and officer access require an administrator's approval. Academic information is self-reported.")
        if (state.loading) com.example.placeverify.ui.components.PVSquareLoader(message = "Processing request...")
        if (state.message.isNotBlank()) Text(state.message, color=MaterialTheme.colorScheme.error)
        if (!admin && state.requests.none { it.status in listOf("PENDING","PROCESSING","APPROVED") }) {
            if (state.colleges.isEmpty()) Text("No colleges are configured. Contact your administrator.")
            state.colleges.forEach { (id,name) -> FilterChip(selected=college==id,onClick={college=id},label={Text(name)}) }
            Row { FilterChip(role=="STUDENT",{role="STUDENT"},label={Text("Student")}); Spacer(Modifier.width(8.dp)); FilterChip(role=="PLACEMENT_OFFICER",{role="PLACEMENT_OFFICER"},label={Text("Officer request")}) }
            Button(enabled=!state.loading && college.isNotBlank(),onClick={model.submit(college,role)}) { Text("Request approval") }
        }
        state.requests.forEach { item ->
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                Text(if (admin) "${item.name} (${item.email})" else item.name)
                Text("Requested: ${item.role.replace('_',' ')} - ${item.status}")
                if (item.note.isNotBlank()) Text("Review note: ${item.note}")
                if (admin) {
                    OutlinedTextField(note,{note=it},label={Text("Review note (required for rejection)")})
                    Row { Button(enabled=!state.loading,onClick={model.review(item.uid,"APPROVE",note)}) { Text(if (item.status=="PROCESSING") "Retry approval" else "Approve") }
                        TextButton(enabled=!state.loading && item.status=="PENDING" && note.isNotBlank(),onClick={model.review(item.uid,"REJECT",note)}) { Text("Reject") } }
                }
            } }
        }
        if (admin && !state.loading && state.requests.isEmpty() && state.message.isBlank()) Text("No pending membership requests.")
        TextButton(enabled=!state.loading,onClick={model.load(admin)}) { Text("Refresh") }
        if (!admin) { TextButton(onClick=onRefreshClaims) { Text("Refresh membership") }; TextButton(onClick=onSignOut) { Text("Sign out") } }
    }
}
