package id.lyytzy.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.lyytzy.music.data.Api
import id.lyytzy.music.data.Item
import id.lyytzy.music.data.Library

/** Halaman detail lagu / album / artis / playlist. */
@Composable
fun DetailScreen(type: String, id: String) {
    val a = LocalActions.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Load("$type$id", { SkeletonHero() }, { Api.detail(type, id) }) { d ->
                val i = d.info
                val songs = if (type == "song") listOf(i) else d.tracks
                val lib by Library.data.collectAsState()
                val saved = lib.listOf(i.type).any { it.key == i.key }
                Column {
                    Art(i, 600, Modifier.padding(16.dp).fillMaxWidth().aspectRatio(1f))
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            mapOf("song" to "LAGU", "album" to "ALBUM", "artist" to "ARTIS", "playlist" to "PLAYLIST")[type] ?: "MUSIK",
                            color = Text2, style = MaterialTheme.typography.labelMedium,
                        )
                        Text(i.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        if (i.artist.isNotEmpty()) {
                            Text(
                                i.artist + if (i.verified) "  ✓" else "", color = Color.White, fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 4.dp).then(
                                    if (i.artistId.isNotEmpty()) Modifier.clickable { a.navigate(Routes.detail("artist", i.artistId)) } else Modifier,
                                ),
                            )
                        }
                        if (type == "song" && i.album.isNotEmpty()) Text("◎ ${i.album}", color = Text2, modifier = Modifier.padding(top = 2.dp))

                        val meta = listOfNotNull(
                            i.date.takeIf { it.isNotEmpty() }?.let { "Rilis" to fmtDate(it) },
                            i.duration.takeIf { it > 0 }?.let { "Durasi" to fmtTime(it) },
                            i.views.takeIf { it > 0 }?.let { "Ditonton" to "${fmtNumber(it)} kali" },
                            i.genre.takeIf { it.isNotEmpty() }?.let { "Kategori" to it },
                            i.subscribers.takeIf { it > 0 }?.let { "Pelanggan" to fmtNumber(it) },
                            (i.count.takeIf { it > 0 } ?: songs.size.takeIf { type != "artist" && type != "song" && it > 0 })?.let { "Jumlah lagu" to "$it" },
                        )
                        meta.forEach { (k, v) ->
                            Row(Modifier.padding(top = 6.dp)) {
                                Text(k, color = Text2, modifier = Modifier.width(110.dp), style = MaterialTheme.typography.bodySmall)
                                Text(v, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (songs.isNotEmpty()) Button(
                                onClick = { a.playList(songs, 0) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0A0A0A)),
                            ) { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Putar") }
                            OutlinedButton(onClick = { a.toast(if (Library.toggle(i)) "Disimpan ke Library" else "Dihapus dari Library") }) {
                                Icon(if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp)); Text(if (saved) "Tersimpan" else "Simpan")
                            }
                            if (i.link.isNotEmpty()) IconButton(onClick = { a.share(i) }) { Icon(Icons.Rounded.Share, "Bagikan") }
                            IconButton(onClick = { a.menu(i, null) }) { Icon(Icons.Rounded.MoreVert, "Opsi lain") }
                        }

                        if (i.description.isNotEmpty() || i.tags.isNotEmpty()) {
                            var open by remember { mutableStateOf(false) }
                            TextButton(onClick = { open = !open }, contentPadding = PaddingValues(0.dp)) {
                                Text("Tentang ${when (type) { "artist" -> "artis"; "song" -> "lagu"; else -> "koleksi ini" }} ${if (open) "▴" else "▾"}", color = Text2)
                            }
                            if (open) {
                                if (i.description.isNotEmpty()) Text(i.description, color = Text2, style = MaterialTheme.typography.bodyMedium)
                                if (i.tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                                    i.tags.forEach { Chip(it, false) {} }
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
