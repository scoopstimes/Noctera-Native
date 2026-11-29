package id.lyytzy.music.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import id.lyytzy.music.R

// Token desain: sama dengan :root di style.css versi web.
val Bg = Color(0xFF080808)
val Bg2 = Color(0xFF101010)
val Surface1 = Color(0xFF111111)
val Surface2 = Color(0xFF1A1A1A)
val Surface3 = Color(0xFF262626)
val Surface = Color(0x0BFFFFFF)   // rgba(255,255,255,.045)
val Glass = Color(0x0EFFFFFF)     // rgba(255,255,255,.055)
val Text2 = Color(0xFFA1A1A1)
val Muted = Color(0xFF666666)
val Line = Color(0x1FFFFFFF)      // rgba(255,255,255,.12)
val Hi = Color(0xFFF5F5F5)
val Ink = Color(0xFF0A0A0A)

@OptIn(ExperimentalTextApi::class)
val Outfit = FontFamily(
    listOf(300, 400, 500, 600, 700, 800).map { w ->
        Font(R.font.outfit, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private val Scheme = darkColorScheme(
    primary = Color.White, onPrimary = Ink,
    secondary = Color(0xFFD6D6D6), onSecondary = Ink,
    background = Bg, onBackground = Color.White,
    surface = Bg, onSurface = Color.White,
    surfaceVariant = Surface2, onSurfaceVariant = Text2,
    surfaceContainer = Surface1, surfaceContainerHigh = Surface2, surfaceContainerHighest = Surface3,
    secondaryContainer = Surface3, onSecondaryContainer = Color.White,
    outline = Line, outlineVariant = Line,
)

private fun outfitTypography(): Typography {
    val t = Typography()
    fun s(x: androidx.compose.ui.text.TextStyle) = x.copy(fontFamily = Outfit)
    return t.copy(
        displayLarge = s(t.displayLarge), displayMedium = s(t.displayMedium), displaySmall = s(t.displaySmall),
        headlineLarge = s(t.headlineLarge), headlineMedium = s(t.headlineMedium), headlineSmall = s(t.headlineSmall),
        titleLarge = s(t.titleLarge), titleMedium = s(t.titleMedium), titleSmall = s(t.titleSmall),
        bodyLarge = s(t.bodyLarge), bodyMedium = s(t.bodyMedium), bodySmall = s(t.bodySmall),
        labelLarge = s(t.labelLarge), labelMedium = s(t.labelMedium), labelSmall = s(t.labelSmall),
    )
}

/** Aplikasi selalu gelap (monokrom), sama seperti versi web. */
@Composable
fun LyytzyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = outfitTypography(), content = content)
}
