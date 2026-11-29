package id.lyytzy.music.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF080808)
val Surface1 = Color(0xFF111111)
val Surface2 = Color(0xFF1A1A1A)
val Surface3 = Color(0xFF262626)
val Text2 = Color(0xFFA1A1A1)
val Muted = Color(0xFF666666)
val Line = Color(0x1FFFFFFF)

private val Scheme = darkColorScheme(
    primary = Color.White, onPrimary = Color(0xFF0A0A0A),
    secondary = Color(0xFFD6D6D6), onSecondary = Color(0xFF0A0A0A),
    background = Bg, onBackground = Color.White,
    surface = Bg, onSurface = Color.White,
    surfaceVariant = Surface2, onSurfaceVariant = Text2,
    surfaceContainer = Surface1, surfaceContainerHigh = Surface2, surfaceContainerHighest = Surface3,
    secondaryContainer = Surface3, onSecondaryContainer = Color.White,
    outline = Line, outlineVariant = Line,
)

/** Aplikasi memang selalu gelap (monokrom), sama seperti versi web. */
@Composable
fun LyytzyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
