package com.januplatforms.noctera.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.januplatforms.noctera.data.Settings
import kotlin.math.cos
import kotlin.math.sin

// Gerak: kurva "--ease: cubic-bezier(.22,1.2,.36,1)" di web = pegas dengan sedikit overshoot.
private fun <T> eased() = spring<T>(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)

/**
 * Efek Liquid Glass ala iOS / Apple Music:
 * Latar kaca semi-transparan, pantulan cahaya diagonal (refraction),
 * garis tepi spekular gradasi, highlight atas, dan bayangan lembut.
 */
fun Modifier.liquid(shape: Shape, borderColor: Color = Line, rim: Boolean = true): Modifier {
    val baseBg = if (Pal.light) Color(0xC2F6F6FA) else Color(0xA8141418)
    val glassSheen = if (Pal.light) {
        Brush.linearGradient(
            0f to Color(0x66FFFFFF),
            0.35f to Color(0x1EFFFFFF),
            0.7f to Color(0x05FFFFFF),
            1f to Color(0x33FFFFFF),
            start = Offset.Zero,
            end = Offset.Infinite,
        )
    } else {
        Brush.linearGradient(
            0f to Color(0x36FFFFFF),
            0.28f to Color(0x12FFFFFF),
            0.55f to Color(0x03FFFFFF),
            0.82f to Color(0x0AFFFFFF),
            1f to Color(0x20FFFFFF),
            start = Offset.Zero,
            end = Offset.Infinite,
        )
    }
    val rimBrush = if (Pal.light) {
        Brush.verticalGradient(listOf(Color(0x99FFFFFF), Color(0x22000000), Color(0x44FFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0x5CFFFFFF), Color(0x16FFFFFF), Color(0x30FFFFFF)))
    }
    return this
        .shadow(
            elevation = 18.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (Pal.light) .18f else .55f),
            spotColor = Color.Black.copy(alpha = if (Pal.light) .18f else .55f),
        )
        .clip(shape)
        .background(baseBg)
        .background(glassSheen)
        .border(1.dp, rimBrush, shape)
        .then(
            if (!rim) Modifier else Modifier.drawBehind {
                val y = 1f
                drawLine(
                    if (Pal.light) Color(0xAAFFFFFF) else Color(0x4DFFFFFF),
                    Offset(size.height * .2f, y),
                    Offset(size.width - size.height * .2f, y),
                    strokeWidth = 1.5f,
                )
            },
        )
}

/**
 * Kaca ringan untuk bilah melayang atau kartu sekunder: semi-transparan, kilau atas, dan tepi spekular.
 */
fun Modifier.glassLite(shape: Shape): Modifier = this
    .clip(shape)
    .background(if (Pal.light) Color(0xB8F5F5F8) else Color(0x9E141418))
    .background(
        Brush.verticalGradient(
            0f to Color(if (Pal.light) 0x55FFFFFF else 0x24FFFFFF),
            0.5f to Color(0x08FFFFFF),
            1f to Color(0x10FFFFFF),
        ),
    )
    .border(
        1.dp,
        Brush.verticalGradient(listOf(Color(0x44FFFFFF), Color(0x14FFFFFF), Color(0x22FFFFFF))),
        shape,
    )

/** Latar ambien global: gradasi miring + dua cahaya putih lembut. */
fun Modifier.ambient(): Modifier = this
    .background(Brush.linearGradient(0f to Color(0xFF141414), 0.45f to Bg, 1f to Color(0xFF0D0D0D), start = Offset(0f, 0f), end = Offset(300f, 1800f)))
    .drawBehind {
        drawRect(Brush.radialGradient(listOf(Color(0x1FFFFFFF), Color.Transparent), center = Offset(size.width, -size.height * .05f), radius = size.width * 1.2f))
        drawRect(Brush.radialGradient(listOf(Color(0x10FFFFFF), Color.Transparent), center = Offset(-size.width * .1f, size.height * .65f), radius = size.width * 1.1f))
    }

