package dev.bimbok.start.notifications

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class FocusTimerState(
    val taskId: Long = 0L,
    val taskTitle: String = "",
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val isRunning: Boolean = false
) {
    val isActive: Boolean get() = totalSeconds > 0
    val progress: Float
        get() = if (totalSeconds > 0) (totalSeconds - remainingSeconds).toFloat() / totalSeconds else 0f
}

@Singleton
class FocusTimerManager @Inject constructor(
    private val notificationHelper: NotificationHelper
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(FocusTimerState())
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()

    fun start(taskId: Long, taskTitle: String, minutes: Int = 25) {
        val total = minutes * 60
        _state.value = FocusTimerState(
            taskId = taskId,
            taskTitle = taskTitle,
            totalSeconds = total,
            remainingSeconds = total,
            isRunning = true
        )
        launchTicker()
    }

    fun togglePause() {
        val current = _state.value
        if (!current.isActive) return
        if (current.isRunning) {
            tickerJob?.cancel()
            _state.value = current.copy(isRunning = false)
        } else {
            _state.value = current.copy(isRunning = true)
            launchTicker()
        }
    }

    fun stop() {
        tickerJob?.cancel()
        _state.value = FocusTimerState()
    }

    private fun launchTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (_state.value.isRunning && _state.value.remainingSeconds > 0) {
                delay(1000L)
                val current = _state.value
                if (!current.isRunning) break
                val next = current.remainingSeconds - 1
                if (next <= 0) {
                    val finishedTitle = current.taskTitle
                    _state.value = FocusTimerState()
                    notificationHelper.showSimpleNotification(
                        notificationId = FOCUS_NOTIFICATION_ID,
                        title = "Focus Complete",
                        body = if (finishedTitle.isNotBlank()) "Finished session for '$finishedTitle'" else "Great focus session!"
                    )
                    break
                } else {
                    _state.value = current.copy(remainingSeconds = next)
                }
            }
        }
    }

    companion object {
        private const val FOCUS_NOTIFICATION_ID = 900_002
    }
}
