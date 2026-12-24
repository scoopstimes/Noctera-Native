package com.januplatforms.noctera.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.januplatforms.noctera.data.Item

/** Aksi lintas-layar yang disediakan App() (navigasi, putar, menu, dialog, toast). */
class Actions(
    val navigate: (String) -> Unit,
    val back: () -> Unit,
    /** Putar daftar mulai dari indeks tertentu dan buka layar Sedang Diputar. */
    val playList: (List<Item>, Int) -> Unit,
    /** Lagu: putar; lainnya: buka halaman detail. */
    val openItem: (Item) -> Unit,
    /** Menu titik tiga; parameter kedua = id playlist pribadi bila sedang di dalamnya. */
    val menu: (Item, String?) -> Unit,
    val toast: (String) -> Unit,
    val askName: (title: String, label: String, initial: String, done: (String) -> Unit) -> Unit,
    val confirm: (title: String, message: String, label: String, run: () -> Unit) -> Unit,
    val share: (Item) -> Unit,
    val openSearch: () -> Unit,
)

val LocalActions = staticCompositionLocalOf<Actions> { error("Actions belum disediakan") }
