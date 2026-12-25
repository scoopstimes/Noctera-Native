package com.januplatforms.noctera.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.januplatforms.noctera.data.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.januplatforms.noctera.R

/** Mode tampilan saat ini; ditulis oleh [LyytzyTheme]. Token warna di bawah membacanya, sehingga UI ikut tersusun ulang. */
object Pal {
    var light by mutableStateOf(false)
}

private fun pick(dark: Long, light: Long) = Color(if (Pal.light) light else dark)

// Token desain: sama dengan :root di style.css versi web (gelap) + varian terang.
val Bg get() = pick(0xFF080808, 0xFFF2F2F5)
val Bg2 get() = pick(0xFF101010, 0xFFEAEAEE)
val Surface1 get() = pick(0xFF111111, 0xFFFFFFFF)
val Surface2 get() = pick(0xFF1A1A1A, 0xFFFFFFFF)
val Surface3 get() = pick(0xFF262626, 0xFFE3E3E8)
val Surface get() = pick(0x0BFFFFFF, 0x0A000000)   // rgba(255,255,255,.045)
val Glass get() = pick(0x0EFFFFFF, 0x0D000000)     // rgba(255,255,255,.055)
val Text2 get() = pick(0xFFA1A1A1, 0xFF5B5B63)
val Muted get() = pick(0xFF666666, 0xFF8E8E96)
val Line get() = pick(0x1FFFFFFF, 0x1F000000)      // rgba(255,255,255,.12)
val Hi get() = pick(0xFFF5F5F5, 0xFF111113)
/** Warna isi di atas [Fg]/[Hi] (teks pada tombol solid). */
val Ink get() = pick(0xFF0A0A0A, 0xFFFFFFFF)
/** Warna utama teks & ikon, juga isi tombol solid. */
val Fg get() = pick(0xFFFFFFFF, 0xFF0A0A0A)
/** Pasangan gradasi [Fg] untuk tombol solid. */
val Fg2 get() = pick(0xFFD6D6D6, 0xFF3C3C42)
/** Varian tetap-gelap untuk layar pemutar & lirik, yang selalu berlatar gelap di kedua mode. */
val DText2 = Color(0xFFA1A1A1)
val DMuted = Color(0xFF666666)
val DInk = Color(0xFF0A0A0A)
/** Sorotan tipis di atas permukaan: putih di mode gelap, hitam di mode terang. [a] = 0..1. */
fun hl(a: Float) = if (Pal.light) Color.Black.copy(alpha = a * .45f) else Color.White.copy(alpha = a)

@OptIn(ExperimentalTextApi::class)
val Outfit = FontFamily(
    listOf(400, 500, 600, 700, 800, 900).map { w ->
        Font(R.font.outfit, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private fun scheme(): ColorScheme {
    val c = if (Pal.light) lightColorScheme() else darkColorScheme()
    return c.copy(
        primary = Fg, onPrimary = Ink,
        secondary = Fg2, onSecondary = Ink,
        background = Bg, onBackground = Fg,
        surface = Bg, onSurface = Fg,
        surfaceVariant = Surface2, onSurfaceVariant = Text2,
        surfaceContainer = Surface1, surfaceContainerHigh = Surface2, surfaceContainerHighest = Surface3,
        secondaryContainer = Surface3, onSecondaryContainer = Fg,
        outline = Line, outlineVariant = Line,
    )
}

private fun outfitTypography(): Typography {
    val t = Typography()
    fun s(x: TextStyle, weight: FontWeight) = x.copy(fontFamily = Outfit, fontWeight = weight)
    return t.copy(
        displayLarge = s(t.displayLarge, FontWeight.Bold),
        displayMedium = s(t.displayMedium, FontWeight.Bold),
        displaySmall = s(t.displaySmall, FontWeight.SemiBold),
        headlineLarge = s(t.headlineLarge, FontWeight.Bold),
        headlineMedium = s(t.headlineMedium, FontWeight.SemiBold),
        headlineSmall = s(t.headlineSmall, FontWeight.SemiBold),
        titleLarge = s(t.titleLarge, FontWeight.SemiBold),
        titleMedium = s(t.titleMedium, FontWeight.SemiBold),
        titleSmall = s(t.titleSmall, FontWeight.Medium),
        bodyLarge = s(t.bodyLarge, FontWeight.Medium),
        bodyMedium = s(t.bodyMedium, FontWeight.Medium),
        bodySmall = s(t.bodySmall, FontWeight.Normal),
        labelLarge = s(t.labelLarge, FontWeight.SemiBold),
        labelMedium = s(t.labelMedium, FontWeight.Medium),
        labelSmall = s(t.labelSmall, FontWeight.Medium),
    )
}

/** Tema: gelap monokrom (bawaan), terang, atau mengikuti sistem (lihat Settings.theme). */
@Composable
fun LyytzyTheme(content: @Composable () -> Unit) {
    val mode by Settings.theme.collectAsState()
    val light = mode == 1 || (mode == 0 && !isSystemInDarkTheme())
    if (Pal.light != light) Pal.light = light
    MaterialTheme(colorScheme = scheme(), typography = outfitTypography(), content = content)
}
