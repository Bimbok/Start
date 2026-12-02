package dev.bimbok.start.ui.settings.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.bimbok.start.data.local.models.BackupJson
import dev.bimbok.start.data.local.models.KhataLedger
import dev.bimbok.start.data.preferences.SettingsManager
import dev.bimbok.start.data.repository.TodoRepository
import dev.bimbok.start.notifications.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: TodoRepository,
    private val settingsManager: SettingsManager,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    val notificationsEnabled: StateFlow<Boolean> = settingsManager.notificationsEnabled
    val digestEnabled: StateFlow<Boolean> = settingsManager.digestEnabled
    val digestHour: StateFlow<Int> = settingsManager.digestHour
    val digestMinute: StateFlow<Int> = settingsManager.digestMinute
    val currencySymbol: StateFlow<String> = settingsManager.currencySymbol

    fun setCurrencySymbol(symbol: String) {
        settingsManager.setCurrencySymbol(symbol)
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.deleteAllData()
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        settingsManager.setNotificationsEnabled(enabled)
    }

    fun setDigestEnabled(enabled: Boolean) {
        settingsManager.setDigestEnabled(enabled)
        if (enabled) {
            notificationHelper.scheduleMorningDigest(digestHour.value, digestMinute.value)
        } else {
            notificationHelper.cancelMorningDigest()
        }
    }

    fun setDigestTime(hour: Int, minute: Int) {
        settingsManager.setDigestTime(hour, minute)
        if (digestEnabled.value) {
            notificationHelper.scheduleMorningDigest(hour, minute)
        }
    }

    fun backupData(context: Context, uri: Uri, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val json = encodeBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(json.toByteArray())
                    } ?: error("Failed to open output stream")
                }
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Unknown error")
            }
        }
    }

    fun shareBackup(context: Context, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val uri = withContext(Dispatchers.IO) {
                    val json = encodeBackupJson()
                    val dir = File(context.cacheDir, "backups").apply { mkdirs() }
                    val file = File(dir, "start_backup.json")
                    file.writeText(json)
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Backup"))
            } catch (e: Exception) {
                onError(e.message ?: "Unknown error")
            }
        }
    }

    fun exportKhataCsv(context: Context, uri: Uri, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val entries = repository.getAllKhataEntriesDirect()
                    val csv = KhataLedger.exportCsv(entries, currencySymbol.value)
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(csv.toByteArray())
                    } ?: error("Failed to open output stream")
                }
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Unknown error")
            }
        }
    }

    fun restoreData(context: Context, uri: Uri, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val json = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        ?: error("Failed to read file")

                    val payload = BackupJson.decode(json)
                    repository.restoreData(
                        tasks = payload.tasks,
                        notes = payload.notes,
                        subTasks = payload.subTasks,
                        khataEntries = payload.khataEntries
                    )
                }
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Unknown error")
            }
        }
    }

    private suspend fun encodeBackupJson(): String = BackupJson.encode(
        tasks = repository.getAllTasksDirect(),
        notes = repository.getAllNotesDirect(),
        subTasks = repository.getAllSubTasksDirect(),
        khataEntries = repository.getAllKhataEntriesDirect()
    )
}
