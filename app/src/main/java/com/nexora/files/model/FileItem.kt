package com.nexora.files.model

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FileType {
    FOLDER,
    APK,
    VIDEO,
    AUDIO,
    IMAGE,
    ARCHIVE,
    PDF,
    TEXT,
    HTML,
    OTHER
}

data class FileItem(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val sizeFormatted: String,
    val lastModifiedFormatted: String,
    val type: FileType,
    val itemCount: Int = 0,
    val customColor: Long? = null,
    val isSelected: Boolean = false
) {
    companion object {
        fun fromFile(file: File, customColor: Long? = null, isSelected: Boolean = false): FileItem {
            val isDir = file.isDirectory
            val ext = file.extension.lowercase(Locale.ROOT)
            val type = when {
                isDir -> FileType.FOLDER
                ext == "apk" -> FileType.APK
                ext in listOf("mp4", "mkv", "avi", "mov", "ts", "webm", "m4v", "flv", "3gp", "wmv") -> FileType.VIDEO
                ext in listOf("mp3", "m4a", "flac", "wav", "aac", "ogg", "wma") -> FileType.AUDIO
                ext in listOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> FileType.IMAGE
                ext in listOf("zip", "rar", "tar", "gz", "7z", "jar", "cbz") -> FileType.ARCHIVE
                ext == "pdf" -> FileType.PDF
                ext in listOf("html", "htm") -> FileType.HTML
                ext in listOf("txt", "log", "m3u", "m3u8", "json", "xml", "conf", "ini", "cfg", "properties", "sh", "bat", "md", "csv", "doc", "docx", "xls", "xlsx") -> FileType.TEXT
                else -> FileType.OTHER
            }

            val sizeStr = if (isDir) {
                val count = file.listFiles()?.size ?: 0
                "$count öğe"
            } else {
                formatSize(file.length())
            }

            val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(file.lastModified()))

            return FileItem(
                file = file,
                name = file.name,
                isDirectory = isDir,
                sizeBytes = if (isDir) 0L else file.length(),
                sizeFormatted = sizeStr,
                lastModifiedFormatted = dateStr,
                type = type,
                itemCount = if (isDir) (file.listFiles()?.size ?: 0) else 0,
                customColor = customColor,
                isSelected = isSelected
            )
        }

        fun formatSize(bytes: Long): String {
            if (bytes <= 0) return "0 B"
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
                mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
                kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
                else -> "$bytes B"
            }
        }
    }
}

data class StorageDevice(
    val name: String,
    val rootFile: File,
    val isUsb: Boolean,
    val totalBytes: Long,
    val freeBytes: Long
) {
    val freeFormatted: String get() = FileItem.formatSize(freeBytes)
    val totalFormatted: String get() = FileItem.formatSize(totalBytes)
    val usagePercent: Int get() = if (totalBytes > 0) (((totalBytes - freeBytes) * 100) / totalBytes).toInt() else 0
}
