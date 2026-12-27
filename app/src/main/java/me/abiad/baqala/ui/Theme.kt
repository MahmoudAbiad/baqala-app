package me.abiad.baqala.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * ثيم كامل من لون البذرة الأخضر (هوية المحل)، فاتح وليلي.
 * كل الألوان الخام تعيش هنا فقط؛ الشاشات تستعمل أدوار الثيم حصراً.
 * خط النظام فقط (لا خطوط مضمّنة) مع ارتفاع سطر عربي مريح.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF1B6B3A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EEDF),
    onPrimaryContainer = Color(0xFF0E3D20),
    secondary = Color(0xFF8A5A12),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E3C2),
    onSecondaryContainer = Color(0xFF3D2A05),
    tertiary = Color(0xFF3E6B5C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDE8DC),
    onTertiaryContainer = Color(0xFF12362A),
    background = Color(0xFFFAF7F0),
    onBackground = Color(0xFF1F2421),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F2421),
    surfaceVariant = Color(0xFFE4E7E0),
    onSurfaceVariant = Color(0xFF454C47),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F3EC),
    surfaceContainer = Color(0xFFF0EDE4),
    surfaceContainerHigh = Color(0xFFEAE6DA),
    surfaceContainerHighest = Color(0xFFE4E0D2),
    outline = Color(0xFF6E756E),
    outlineVariant = Color(0xFFC4C9C2),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF2E332F),
    inverseOnSurface = Color(0xFFF2F0E9),
    inversePrimary = Color(0xFF8FD6A6),
    scrim = Color(0xFF000000),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD6A6),
    onPrimary = Color(0xFF07381C),
    primaryContainer = Color(0xFF14532D),
    onPrimaryContainer = Color(0xFFCDEED8),
    secondary = Color(0xFFE4BE7E),
    onSecondary = Color(0xFF3D2A05),
    secondaryContainer = Color(0xFF5A4218),
    onSecondaryContainer = Color(0xFFF6E3C2),
    tertiary = Color(0xFFA3D2BE),
    onTertiary = Color(0xFF12362A),
    tertiaryContainer = Color(0xFF274E40),
    onTertiaryContainer = Color(0xFFCDE8DC),
    background = Color(0xFF121512),
    onBackground = Color(0xFFE2E5E0),
    surface = Color(0xFF171B17),
    onSurface = Color(0xFFE2E5E0),
    surfaceVariant = Color(0xFF3F4740),
    onSurfaceVariant = Color(0xFFC2C9C2),
    surfaceContainerLowest = Color(0xFF0D100D),
    surfaceContainerLow = Color(0xFF1B201B),
    surfaceContainer = Color(0xFF1F251F),
    surfaceContainerHigh = Color(0xFF293029),
    surfaceContainerHighest = Color(0xFF333B34),
    outline = Color(0xFF8A928A),
    outlineVariant = Color(0xFF3F4740),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    inverseSurface = Color(0xFFE2E5E0),
    inverseOnSurface = Color(0xFF2E332F),
    inversePrimary = Color(0xFF1B6B3A),
    scrim = Color(0xFF000000),
)

/** ألوان حالة دلالية لا يغطيها مخطط M3: فاتح/مسكّر ومستعرض الصورة. */
data class BaqalaStatusColors(
    val open: Color,
    val onOpen: Color,
    val closed: Color,
    val onClosed: Color,
    val viewerBackground: Color,
    val onViewer: Color,
    val chipScrim: Color,
)

private val LightStatus = BaqalaStatusColors(
    open = Color(0xFF1E7A3C),
    onOpen = Color(0xFFFFFFFF),
    closed = Color(0xFFB3261E),
    onClosed = Color(0xFFFFFFFF),
    viewerBackground = Color(0xFF000000),
    onViewer = Color(0xFFFFFFFF),
    chipScrim = Color(0x8C000000),
)

private val DarkStatus = BaqalaStatusColors(
    open = Color(0xFF2E9E57),
    onOpen = Color(0xFFFFFFFF),
    closed = Color(0xFFC62828),
    onClosed = Color(0xFFFFFFFF),
    viewerBackground = Color(0xFF000000),
    onViewer = Color(0xFFFFFFFF),
    chipScrim = Color(0x8C000000),
)

val LocalBaqalaStatusColors = staticCompositionLocalOf { LightStatus }

/** سلم خط عربي: ارتفاع سطر أكبر من اللاتيني، بلا تباعد حروف. */
private val BaqalaTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
)

@Composable
fun BaqalaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(
        LocalBaqalaStatusColors provides if (dark) DarkStatus else LightStatus,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = BaqalaTypography,
            content = content,
        )
    }
}
