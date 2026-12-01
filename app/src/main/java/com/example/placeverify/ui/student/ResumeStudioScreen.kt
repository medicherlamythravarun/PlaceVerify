package com.example.placeverify.ui.student

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.safeError
import com.example.placeverify.ui.theme.*
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.io.File

private fun renderPdfPageToBitmap(context: Context, pdfBytes: ByteArray, pageIndex: Int = 0): ImageBitmap? {
    return try {
        val file = File(context.cacheDir, "preview_${System.currentTimeMillis()}.pdf")
        file.writeBytes(pdfBytes)
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        if (renderer.pageCount <= 0) {
            pfd.close()
            file.delete()
            return null
        }
        val page = renderer.openPage(pageIndex.coerceIn(0, renderer.pageCount - 1))
        val bitmap = Bitmap.createBitmap(
            (page.width * 1.5f).toInt(),
            (page.height * 1.5f).toInt(),
            Bitmap.Config.ARGB_8888
        )
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        renderer.close()
        pfd.close()
        file.delete()
        bitmap.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumeStudioScreen(
    repository: PlaceVerifyRepository,
    initialDriveId: String = "",
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val functions = remember { FirebaseFunctions.getInstance("us-central1") }

    var drives by remember { mutableStateOf<List<PlacementOpportunity>>(emptyList()) }
    var companyName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var jobDescription by remember { mutableStateOf("") }
    var showCompanies by remember { mutableStateOf(false) }

    var uploadedPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var uploadedFileName by remember { mutableStateOf<String?>(null) }
    var uploadedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    var tailoredPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var tailoredBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var tailoredScore by remember { mutableIntStateOf(0) }
    var originalScore by remember { mutableIntStateOf(0) }
    var matchedSkills by remember { mutableStateOf<List<String>>(emptyList()) }
    var missingSkills by remember { mutableStateOf<List<String>>(emptyList()) }
    var appliedEdits by remember { mutableStateOf<List<String>>(emptyList()) }
    var scoreLabel by remember { mutableStateOf("") }

    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }

    BackHandler(enabled = onBack != null) {
        onBack?.invoke()
    }

    LaunchedEffect(Unit) {
        try {
            drives = repository.getAllCampusDrives()
            drives.find { it.id == initialDriveId }?.let {
                companyName = it.companyName
                role = it.title
                jobDescription = it.description
            }
        } catch (_: Exception) {
            drives = emptyList()
        }
        loading = false
    }

    // PDF Upload Launcher
    val uploadPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                errorMessage = null
                try {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    } ?: throw IllegalStateException("Could not read selected file")

                    if (bytes.size > 2 * 1024 * 1024) throw IllegalStateException("PDF file exceeds 2 MB limit")

                    uploadedPdfBytes = bytes
                    uploadedFileName = "Uploaded_Resume.pdf"
                    uploadedBitmap = renderPdfPageToBitmap(context, bytes)
                    tailoredPdfBytes = null
                    tailoredBitmap = null
                    appliedEdits = emptyList()
                } catch (e: Exception) {
                    errorMessage = safeError(e).message
                } finally {
                    busy = false
                }
            }
        }
    }

    // PDF Download Launcher
    val downloadPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && pendingExportBytes != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(pendingExportBytes!!)
                }
                errorMessage = "AI-Tailored PDF saved successfully!"
            } catch (e: Exception) {
                errorMessage = safeError(e).message
            }
            pendingExportBytes = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top App Bar Navigation if embedded
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DeepNavy)
            }
        }

        // Screen Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DeepNavy),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Psychology, contentDescription = null, tint = PureWhite, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "AI Resume Studio",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Upload PDF → Enter company and job description → Tailor → Preview and download",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite.copy(alpha = 0.8f)
                )
            }
        }

        if (loading || busy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = RoyalBlue)
        }

        errorMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (msg.contains("saved", ignoreCase = true)) SoftGreenBg else SoftRoseBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = if (msg.contains("saved", ignoreCase = true)) SuccessGreen else ErrorRed
                )
            }
        }

        // STEP 1: UPLOAD ORIGINAL PDF RESUME
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "1. Original PDF Resume",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepNavy
                )

                if (uploadedPdfBytes == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(OffWhiteBg)
                            .border(1.5.dp, RoyalBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .clickable { uploadPdfLauncher.launch(arrayOf("application/pdf")) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.UploadFile, contentDescription = "Upload PDF", tint = RoyalBlue, modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Tap to upload your PDF Resume", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DeepNavy)
                            Text("Supports text-based PDF files up to 2 MB", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uploadedFileName ?: "Original_Resume.pdf",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = DeepNavy
                            )
                        }

                        OutlinedButton(
                            onClick = { uploadPdfLauncher.launch(arrayOf("application/pdf")) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Change PDF")
                        }
                    }

                    // Visual PDF Page Preview
                    uploadedBitmap?.let { bmp ->
                        Text("Original PDF Preview:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp),
                            shape = RoundedCornerShape(12.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Original PDF Preview",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // STEP 2: COMPANY AND JOB DESCRIPTION
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("2. Target job", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DeepNavy)
                Text("For on-campus or off-campus applications. Select a suggestion or enter any company.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                ExposedDropdownMenuBox(
                    expanded = showCompanies && companyName.isNotBlank(),
                    onExpandedChange = { showCompanies = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = companyName,
                        onValueChange = {
                            companyName = it
                            showCompanies = true
                            tailoredPdfBytes = null
                        },
                        label = { Text("Company name") },
                        placeholder = { Text("e.g. Amazon") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                    )
                    val suggestions = (drives.map { it.companyName.trim() } + listOf(
                        "Amazon", "Google", "Microsoft", "Meta", "Apple", "Infosys", "TCS", "Wipro", "Accenture"
                    )).filter {
                        it.contains(companyName.trim(), ignoreCase = true)
                    }.distinctBy { it.lowercase() }.take(8)
                    ExposedDropdownMenu(
                        expanded = showCompanies && suggestions.isNotEmpty(),
                        onDismissRequest = { showCompanies = false }
                    ) {
                        suggestions.forEach { suggestion ->
                            DropdownMenuItem(
                                text = { Text(suggestion) },
                                onClick = {
                                    companyName = suggestion
                                    showCompanies = false
                                    val drive = drives.find { it.companyName.equals(suggestion, ignoreCase = true) }
                                    if (drive != null) {
                                        role = drive.title
                                        jobDescription = drive.description
                                    }
                                    tailoredPdfBytes = null
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it; tailoredPdfBytes = null },
                    label = { Text("Job role") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = jobDescription,
                    onValueChange = { jobDescription = it; tailoredPdfBytes = null },
                    label = { Text("Job description") },
                    placeholder = { Text("Paste the full JD here") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 6,
                    maxLines = 12
                )
                Text("Use the exact JD for the application. At least 40 characters required.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
        // STEP 3: AI TAILOR ACTION BUTTON
        Button(
            enabled = !busy && uploadedPdfBytes != null && companyName.trim().length >= 2 && role.trim().length >= 2 && jobDescription.trim().length >= 40,
            onClick = {
                scope.launch {
                    busy = true
                    errorMessage = null
                    try {
                        val base64Pdf = Base64.encodeToString(uploadedPdfBytes!!, Base64.NO_WRAP)
                        val payload = mapOf(
                            "companyName" to companyName.trim(),
                            "role" to role.trim(),
                            "jobDescription" to jobDescription.trim(),
                            "base64Pdf" to base64Pdf
                        )

                        val response = functions.getHttpsCallable("tailorResumeForJob").call(payload).await().getData() as? Map<*, *>
                            ?: throw IllegalStateException("Tailoring returned no result")
                        val tailoredBase64 = response["tailoredPdfBase64"]?.toString().orEmpty()
                        if (tailoredBase64.isBlank()) throw IllegalStateException("Tailored PDF was not returned")
                        val newBytes = Base64.decode(tailoredBase64, Base64.DEFAULT)
                        val analysis = response["analysis"] as? Map<*, *> ?: throw IllegalStateException("ATS analysis was not returned")

                        tailoredPdfBytes = newBytes
                        tailoredBitmap = renderPdfPageToBitmap(context, newBytes)
                        tailoredScore = (analysis["score"] as? Number)?.toInt() ?: throw IllegalStateException("ATS score was not returned")
                        originalScore = (response["originalScore"] as? Number)?.toInt() ?: 0
                        scoreLabel = analysis["label"]?.toString().orEmpty()
                        matchedSkills = (analysis["matchedSkills"] as? List<*>)?.map { it.toString() }.orEmpty()
                        missingSkills = (analysis["missingSkills"] as? List<*>)?.map { it.toString() }.orEmpty()
                        appliedEdits = (response["appliedSuggestions"] as? List<*>)?.mapNotNull {
                            (it as? Map<*, *>)?.get("reason")?.toString()
                        }.orEmpty()
                        errorMessage = null
                    } catch (e: Exception) {
                        errorMessage = if (e is FirebaseFunctionsException && e.code == FirebaseFunctionsException.Code.NOT_FOUND) {
                            "Resume tailoring service is not available on this Firebase project yet. Please contact the app administrator."
                        } else {
                            safeError(e).message
                        }
                    } finally {
                        busy = false
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (tailoredPdfBytes != null) "Re-tailor resume" else "Tailor resume for this job",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }

        // STEP 4: AI TAILORED PDF PREVIEW & DOWNLOAD
        tailoredPdfBytes?.let { bytes ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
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
                        Text(
                            text = "3. AI-Tailored PDF Preview",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DeepNavy
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SoftGreenBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$tailoredScore% estimated alignment",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = SuccessGreen
                                )
                            }
                        }
                    }

                    Text("$scoreLabel. Original: $originalScore%. Target: 85%+ when supported by your real experience; a score above 85 cannot be guaranteed.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    // Evidence and gaps
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Matched skills: ${matchedSkills.joinToString().ifBlank { "None identified" }}", style = MaterialTheme.typography.bodySmall, color = RoyalBlue)
                        Text("Missing skills: ${missingSkills.joinToString().ifBlank { "None identified" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        appliedEdits.forEach { Text("Edit: $it", style = MaterialTheme.typography.bodySmall, color = SuccessGreen) }
                    }

                    // Visual Tailored PDF Preview
                    tailoredBitmap?.let { bmp ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            shape = RoundedCornerShape(12.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "AI-Tailored PDF Preview",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Download New PDF Button
                    Button(
                        onClick = {
                            pendingExportBytes = bytes
                            downloadPdfLauncher.launch("${companyName.replace(" ", "_")}_Tailored_Resume.pdf")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Download", tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Download New Tailored PDF",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
