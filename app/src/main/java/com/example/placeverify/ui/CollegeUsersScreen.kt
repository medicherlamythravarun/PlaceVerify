package com.example.placeverify.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class CollegeUser(val id: String, val name: String, val email: String, val registration: String, val branch: String, val cgpa: String, val year: String, val backlogs: String, val status: String = "ACTIVE", val syncState: String = "", val desired: String = "", val role: String = "UNKNOWN", val authDisabled: Boolean = false)
data class CollegeUsersState(val loading: Boolean = false, val error: String? = null, val users: List<CollegeUser> = emptyList(), val nextCursor: String = "")
class CollegeUsersViewModel : ViewModel() {
    private val repo=PlaceVerifyRepository()
    private val mutable=MutableStateFlow(CollegeUsersState())
    val state=mutable.asStateFlow()
    fun load(admin: Boolean, cursor: String = "", search: String = "", role: String = "ALL", status: String = "ALL") { if (mutable.value.loading) return; viewModelScope.launch {
        val previous = if (cursor.isNotBlank()) mutable.value.users else emptyList()
        mutable.value=CollegeUsersState(loading=true, users=previous)
        try {
            if (admin) {
                val result=FirebaseFunctions.getInstance("us-central1").getHttpsCallable("listCollegeAccounts").call(mapOf("cursor" to cursor,"search" to search,"role" to role,"status" to status)).await().getData() as Map<*, *>
                val users=(result["users"] as? List<*>)?.mapNotNull { it as? Map<*, *> }?.map { d ->
                    fun field(key: String) = d[key]?.toString().orEmpty()
                    CollegeUser(field("id"),field("name"),field("email"),field("registration"),field("branch"),field("cgpa"),field("year"),field("backlogs"),field("status"),field("syncState"),field("desired"),field("role"),d["authDisabled"] == true)
                }.orEmpty()
                mutable.value=CollegeUsersState(users=previous+users,nextCursor=result["nextCursor"]?.toString().orEmpty())
            } else {
                val docs=repo.database().collection("users").whereEqualTo("collegeId",repo.collegeId()).limit(100).get(Source.SERVER).await()
                val users=docs.documents.map { d -> CollegeUser(d.id,d.getString("name").orEmpty(),d.getString("email").orEmpty(),d.getString("registrationNumber").orEmpty(),d.getString("branch").orEmpty(),d.get("cgpa")?.toString().orEmpty(),d.get("graduationYear")?.toString().orEmpty(),d.get("activeBacklogs")?.toString().orEmpty()) }
                mutable.value=CollegeUsersState(users=users)
            }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { mutable.value=CollegeUsersState(error=safeError(e).message, users=previous, nextCursor=cursor) }
    } }
    fun setStatus(uid: String, status: String, reason: String) { if (mutable.value.loading) return; viewModelScope.launch {
        mutable.value=mutable.value.copy(loading=true,error=null)
        try { FirebaseFunctions.getInstance("us-central1").getHttpsCallable("setAccountStatus").call(mapOf("uid" to uid,"status" to status,"reason" to reason)).await(); mutable.value=mutable.value.copy(loading=false); load(true) }
        catch (e: CancellationException) { throw e } catch (e: Exception) { mutable.value=mutable.value.copy(loading=false,error=safeError(e).message) }
    } }
}
@Composable
fun CollegeUsersScreen(admin: Boolean = false) {
    val model: CollegeUsersViewModel=viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<CollegeUser?>(null) }
    var query by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("ALL") }
    var status by remember { mutableStateOf("ALL") }
    var auditUser by remember { mutableStateOf<CollegeUser?>(null) }
    var auditText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf("") }
    LaunchedEffect(admin) { model.load(admin) }
    selected?.let { user -> AlertDialog(onDismissRequest={selected=null}, title={Text(if (user.syncState in listOf("PROCESSING", "FAILED")) "Retry account update" else if (user.status=="SUSPENDED") "Reactivate account" else "Suspend account")}, text={Column { Text("${user.name}: provide a reason. Protected administrators cannot be changed here."); OutlinedTextField(reason,{reason=it},label={Text("Reason")}) }}, confirmButton={Button(enabled=reason.isNotBlank() && !state.loading,onClick={model.setStatus(user.id,if (user.syncState in listOf("PROCESSING", "FAILED")) user.desired else if (user.status=="SUSPENDED") "ACTIVE" else "SUSPENDED",reason); selected=null; reason=""}) {Text("Confirm")}}, dismissButton={TextButton(onClick={selected=null}) {Text("Cancel")}}) }
    auditUser?.let { user -> AlertDialog(onDismissRequest={auditUser=null},title={Text("Account history: ${user.name}")},text={Text(auditText)},confirmButton={TextButton(onClick={auditUser=null}) {Text("Close")}}) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("College profiles",style=MaterialTheme.typography.headlineSmall)
        Text(if (admin) "Search and filters are applied by the college-scoped backend. Load more to scan additional accounts." else "Academic details are self-reported. Showing up to 100 profiles.")
        if (admin) {
            OutlinedTextField(query,{query=it},label={Text("Search name or email")},modifier=Modifier.fillMaxWidth(),singleLine=true)
            Row { listOf("ALL","STUDENT","PLACEMENT_OFFICER","SUPER_ADMIN").forEach { option -> TextButton(onClick={role=option}) { Text(if(role==option) "[$option]" else option, style=MaterialTheme.typography.labelSmall) } } }
            Row { listOf("ALL","ACTIVE","SUSPENDED").forEach { option -> TextButton(onClick={status=option}) { Text(if(status==option) "[$option]" else option) } } }
            Button(enabled=!state.loading,onClick={model.load(true,"",query,role,status)}) { Text("Search accounts") }
        }
        if (state.loading) CircularProgressIndicator()
        state.error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
        TextButton(enabled=!state.loading,onClick={model.load(admin,"",query,role,status)}) { Text("Refresh") }
        if (!state.loading && state.error==null && state.users.isEmpty()) Text("No college profiles found.")
        if (admin && state.nextCursor.isNotBlank()) TextButton(enabled=!state.loading,onClick={model.load(true,state.nextCursor,query,role,status)}) { Text("Load more accounts") }
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(state.users,key={it.id}) { user -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
            Text(user.name,style=MaterialTheme.typography.titleMedium); Text(user.email)
            if (admin) { Text("Role: ${user.role} | Account: ${user.status} | Auth disabled: ${user.authDisabled} | Sync: ${user.syncState.ifBlank { "No control record" }}"); TextButton(onClick={ auditUser=user; auditText="Loading?"; scope.launch { try { val data=FirebaseFunctions.getInstance("us-central1").getHttpsCallable("getAccountAudit").call(mapOf("uid" to user.id)).await().getData() as Map<*, *>; val events=(data["events"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty(); auditText=if(events.isEmpty()) "No audit events." else events.joinToString("\n\n") { "${it["at"]}: ${it["action"]} ${it["desired"] ?: ""}\nReason: ${it["reason"] ?: ""}\nActor: ${it["actor"] ?: ""}" } } catch (e: CancellationException) { throw e } catch(e: Exception) { auditText=safeError(e).message } } }) { Text("Account history") }; TextButton(enabled=!state.loading,onClick={selected=user}) { Text(if (user.status=="SUSPENDED") "Reactivate / retry" else "Suspend / retry") } }
            Text("Registration: ${user.registration.ifBlank { "Unavailable" }} | Branch: ${user.branch.ifBlank { "Unavailable" }}")
            Text("CGPA: ${user.cgpa.ifBlank { "Unavailable" }} | Year: ${user.year.ifBlank { "Unavailable" }} | Backlogs: ${user.backlogs.ifBlank { "Unavailable" }}")
        } } } }
    }
}
