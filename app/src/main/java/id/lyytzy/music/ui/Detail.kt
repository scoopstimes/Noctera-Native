package id.lyytzy.music.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.lyytzy.music.data.Api
import id.lyytzy.music.data.Item
import id.lyytzy.music.data.Library

/** Halaman detail lagu / album / artis / playlist. */
@Composable
fun DetailScreen(type: String, id: String) {
    val a = LocalActions.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomPad()) {
        item {
            Load("$type$id", { SkeletonHero() }, { Api.detail(type, id) }) { d ->
                val i = d.info
                val songs = if (type == "song") listOf(i) else d.tracks
                val lib by Library.data.collectAsState()
                val saved = lib.listOf(i.type).any { it.key == i.key }
                Column {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 20.dp).staggerIn(0).drawBehind {
                            drawRect(Brush.radialGradient(listOf(Color(0x21FFFFFF), Color.Transparent), center = Offset(size.width / 2, size.height * .25f), radius = size.width * .8f))
                        }.padding(horizontal = PadX),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Art(
                            i, 600, Modifier.fillMaxWidth(.76f).widthIn(max = 260.dp).aspectRatio(1f),
                            if (type == "artist") CircleShape else RoundedCornerShape(20.dp),
                        )
                        Spacer(Modifier.height(22.dp))
                        Text(
                            mapOf("song" to "LAGU", "album" to "ALBUM", "artist" to "ARTIS", "playlist" to "PLAYLIST")[type] ?: "MUSIK",
                            color = Text2, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                        )
                        Text(
                            i.title, Modifier.padding(top = 9.dp), textAlign = TextAlign.Center,
                            fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.9).sp,
                        )
                        if (i.artist.isNotEmpty()) {
                            Row(
                                Modifier.padding(top = 6.dp).then(
                                    if (i.artistId.isNotEmpty()) Modifier.pressable(.96f, .96f) { a.navigate(Routes.detail("artist", i.artistId)) } else Modifier,
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(i.artist, fontSize = 20.sp, color = Color(0xFFD5D5D5), textAlign = TextAlign.Center)
                                if (i.verified) Box(
                                    Modifier.padding(start = 7.dp).size(17.dp).clip(CircleShape).background(Hi),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Ico.Check, "Artis terverifikasi", Modifier.size(12.dp), tint = Ink) }
                            }
                        }
                        if (type == "song" && i.album.isNotEmpty()) Row(
                            Modifier.padding(top = 8.dp).then(
                                if (i.albumId.isNotEmpty()) Modifier.pressable(.96f, .96f) { a.navigate(Routes.detail("album", i.albumId)) } else Modifier,
                            ),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) { Icon(Ico.Album, null, Modifier.size(17.dp), tint = Text2); Text(i.album, color = Text2) }

                        val meta = listOfNotNull(
                            i.date.takeIf { it.isNotEmpty() }?.let { "Rilis" to fmtDate(it) },
                            i.duration.takeIf { it > 0 }?.let { "Durasi" to fmtTime(it) },
                            i.views.takeIf { it > 0 }?.let { "Ditonton" to "${fmtNumber(it)} kali" },
                            i.genre.takeIf { it.isNotEmpty() }?.let { "Kategori" to it },
                            i.subscribers.takeIf { it > 0 }?.let { "Pelanggan" to fmtNumber(it) },
                            (i.count.takeIf { it > 0 } ?: songs.size.takeIf { type != "artist" && type != "song" && it > 0 })?.let { "Jumlah lagu" to "$it" },
                        )
                        if (meta.isNotEmpty()) FlowRow(
                            Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            meta.forEach { (k, v) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(k, color = Muted, fontSize = 12.5.sp)
                                    Text(v, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        FlowRow(
                            Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        ) {
                            if (songs.isNotEmpty()) LyButton("Putar", icon = Ico.Play) { a.playList(songs, 0) }
                            LyButton(if (saved) "Tersimpan" else "Simpan", icon = Ico.Heart, ghost = true) {
                                a.toast(if (Library.toggle(i)) "Disimpan ke Library" else "Dihapus dari Library")
                            }
                            if (i.link.isNotEmpty()) LyButton("Bagikan", icon = Ico.Share, ghost = true) { a.share(i) }
                            IconBtn(Ico.More, "Opsi lain", size = 44.dp, glass = true) { a.menu(i, null) }
                        }

                        if (i.description.isNotEmpty() || i.tags.isNotEmpty()) {
                            var open by remember { mutableStateOf(false) }
                            val rot by animateFloatAsState(if (open) 180f else 0f, spring(dampingRatio = .62f, stiffness = Spring.StiffnessMediumLow), label = "rot")
                            val shape = RoundedCornerShape(18.dp)
                            Column(Modifier.padding(top = 20.dp).fillMaxWidth().clip(shape).background(Surface).border(1.dp, Line, shape)) {
                                Row(
                                    Modifier.fillMaxWidth().pressable(1f, 1f) { open = !open }.padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Tentang ${when (type) { "artist" -> "artis"; "song" -> "lagu"; else -> "koleksi ini" }}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                    Icon(Ico.Down, null, Modifier.size(20.dp).graphicsLayer { rotationZ = rot })
                                }
                                AnimatedVisibility(open) {
                                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                                        if (i.description.isNotEmpty()) Text(i.description, color = Text2, maxLines = 12, overflow = TextOverflow.Ellipsis)
                                        if (i.tags.isNotEmpty()) FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            i.tags.forEach { t ->
                                                Text(t, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Surface).border(1.dp, Line, RoundedCornerShape(99.dp)).padding(horizontal = 11.dp, vertical = 5.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (d.tracks.isNotEmpty()) {
                        SectionHeader(when (type) { "artist" -> "Lagu populer"; "song" -> "Lagu terkait"; else -> "Daftar lagu" })
                        TrackList(if (type == "song") d.tracks.take(12) else d.tracks, numbered = type == "album")
                    } else if (type != "song" && type != "artist") {
                        StateBox("Daftar lagu kosong", "Respons server tidak memuat daftar lagu.")
                    }
                }
            }
        }
    }
}
