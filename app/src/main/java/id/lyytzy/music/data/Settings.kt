package com.januplatforms.noctera.data

import android.content.Context
import android.content.SharedPreferences
import com.metrolist.innertubex.extraction.AudioQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Preferensi aplikasi (disimpan di perangkat ini, bukan di akun). */
object Settings {
    private lateinit var p: SharedPreferences

    private val _reduceMotion = MutableStateFlow(false)
    val reduceMotion: StateFlow<Boolean> = _reduceMotion.asStateFlow()
    private val _haptics = MutableStateFlow(false)
    val haptics: StateFlow<Boolean> = _haptics.asStateFlow()
    private val _spinCover = MutableStateFlow(true)
    val spinCover: StateFlow<Boolean> = _spinCover.asStateFlow()
    private val _pauseOnUnplug = MutableStateFlow(true)
    val pauseOnUnplug: StateFlow<Boolean> = _pauseOnUnplug.asStateFlow()
    /** 0 = otomatis, 1 = hemat data, 2 = tinggi. */
    private val _quality = MutableStateFlow(0)
    val quality: StateFlow<Int> = _quality.asStateFlow()

    /** 0 = ikuti sistem, 1 = terang, 2 = gelap (bawaan). */
    private val _theme = MutableStateFlow(2)
    val theme: StateFlow<Int> = _theme.asStateFlow()

    fun init(context: Context) {
        if (::p.isInitialized) return
        p = context.applicationContext.getSharedPreferences("lyytzy.settings", Context.MODE_PRIVATE)
        _reduceMotion.value = p.getBoolean("reduceMotion", false)
        _haptics.value = p.getBoolean("haptics", false)
        _spinCover.value = p.getBoolean("spinCover", true)
        _pauseOnUnplug.value = p.getBoolean("pauseOnUnplug", true)
        _quality.value = p.getInt("quality", 0).coerceIn(0, 2)
        _theme.value = p.getInt("theme", 2).coerceIn(0, 2)
    }

    private fun save(key: String, v: Boolean) { if (::p.isInitialized) p.edit().putBoolean(key, v).apply() }

    fun setReduceMotion(on: Boolean) { _reduceMotion.value = on; save("reduceMotion", on) }
    fun setHaptics(on: Boolean) { _haptics.value = on; save("haptics", on) }
    fun setSpinCover(on: Boolean) { _spinCover.value = on; save("spinCover", on) }
    fun setPauseOnUnplug(on: Boolean) { _pauseOnUnplug.value = on; save("pauseOnUnplug", on) }
    fun setTheme(m: Int) {
        _theme.value = m.coerceIn(0, 2)
        if (::p.isInitialized) p.edit().putInt("theme", _theme.value).apply()
    }
    fun setQuality(q: Int) {
        _quality.value = q.coerceIn(0, 2)
        if (::p.isInitialized) p.edit().putInt("quality", _quality.value).apply()
    }

    /** Kualitas audio untuk lagu yang dimuat berikutnya. */
    fun audioQuality(): AudioQuality = when (_quality.value) { 1 -> AudioQuality.LOW; 2 -> AudioQuality.HIGH; else -> AudioQuality.AUTO }
}
