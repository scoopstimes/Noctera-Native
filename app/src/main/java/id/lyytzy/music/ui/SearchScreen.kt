package id.lyytzy.music.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import id.lyytzy.music.data.Api
import id.lyytzy.music.data.Item
import id.lyytzy.music.data.Library
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private val Filters = listOf("song" to "Lagu", "album" to "Album", "artist" to "Artis", "playlist" to "Playlist")
private val Tries = listOf("The Weeknd", "Tulus", "Taylor Swift", "Nadin Amizah", "Coldplay")

@Composable
fun SearchScreen() {
    val a = LocalActions.current
    val lib by Library.data.collectAsState()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("song") }
    var attempt by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<Result<List<Item>>?>(null) }
    val focus = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    val q = query.trim()

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(q, filter, attempt) {
        results = null
        if (q.length < 2) return@LaunchedEffect
        delay(400) // debounce
        results = try { Result.success(Api.search(q, filter, 20)) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }
    val latest by rememberUpdatedState(query)
    DisposableEffect(Unit) { onDispose { if (latest.trim().length > 1) Library.searched(latest.trim()) } }

    fun commit(text: String) { if (text.trim().length > 1) Library.searched(text.trim()) }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = PadX, vertical = 12.dp).focusRequester(focus),
            singleLine = true, placeholder = { Text("Lagu, album, artis, playlist", color = Text2) },
            leadingIcon = { Icon(Ico.Search, null, Modifier.size(20.dp)) },
            trailingIcon = { if (query.isNotEmpty()) IconBtn(Ico.Close, "Hapus teks") { query = "" } },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = if (Pal.light) Surface1 else Color(0x59000000), unfocusedContainerColor = if (Pal.light) Surface1 else Color(0x59000000),
                focusedBorderColor = hl(.5f), unfocusedBorderColor = Line, cursorColor = Fg,
                focusedLeadingIconColor = Fg, unfocusedLeadingIconColor = Text2,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { commit(query); kb?.hide() }),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(99.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = PadX)) {
            items(Filters) { (k, l) -> Chip(l, k == filter) { filter = k } }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomPad()) {
            if (q.length < 2) {
                item {
                    if (lib.searches.isNotEmpty()) {
                        Row(Modifier.padding(horizontal = PadX, vertical = 8.dp)) {
                            Text("Riwayat pencarian", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = { Library.forgetSearches() }) { Text("Hapus riwayat", color = Text2) }
                        }
                        FlowRow(Modifier.padding(horizontal = PadX), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            lib.searches.forEach { s -> Chip(s, false) { query = s; commit(s) } }
                        }
                    }
                    Text("Coba cari", Modifier.padding(PadX, 20.dp, PadX, 8.dp), style = MaterialTheme.typography.titleSmall)
                    FlowRow(Modifier.padding(horizontal = PadX), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tries.forEach { s -> Chip(s, false) { query = s; commit(s) } }
                    }
                }
            } else {
                val r = results
                when {
                    r == null -> item { SkeletonRows() }
                    r.isFailure -> item { StateBox("Pencarian gagal", r.exceptionOrNull()?.message.orEmpty(), "Coba lagi") { attempt++ } }
                    r.getOrThrow().isEmpty() -> item { StateBox("Tidak ada hasil", "Tidak ditemukan untuk “$q”. Periksa ejaan atau ganti kategori.") }
                    filter == "song" -> item {
                        val list = r.getOrThrow()
                        TrackList(list)
                    }
                    else -> item { CardGrid(r.getOrThrow(), if (filter == "artist") 3 else 2) }
                }
            }
        }
    }
}
