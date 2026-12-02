package dev.bimbok.start.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import dev.bimbok.start.ui.components.AppIcons

enum class Screen(val label: String, val icon: ImageVector) {
    Tasks("Tasks", AppIcons.Checklist),
    Notes("Notes", AppIcons.Description),
    Khata("Khata", AppIcons.Wallet),
    Settings("Settings", Icons.Default.Settings)
}
