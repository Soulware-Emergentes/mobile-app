package com.soulware.sgt.shared.presentation.components

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Draws the status bar's icons light, over sgt's navy headers, or dark, over white ones. Every
 * screen says which it needs, since the app draws behind the status bar edge to edge.
 */
@Composable
fun StatusBarIcons(light: Boolean) {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    SideEffect {
        WindowCompat.getInsetsController(activity.window, view).isAppearanceLightStatusBars = !light
    }
}
