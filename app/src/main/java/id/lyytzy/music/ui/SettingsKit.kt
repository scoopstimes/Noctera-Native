package id.lyytzy.music.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Warna untuk aksi berisiko (keluar, hapus). Satu-satunya warna di luar monokrom. */
val Danger = Color(0xFFFF8F8F)

/** Kelompok pengaturan: judul kecil + kartu kaca berisi baris-baris. Muncul bertahap sesuai [index]. */
@Composable
fun SettingsGroup(title: String? = null, index: Int = 0, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(horizontal = PadX).padding(top = 20.dp).staggerIn(index)) {
        if (title != null) Text(
            title.uppercase(), Modifier.padding(start = 6.dp, bottom = 9.dp),
            color = Muted, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp,
        )
        val shape = RoundedCornerShape(24.dp)
        Column(Modifier.fillMaxWidth().clip(shape).background(Surface).border(1.dp, Line, shape), content = content)
    }
}

@Composable
fun SettingsDivider() {
    Box(Modifier.padding(start = 64.dp).fillMaxWidth().height(1.dp).background(Color(0x0FFFFFFF)))
}

/** Satu baris: ikon dalam ubin, judul, keterangan, lalu panah (bila bisa diklik) atau [trailing]. */
@Composable
fun SettingsRow(
    icon: ImageVector, title: String, subtitle: String? = null, tint: Color = Color.White,
    trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.pressable(.985f, .985f, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Surface3), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = tint)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = tint, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Text2, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 1.dp))
        }
        if (trailing != null) { Spacer(Modifier.width(10.dp)); trailing() }
        else if (onClick != null) Icon(Ico.Chevron, null, Modifier.padding(start = 6.dp).size(18.dp), tint = Muted)
    }
}

@Composable
fun SwitchRow(icon: ImageVector, title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingsRow(icon, title, subtitle, trailing = { LySwitch(checked) }, onClick = { onChange(!checked) })
}

/** Sakelar kaca: pil putih saat aktif, kenop memantul dengan pegas. */
@Composable
fun LySwitch(checked: Boolean) {
    val x by animateDpAsState(if (checked) 25.dp else 3.dp, spring(dampingRatio = .6f, stiffness = Spring.StiffnessMediumLow), label = "knob")
    val track by animateColorAsState(if (checked) Color.White else Surface3, tween(220), label = "track")
    val knob by animateColorAsState(if (checked) Ink else Text2, tween(220), label = "knobc")
    Box(Modifier.size(52.dp, 30.dp).clip(CircleShape).background(track).border(1.dp, Line, CircleShape)) {
        Box(Modifier.offset(x, 3.dp).size(24.dp).clip(CircleShape).background(knob))
    }
}

/** Pilihan satu-dari-banyak; penanda putih meluncur ke pilihan baru dengan pegas. */
@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(99.dp)
    BoxWithConstraints(modifier.fillMaxWidth().height(46.dp).clip(shape).background(Color(0x59000000)).border(1.dp, Line, shape).padding(3.dp)) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * selected, spring(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow), label = "seg")
        Box(Modifier.offset(x, 0.dp).width(w).fillMaxHeight().clip(shape).background(Brush.verticalGradient(listOf(Color.White, Color(0xFFD6D6D6)))))
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                val c by animateColorAsState(if (i == selected) Ink else Text2, tween(200), label = "segc")
                Box(Modifier.weight(1f).fillMaxHeight().pressable(.96f, .96f) { onSelect(i) }, contentAlignment = Alignment.Center) {
                    Text(label, color = c, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                }
            }
        }
    }
}
