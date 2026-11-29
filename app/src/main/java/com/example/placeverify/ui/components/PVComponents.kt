package com.example.placeverify.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.getSecurityLevel
import com.example.placeverify.data.isDeadlineExpired
import com.example.placeverify.ui.theme.*

@Composable
fun PVPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(Spacing.buttonHeight),
        enabled = enabled && !loading,
        shape = ButtonCornerShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = PrimaryText,
            contentColor = PrimaryWhite,
            disabledContainerColor = DisabledSurface,
            disabledContentColor = MutedText
        )
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = PrimaryWhite,
                strokeWidth = 2.dp
            )
        } else {
            Text(text = text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = PrimaryWhite)
        }
    }
}

@Composable
fun PVSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(Spacing.buttonHeight),
        enabled = enabled,
        shape = ButtonCornerShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = PrimaryYellow,
            contentColor = PrimaryText,
            disabledContainerColor = DisabledSurface,
            disabledContentColor = MutedText
        )
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = PrimaryText)
    }
}

@Composable
fun PVOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = PrimaryText
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        enabled = enabled,
        shape = ButtonCornerShape,
        border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(color)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
fun PVTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    errorMessage: String? = null,
    readOnly: Boolean = false,
    singleLine: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            placeholder = { if (placeholder.isNotBlank()) Text(placeholder) },
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            isError = isError,
            readOnly = readOnly,
            singleLine = singleLine,
            shape = InputCornerShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PrimaryText,
                unfocusedBorderColor = BorderColor,
                focusedLabelColor = PrimaryText,
                unfocusedLabelColor = SecondaryText,
                focusedContainerColor = PrimaryWhite,
                unfocusedContainerColor = PrimaryWhite
            )
        )
        if (isError && !errorMessage.isNullOrBlank()) {
            Text(text = errorMessage, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
        }
    }
}

@Composable
fun PVSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search placement drives, companies...",
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MutedText) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = PrimaryText) },
        singleLine = true,
        shape = InputCornerShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PrimaryText,
            unfocusedBorderColor = BorderColor,
            focusedContainerColor = PrimaryWhite,
            unfocusedContainerColor = PrimaryWhite
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PVTopAppBar(
    title: String,
    onMenuClick: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = PrimaryText
            )
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = PrimaryText)
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryYellow)
    )
}

@Composable
fun PVCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color = PrimaryWhite,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardMod = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, CardCornerShape)
            .clickable(onClick = onClick)
    } else {
        modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, CardCornerShape)
    }

    Card(
        modifier = cardMod,
        shape = CardCornerShape,
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun PVStatusChip(
    opportunity: PlacementOpportunity,
    modifier: Modifier = Modifier
) {
    val secLevel = opportunity.getSecurityLevel()
    val isExpired = opportunity.isDeadlineExpired()

    val label = when {
        isExpired -> "Closed"
        secLevel == "GREAT" -> "Great Security"
        secLevel == "MEDIUM" -> "Medium Risk"
        secLevel == "RISKY" -> "Risky"
        else -> "Unverified"
    }

    val bg = when {
        isExpired -> SoftRoseBg
        secLevel == "GREAT" -> SoftGreenBg
        secLevel == "MEDIUM" -> SoftAmberBg
        secLevel == "RISKY" -> SoftRoseBg
        else -> SoftRoseBg
    }

    val color = when {
        isExpired -> ErrorRed
        secLevel == "GREAT" -> SuccessGreen
        secLevel == "MEDIUM" -> WarningAmber
        secLevel == "RISKY" -> ErrorRed
        else -> ErrorRed
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    isExpired -> Icons.Default.Info
                    secLevel == "GREAT" -> Icons.Default.CheckCircle
                    secLevel == "MEDIUM" -> Icons.Default.Warning
                    else -> Icons.Default.ReportProblem
                },
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}

@Composable
fun PVStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier
            .border(1.dp, BorderColor, CardCornerShape)
            .clickable(onClick = onClick),
        shape = CardCornerShape,
        colors = CardDefaults.cardColors(containerColor = PrimaryWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(SoftYellow),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = PrimaryText, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = PrimaryText
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = SecondaryText
            )
        }
    }
}

@Composable
fun PVSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = PrimaryText
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText
                )
            }
        }

        if (!actionText.isNullOrBlank() && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(text = actionText, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = PrimaryText)
            }
        }
    }
}

@Composable
fun PVEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, CardCornerShape),
        shape = CardCornerShape,
        colors = CardDefaults.cardColors(containerColor = PrimaryWhite)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(SoftYellow),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = PrimaryText, modifier = Modifier.size(28.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = SecondaryText
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                PVSecondaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.width(180.dp))
            }
        }
    }
}

@Composable
fun PVConfirmationDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = PrimaryWhite,
        titleContentColor = PrimaryText,
        textContentColor = PrimaryText,
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)) },
        text = { Text(text = message, style = MaterialTheme.typography.bodyMedium, color = SecondaryText) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = ButtonCornerShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) ErrorRed else PrimaryText,
                    contentColor = PrimaryWhite
                )
            ) {
                Text(text = confirmText, fontWeight = FontWeight.Bold, color = PrimaryWhite)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = ButtonCornerShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryText)
            ) {
                Text(text = "Cancel", fontWeight = FontWeight.Bold, color = PrimaryText)
            }
        }
    )
}
