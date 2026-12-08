package com.nexora.files.util

import android.content.Context
import android.content.SharedPreferences

data class FolderColorOption(
    val name: String,
    val colorValue: Long
)

object FolderColorStore {
    private const val PREFS_NAME = "nexora_folder_colors"

    val COLOR_PALETTE = listOf(
        FolderColorOption("Varsayılan Gri", 0xFFCCCCCC),
        FolderColorOption("Mavi", 0xFF2196F3),
        FolderColorOption("Zümrüt Yeşili", 0xFF4CAF50),
        FolderColorOption("Mercan Kırmızı", 0xFFFF5252),
        FolderColorOption("Altın Sarısı", 0xFFFFD700),
        FolderColorOption("Mor", 0xFFAB47BC),
        FolderColorOption("Turuncu", 0xFFFF9800),
        FolderColorOption("Camgöbeği", 0xFF00E5FF),
        FolderColorOption("Pembe", 0xFFFF4081)
    )

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getColorForFolder(context: Context, folderPath: String): Long? {
        val prefs = getPrefs(context)
        val value = prefs.getLong(folderPath, -1L)
        return if (value != -1L) value else null
    }

    fun setColorForFolder(context: Context, folderPath: String, colorValue: Long) {
        val prefs = getPrefs(context)
        prefs.edit().putLong(folderPath, colorValue).apply()
    }

    fun resetColorForFolder(context: Context, folderPath: String) {
        val prefs = getPrefs(context)
        prefs.edit().remove(folderPath).apply()
    }
}
