package dev.bimbok.start.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.bimbok.start.ui.components.AppIcons
import dev.bimbok.start.ui.components.ConfirmDialog
import dev.bimbok.start.ui.components.StartCard
import dev.bimbok.start.ui.components.StartTopBar
import dev.bimbok.start.ui.settings.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            viewModel.backupData(
                context = context,
                uri = it,
                onSuccess = { Toast.makeText(context, "Backup saved", Toast.LENGTH_SHORT).show() },
                onError = { msg -> Toast.makeText(context, "Backup failed: $msg", Toast.LENGTH_SHORT).show() }
            )
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            viewModel.restoreData(
                context = context,
                uri = it,
                onSuccess = { Toast.makeText(context, "Data restored", Toast.LENGTH_SHORT).show() },
                onError = { msg -> Toast.makeText(context, "Restore failed: $msg", Toast.LENGTH_SHORT).show() }
            )
        }
    }

    if (showDeleteDialog) {
        ConfirmDialog(
            title = "CLEAR ALL DATA",
            message = "This will permanently delete all your tasks and notes. This action cannot be undone.",
            confirmText = "DELETE EVERYTHING",
            onConfirm = {
                viewModel.clearAllData()
                showDeleteDialog = false
                Toast.makeText(context, "All data cleared", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { StartTopBar(title = "SETTINGS") }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { SettingCategory("GENERAL") }
            item {
                SettingRow(
                    icon = Icons.Default.Notifications,
                    title = "Notifications",
                    subtitle = "Manage task reminders and alerts",
                    trailing = {
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { viewModel.setNotificationsEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                            )
                        )
                    }
                )
            }

            item { SettingCategory("DATA") }
            item {
                SettingRow(
                    icon = AppIcons.CloudUpload,
                    title = "Backup Data",
                    subtitle = "Export tasks to a JSON file",
                    onClick = {
                        createDocumentLauncher.launch("start_backup_${System.currentTimeMillis()}.json")
                    }
                )
            }
            item {
                SettingRow(
                    icon = AppIcons.Download,
                    title = "Restore Data",
                    subtitle = "Import tasks from a JSON file",
                    onClick = {
                        openDocumentLauncher.launch(arrayOf("application/json"))
                    }
                )
            }
            item {
                SettingRow(
                    icon = AppIcons.DeleteForever,
                    title = "Clear All Data",
                    subtitle = "Permanently delete all tasks",
                    onClick = { showDeleteDialog = true },
                    isDestructive = true
                )
            }

            item { SettingCategory("ABOUT") }
            item {
                val versionName = remember(context) {
                    runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull() ?: "2.0.0"
                }
                SettingRow(
                    icon = Icons.Default.Info,
                    title = "App Version",
                    subtitle = "$versionName (Material You)",
                    onClick = {}
                )
            }
            item {
                SettingRow(
                    icon = AppIcons.Code,
                    title = "GitHub",
                    subtitle = "View source code & contribute",
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/malevolent-shrine-hq/Start.git"))
                        context.startActivity(intent)
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingCategory(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Black,
        letterSpacing = 2.sp,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 4.dp)
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = {
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }
) {
    StartCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDestructive) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            trailing?.invoke()
        }
    }
}
