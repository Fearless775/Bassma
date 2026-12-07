package com.bassma.attendance

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object C {
    val Bg = Color(0xFF0C0A0E)
    val Bg2 = Color(0xFF1C140F)
    val Stone = Color(0xFF241F1D)
    val StoneHi = Color(0xFF332C28)
    val Gold = Color(0xFFE9B949)
    val Text = Color(0xFFF4EAD5)
    val Muted = Color(0xFF9C917E)
    val Green = Color(0xFF4ADE80)
    val Amber = Color(0xFFFFA23A)
    val Sky = Color(0xFF38BDF8)
    val Red = Color(0xFFF43F5E)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.Gold,
            onPrimary = Color.Black,
            background = C.Bg,
            onBackground = C.Text,
            surface = C.Stone,
            onSurface = C.Text,
            surfaceVariant = C.StoneHi,
            onSurfaceVariant = C.Muted,
            outline = C.Muted
        ),
        content = content
    )
}
