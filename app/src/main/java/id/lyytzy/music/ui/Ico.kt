package com.januplatforms.noctera.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ikon yang sama persis dengan versi web (jalur SVG yang sama, garis 1,7 dengan ujung bulat). */
object Ico {
    private fun make(name: String, d: String, solid: Boolean): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(d),
            fill = if (solid) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = if (solid) 1f else 1.7f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        ).build()

    val Home: ImageVector by lazy { make("home", "M 3 11 l 9 -8 9 8 M 5 9.5 V 21 h 5 v -6 h 4 v 6 h 5 V 9.5", false) }
    val Explore: ImageVector by lazy { make("explore", "M 12 3 a 9 9 0 1 0 0 18 9 9 0 0 0 0 -18 z  M 15.5 8.5 l -2 5 -5 2 2 -5 z ", false) }
    val Search: ImageVector by lazy { make("search", "M 11 4 a 7 7 0 1 0 0 14 7 7 0 0 0 0 -14 z  M 16 16 l 5 5", false) }
    val Discover: ImageVector by lazy { make("discover", "M 12 3 l 2.4 6.6 L 21 12 l -6.6 2.4 L 12 21 l -2.4 -6.6 L 3 12 l 6.6 -2.4 z ", false) }
    val Album: ImageVector by lazy { make("album", "M 12 3 a 9 9 0 1 0 0 18 9 9 0 0 0 0 -18 z  M 12 9.5 a 2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0 -5 z ", false) }
    val Artist: ImageVector by lazy { make("artist", "M 12 3 a 4.5 4.5 0 1 0 0 9 4.5 4.5 0 0 0 0 -9 z  M 4 21 c 1 -4.5 4 -6 8 -6 s 7 1.5 8 6", false) }
    val Playlist: ImageVector by lazy { make("playlist", "M 4 6 h 12 M 4 12 h 9 M 4 18 h 7 M 18 18 V 9 l 3 1.5 M 18 18 a 2.5 2 0 1 1 -.1 -.2", false) }
    val Library: ImageVector by lazy { make("library", "M 5 4 v 16 M 10 4 v 16 M 15 5 l 5 14", false) }
    val Heart: ImageVector by lazy { make("heart", "M 12 20 S 3.5 15 3.5 8.8 A 4.6 4.6 0 0 1 12 6.3 a 4.6 4.6 0 0 1 8.5 2.5 C 20.5 15 12 20 12 20 z ", false) }
    val HeartFill: ImageVector by lazy { make("heartFill", "M 12 20 S 3.5 15 3.5 8.8 A 4.6 4.6 0 0 1 12 6.3 a 4.6 4.6 0 0 1 8.5 2.5 C 20.5 15 12 20 12 20 z ", true) }
    val Recent: ImageVector by lazy { make("recent", "M 12 3 a 9 9 0 1 1 -8.5 6 M 3 4 v 5 h 5 M 12 7 v 5 l 3.5 2", false) }
    val Play: ImageVector by lazy { make("play", "M 7 4.5 v 15 l 13 -7.5 z ", true) }
    val Pause: ImageVector by lazy { make("pause", "M 7 5 h 3.5 v 14 H 7 z  M 13.5 5 H 17 v 14 h -3.5 z ", true) }
    val Next: ImageVector by lazy { make("next", "M 5 5 l 10 7 -10 7 z  M 17 5 h 2.5 v 14 H 17 z ", true) }
    val Prev: ImageVector by lazy { make("prev", "M 19 5 L 9 12 l 10 7 z  M 4.5 5 H 7 v 14 H 4.5 z ", true) }
    val Shuffle: ImageVector by lazy { make("shuffle", "M 3 6 h 4 l 10 12 h 4 M 3 18 h 4 l 3 -3.6 M 14 9.6 L 17 6 h 4 M 18 3 l 3 3 -3 3 M 18 15 l 3 3 -3 3", false) }
    val Repeat: ImageVector by lazy { make("repeat", "M 17 3 l 3 3 -3 3 M 4 11 V 9 a 3 3 0 0 1 3 -3 h 13 M 7 21 l -3 -3 3 -3 M 20 13 v 2 a 3 3 0 0 1 -3 3 H 4", false) }
    val Queue: ImageVector by lazy { make("queue", "M 4 6 h 16 M 4 11 h 16 M 4 16 h 8 M 15 14 v 7 l 6 -3.5 z ", false) }
    val Volume: ImageVector by lazy { make("volume", "M 4 9 v 6 h 4 l 5 4 V 5 L 8 9 z  M 16.5 8.5 a 5 5 0 0 1 0 7 M 19 6 a 8.5 8.5 0 0 1 0 12", false) }
    val Expand: ImageVector by lazy { make("expand", "M 6 14 l 6 -6 6 6", false) }
    val Down: ImageVector by lazy { make("down", "M 6 9 l 6 6 6 -6", false) }
    val Back: ImageVector by lazy { make("back", "M 15 5 l -7 7 7 7", false) }
    val More: ImageVector by lazy { make("more", "M 5 12 h .01 M 12 12 h .01 M 19 12 h .01", false) }
    val Close: ImageVector by lazy { make("close", "M 6 6 l 12 12 M 18 6 L 6 18", false) }
    val Plus: ImageVector by lazy { make("plus", "M 12 5 v 14 M 5 12 h 14", false) }
    val External: ImageVector by lazy { make("external", "M 14 4 h 6 v 6 M 20 4 l -9 9 M 18 14 v 6 H 4 V 6 h 6", false) }
    val Share: ImageVector by lazy { make("share", "M 12 3 v 13 M 7 8 l 5 -5 5 5 M 5 14 v 7 h 14 v -7", false) }
    val Check: ImageVector by lazy { make("check", "M 5 12.5 l 4.5 4.5 L 19 7.5", false) }
    val Lyrics: ImageVector by lazy { make("lyrics", "M 5 5 h 14 M 5 9 h 9 M 5 13 h 14 M 5 17 h 8 M 17 8 v 7.5 a 2.5 2.5 0 1 1 -2 -2.45", false) }
    val Info: ImageVector by lazy { make("info", "M 12 3 a 9 9 0 1 0 0 18 9 9 0 0 0 0 -18 z  M 12 11 v 6 M 12 7 h .01", false) }
    val Chevron: ImageVector by lazy { make("chevron", "M 9 5 l 7 7 -7 7", false) }
    val Sliders: ImageVector by lazy { make("sliders", "M 4 7 h 9 M 17 7 h 3 M 4 17 h 3 M 11 17 h 9 M 15 4.5 v 5 M 9 14.5 v 5", false) }
    val Camera: ImageVector by lazy { make("camera", "M 4 8 h 3 l 1.5 -2.5 h 7 L 17 8 h 3 v 11 H 4 z  M 12 10.5 a 3.2 3.2 0 1 0 0 6.4 3.2 3.2 0 0 0 0 -6.4 z ", false) }
    val Lock: ImageVector by lazy { make("lock", "M 6 11 h 12 v 9 H 6 z  M 8.5 11 V 8 a 3.5 3.5 0 0 1 7 0 v 3", false) }
    val SyncIc: ImageVector by lazy { make("sync", "M 20 12 a 8 8 0 0 1 -14 5.3 M 4 12 a 8 8 0 0 1 14 -5.3 M 18 3 v 4 h -4 M 6 21 v -4 h 4", false) }
    val Trash: ImageVector by lazy { make("trash", "M 4 7 h 16 M 9 7 V 4 h 6 v 3 M 6 7 l 1 13 h 10 l 1 -13", false) }
    val Logout: ImageVector by lazy { make("logout", "M 10 4 H 5 v 16 h 5 M 9 12 h 11 M 16 8 l 4 4 -4 4", false) }
    val Headphones: ImageVector by lazy { make("headphones", "M 4 15 v -3 a 8 8 0 0 1 16 0 v 3 M 4 15 h 4 v 5 H 4 z  M 16 15 h 4 v 5 h -4 z ", false) }
    val Moon: ImageVector by lazy { make("moon", "M 21 12.79 A 9 9 0 1 1 11.21 3 A 7 7 0 0 0 21 12.79 z", false) }
}
