package me.abiad.baqala.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ألوان دافئة بسيطة: أخضر محل + خلفية كريمية. خط النظام فقط (لا خطوط مضمّنة).
private val BaqalaColors = lightColorScheme(
    primary = Color(0xFF1B6B3A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9EEDF),
    onPrimaryContainer = Color(0xFF0E3D20),
    secondary = Color(0xFFB7791F),
    background = Color(0xFFFAF7F0),
    surface = Color.White,
    onSurface = Color(0xFF1F2421),
    error = Color(0xFFB3261E),
)

@Composable
fun BaqalaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = BaqalaColors, content = content)
}
