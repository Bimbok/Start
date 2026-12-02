package dev.bimbok.start.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.bimbok.start.LaunchRequest
import dev.bimbok.start.ui.components.FloatingNavigationBar
import dev.bimbok.start.ui.khata.KhataScreen
import dev.bimbok.start.ui.navigation.Screen
import dev.bimbok.start.ui.notes.NotesScreen
import dev.bimbok.start.ui.settings.SettingsScreen
import dev.bimbok.start.ui.todo.TodoScreen

@Composable
fun MainScreen(
    launchRequest: LaunchRequest? = null,
    onConsumeLaunchRequest: () -> Unit = {}
) {
    var currentScreen by rememberSaveable { mutableStateOf(Screen.Tasks) }

    LaunchedEffect(launchRequest) {
        when (launchRequest) {
            is LaunchRequest.NewTask -> currentScreen = Screen.Tasks
            is LaunchRequest.NewNote, is LaunchRequest.SharedNote -> currentScreen = Screen.Notes
            null -> Unit
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = currentScreen,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                },
                label = "screen"
            ) { screen ->
                when (screen) {
                    Screen.Tasks -> TodoScreen(
                        openNewTaskSheet = launchRequest is LaunchRequest.NewTask,
                        onConsumedLaunch = onConsumeLaunchRequest
                    )
                    Screen.Notes -> NotesScreen(
                        launchRequest = launchRequest,
                        onConsumedLaunch = onConsumeLaunchRequest
                    )
                    Screen.Khata -> KhataScreen()
                    Screen.Settings -> SettingsScreen()
                }
            }

            FloatingNavigationBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                currentScreen = currentScreen,
                onNavigate = { currentScreen = it }
            )
        }
    }
}
