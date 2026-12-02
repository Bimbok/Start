package dev.bimbok.start.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsManager @Inject constructor(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val notificationsKey = "notifications_enabled"

    private val _notificationsEnabled = MutableStateFlow(isNotificationsEnabled())
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    fun isNotificationsEnabled(): Boolean = prefs.getBoolean(notificationsKey, true)

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(notificationsKey, enabled).apply()
        _notificationsEnabled.value = enabled
    }
}