/** Efek tekan: mengecil sedikit lalu memantul kembali (.press di web). */
fun Modifier.pressable(
    scaleX: Float = .95f, scaleY: Float = .92f, enabled: Boolean = true, onClick: () -> Unit,
): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val pressed by src.collectIsPressedAsState()
    val sx by animateFloatAsState(if (pressed) scaleX else 1f, eased(), label = "px")
    val sy by animateFloatAsState(if (pressed) scaleY else 1f, eased(), label = "py")
    this.graphicsLayer { this.scaleX = sx; this.scaleY = sy }
        .clickable(interactionSource = src, indication = null, enabled = enabled) {
            if (Settings.haptics.value) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** Kunci yang sudah dianimasikan di halaman ini, agar tidak diulang saat daftar digulir. Dikosongkan saat pindah halaman. */
object StaggerSeen { val keys = HashSet<Any>() }

/** Muncul bertahap (.stagger-item): naik 22dp, membesar dari .97, dengan jeda per urutan. */
fun Modifier.staggerIn(index: Int = 0, key: Any? = null): Modifier = composed {
    val already = remember { Settings.reduceMotion.value || (key != null && key in StaggerSeen.keys) }
    val p = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (already) return@LaunchedEffect
        if (key != null) StaggerSeen.keys.add(key)
        kotlinx.coroutines.delay(index.coerceIn(0, 10) * 55L)
        p.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow))
    }
    graphicsLayer {
        val v = p.value
        alpha = (v * 1.6f).coerceIn(0f, 1f)
        translationY = (1f - v) * 22.dp.toPx()
        val sc = .97f + .03f * v
        scaleX = sc; scaleY = sc
    }
}

/** Denyut skeleton (.sk: pulse 1.3s) di atas gradasi abu. */
fun Modifier.skeleton(shape: Shape = RoundedCornerShape(16.dp)): Modifier = composed {
    val t = rememberInfiniteTransition(label = "sk")
    val a by t.animateFloat(1f, .45f, infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    this.graphicsLayer { alpha = a }
        .clip(shape)
        .background(Brush.linearGradient(0f to Color(0xFF141414), .5f to Color(0xFF262626), 1f to Color(0xFF141414)))
}

/** Equalizer tiga batang (.eq): bergerak hanya saat memutar. */
@Composable
fun EqBars(playing: Boolean, color: Color = Hi) {
    val t = rememberInfiniteTransition(label = "eq")
    val dur = 750
    val a by t.animateFloat(.25f, .95f, infiniteRepeatable(tween(dur), RepeatMode.Reverse), label = "a")
    val b by t.animateFloat(.95f, .3f, infiniteRepeatable(tween(dur + 130), RepeatMode.Reverse), label = "b")
    val c by t.animateFloat(.4f, 1f, infiniteRepeatable(tween(dur - 110), RepeatMode.Reverse), label = "c")
    Row(Modifier.width(14.dp).height(15.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        listOf(a, b, c).forEach { h ->
            Box(
                Modifier.width(3.dp).fillMaxHeight()
                    .graphicsLayer { scaleY = if (playing) h else .35f; transformOrigin = TransformOrigin(.5f, 1f) }
                    .clip(RoundedCornerShape(3.dp)).background(color),
            )
        }
    }
}

/** Titik cahaya yang melayang pelan (aurora di Sedang Diputar). */
@Composable
fun Modifier.aurora(color: Color, moving: Boolean): Modifier {
    val t = rememberInfiniteTransition(label = "aurora")
    val phase by t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(18000, easing = LinearEasing)), label = "ph")
    val ph = if (moving) phase else 0f
    return this.drawBehind {
        val w = size.width; val h = size.height
        drawRect(
            Brush.radialGradient(
                listOf(color.copy(alpha = .26f), Color.Transparent),
                center = Offset(w * (.2f + .16f * sin(ph)), h * (.12f + .08f * cos(ph))), radius = w * 1.1f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                listOf(color.copy(alpha = .20f), Color.Transparent),
                center = Offset(w * (.85f - .16f * cos(ph)), h * (.88f - .08f * sin(ph))), radius = w * 1.0f,
            ),
        )
    }
}

/** Berputar pelan seperti piringan hitam saat [playing]; berhenti di sudut terakhir saat jeda. */
@Composable
fun Modifier.spinning(playing: Boolean, secondsPerTurn: Float = 14f): Modifier {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing || Settings.reduceMotion.value || !Settings.spinCover.value) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            angle = (angle + (now - last) / 1_000_000_000f * 360f / secondsPerTurn) % 360f
            last = now
        }
    }
    return this.graphicsLayer { rotationZ = angle }
}
