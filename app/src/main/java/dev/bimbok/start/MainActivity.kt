package dev.bimbok.start

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import dev.bimbok.start.ui.MainScreen
import dev.bimbok.start.ui.theme.StartTheme

sealed interface LaunchRequest {
    data object NewTask : LaunchRequest
    data object NewNote : LaunchRequest
    data class SharedNote(val title: String, val content: String) : LaunchRequest
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var launchRequest by mutableStateOf<LaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        launchRequest = parseIntent(intent)

        setContent {
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            StartTheme {
                MainScreen(
                    launchRequest = launchRequest,
                    onConsumeLaunchRequest = { launchRequest = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchRequest = parseIntent(intent)
    }

    private fun parseIntent(intent: Intent?): LaunchRequest? {
        if (intent == null) return null
        return when (intent.action) {
            ACTION_NEW_TASK -> LaunchRequest.NewTask
            ACTION_NEW_NOTE -> LaunchRequest.NewNote
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
                val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim()
                if (text.isNotEmpty() || subject.isNotEmpty()) {
                    LaunchRequest.SharedNote(title = subject, content = text)
                } else {
                    null
                }
            }
            else -> null
        }
    }

    companion object {
        const val ACTION_NEW_TASK = "dev.bimbok.start.ACTION_NEW_TASK"
        const val ACTION_NEW_NOTE = "dev.bimbok.start.ACTION_NEW_NOTE"
    }
}
