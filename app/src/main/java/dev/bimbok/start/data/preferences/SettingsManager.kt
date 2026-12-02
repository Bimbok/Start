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

    private val _notificationsEnabled = MutableStateFlow(isNotificationsEnabled())
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _digestEnabled = MutableStateFlow(isDigestEnabled())
    val digestEnabled: StateFlow<Boolean> = _digestEnabled.asStateFlow()

    private val _digestHour = MutableStateFlow(prefs.getInt(KEY_DIGEST_HOUR, 8))
    val digestHour: StateFlow<Int> = _digestHour.asStateFlow()

    private val _digestMinute = MutableStateFlow(prefs.getInt(KEY_DIGEST_MINUTE, 0))
    val digestMinute: StateFlow<Int> = _digestMinute.asStateFlow()

    private val _completionHistory = MutableStateFlow(loadHistory())
    val completionHistory: StateFlow<Map<Long, Int>> = _completionHistory.asStateFlow()

    private val _currencySymbol = MutableStateFlow(prefs.getString(KEY_CURRENCY_SYMBOL, "₹") ?: "₹")
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    fun setCurrencySymbol(symbol: String) {
        prefs.edit().putString(KEY_CURRENCY_SYMBOL, symbol).apply()
        _currencySymbol.value = symbol
    }

    fun isNotificationsEnabled(): Boolean = prefs.getBoolean(KEY_NOTIFICATIONS, true)

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
        _notificationsEnabled.value = enabled
    }

    fun isDigestEnabled(): Boolean = prefs.getBoolean(KEY_DIGEST_ENABLED, false)

    fun setDigestEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DIGEST_ENABLED, enabled).apply()
        _digestEnabled.value = enabled
    }

    fun setDigestTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_DIGEST_HOUR, hour)
            .putInt(KEY_DIGEST_MINUTE, minute)
            .apply()
        _digestHour.value = hour
        _digestMinute.value = minute
    }

    fun recordCompletion(epochDay: Long) {
        val updated = loadHistory().toMutableMap()
        updated[epochDay] = (updated[epochDay] ?: 0) + 1
        // Retain only the last 14 days so SharedPreferences stays tiny
        val cutoff = epochDay - 13L
        val pruned = updated.filterKeys { it >= cutoff }
        val encoded = pruned.entries.joinToString(",") { "${it.key}:${it.value}" }
        prefs.edit().putString(KEY_COMPLETION_HISTORY, encoded).apply()
        _completionHistory.value = pruned
    }

    private fun loadHistory(): Map<Long, Int> {
        val raw = prefs.getString(KEY_COMPLETION_HISTORY, "").orEmpty()
        if (raw.isBlank()) return emptyMap()
        return raw.split(',').mapNotNull { entry ->
            val parts = entry.split(':')
            if (parts.size == 2) {
                val day = parts[0].toLongOrNull()
                val count = parts[1].toIntOrNull()
                if (day != null && count != null) day to count else null
            } else null
        }.toMap()
    }

    companion object {
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_DIGEST_ENABLED = "digest_enabled"
        private const val KEY_DIGEST_HOUR = "digest_hour"
        private const val KEY_DIGEST_MINUTE = "digest_minute"
        private const val KEY_COMPLETION_HISTORY = "completion_history"
        private const val KEY_CURRENCY_SYMBOL = "currency_symbol"
    }
}
