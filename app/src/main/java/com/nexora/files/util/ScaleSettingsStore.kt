package com.nexora.files.util

import android.app.UiModeManager
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration

enum class UiScaleLevel(val label: String, val shortLabel: String, val scale: Float) {
    NORMAL("%100 (Normal)", "100%", 1.0f),
    LARGE("%115 (Büyük)", "115%", 1.15f),
    EXTRA_LARGE("%130 (TV İdeal)", "130%", 1.30f),
    HUGE("%150 (Ekstra Büyük)", "150%", 1.50f),
    MAXIMUM("%175 (Dev)", "175%", 1.75f)
}

enum class GridSizeLevel(
    val label: String,
    val description: String,
    val minGridSizeDp: Int,
    val cardHeightDp: Int,
    val iconSizeDp: Int,
    val nameFontSizeSp: Int,
    val subFontSizeSp: Int,
    val listHeightDp: Int,
    val listIconSizeDp: Int,
    val listNameFontSizeSp: Int
) {
    COMPACT("Kompakt", "Küçük kartlar, çok sayıda sütun", 140, 125, 38, 11, 9, 52, 24, 13),
    NORMAL("Normal", "Dengeli boyut, standart TV düzeni", 175, 150, 52, 13, 10, 62, 30, 15),
    LARGE("Büyük (TV)", "Uzaktan kolay okunan iri klasörler", 220, 185, 70, 15, 11, 76, 40, 17),
    HUGE("Dev Klasörler", "Maksimum görünürlük ve devasa ikonlar", 280, 230, 92, 18, 12, 92, 52, 20)
}

object ScaleSettingsStore {
    private const val PREFS_NAME = "nexora_scale_settings"
    private const val KEY_UI_SCALE = "ui_scale_level"
    private const val KEY_GRID_SIZE = "grid_size_level"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun isTelevisionOrLargeScreen(context: Context): Boolean {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        val isLargeScreen = context.resources.configuration.smallestScreenWidthDp >= 600
        return isTv || isLargeScreen
    }

    fun getUiScaleLevel(context: Context): UiScaleLevel {
        val defaultLevel = if (isTelevisionOrLargeScreen(context)) UiScaleLevel.EXTRA_LARGE else UiScaleLevel.NORMAL
        val name = getPrefs(context).getString(KEY_UI_SCALE, null) ?: return defaultLevel
        return runCatching { UiScaleLevel.valueOf(name) }.getOrDefault(defaultLevel)
    }

    fun setUiScaleLevel(context: Context, level: UiScaleLevel) {
        getPrefs(context).edit().putString(KEY_UI_SCALE, level.name).apply()
    }

    fun getGridSizeLevel(context: Context): GridSizeLevel {
        val defaultLevel = if (isTelevisionOrLargeScreen(context)) GridSizeLevel.LARGE else GridSizeLevel.COMPACT
        val name = getPrefs(context).getString(KEY_GRID_SIZE, null) ?: return defaultLevel
        return runCatching { GridSizeLevel.valueOf(name) }.getOrDefault(defaultLevel)
    }

    fun setGridSizeLevel(context: Context, level: GridSizeLevel) {
        getPrefs(context).edit().putString(KEY_GRID_SIZE, level.name).apply()
    }
}
