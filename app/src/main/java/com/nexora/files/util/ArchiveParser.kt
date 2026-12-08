package com.nexora.files.util

import com.nexora.files.model.FileItem
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipFile

data class ArchiveEntryItem(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val compressedSizeBytes: Long,
    val formattedSize: String
)

object ArchiveParser {

    fun listEntries(file: File): List<ArchiveEntryItem> {
        val ext = file.extension.lowercase()
        return try {
            when {
                ext in listOf("zip", "apk", "jar", "cbz") -> listZipEntries(file)
                ext == "rar" -> listRarEntries(file)
                else -> listZipEntries(file)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun listZipEntries(file: File): List<ArchiveEntryItem> {
        val list = mutableListOf<ArchiveEntryItem>()
        ZipFile(file).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val cleanPath = entry.name.removeSuffix("/")
                val name = cleanPath.substringAfterLast('/')
                list.add(
                    ArchiveEntryItem(
                        path = entry.name,
                        name = if (name.isBlank()) entry.name else name,
                        isDirectory = entry.isDirectory,
                        sizeBytes = if (entry.isDirectory) 0L else entry.size.coerceAtLeast(0L),
                        compressedSizeBytes = if (entry.isDirectory) 0L else entry.compressedSize.coerceAtLeast(0L),
                        formattedSize = if (entry.isDirectory) "Klasör" else FileItem.formatSize(entry.size.coerceAtLeast(0L))
                    )
                )
            }
        }
        return list.sortedWith(compareBy({ !it.isDirectory }, { it.path.lowercase() }))
    }

    /**
     * Reads file entries from RAR4 and RAR5 archive headers without third-party native libraries.
     */
    private fun listRarEntries(file: File): List<ArchiveEntryItem> {
        val list = mutableListOf<ArchiveEntryItem>()
        val bytes = file.readBytes()
        if (bytes.size < 7) return emptyList()

        // RAR 1.5 - 4.x signature: 52 61 72 21 1A 07 00
        val isRar4 = bytes[0] == 0x52.toByte() && bytes[1] == 0x61.toByte() &&
                bytes[2] == 0x72.toByte() && bytes[3] == 0x21.toByte() &&
                bytes[4] == 0x1A.toByte() && bytes[5] == 0x07.toByte() &&
                bytes[6] == 0x00.toByte()

        // RAR 5.0+ signature: 52 61 72 21 1A 07 01 00
        val isRar5 = bytes.size >= 8 &&
                bytes[0] == 0x52.toByte() && bytes[1] == 0x61.toByte() &&
                bytes[2] == 0x72.toByte() && bytes[3] == 0x21.toByte() &&
                bytes[4] == 0x1A.toByte() && bytes[5] == 0x07.toByte() &&
                bytes[6] == 0x01.toByte() && bytes[7] == 0x00.toByte()

        if (isRar4) {
            parseRar4(bytes, list)
        } else if (isRar5) {
            parseRar5(bytes, list)
        }

        return if (list.isEmpty()) {
            listOf(
                ArchiveEntryItem(
                    path = file.name,
                    name = file.name + " (RAR Arşivi)",
                    isDirectory = false,
                    sizeBytes = file.length(),
                    compressedSizeBytes = file.length(),
                    formattedSize = FileItem.formatSize(file.length())
                )
            )
        } else {
            list.sortedWith(compareBy({ !it.isDirectory }, { it.path.lowercase() }))
        }
    }

    private fun parseRar4(bytes: ByteArray, outList: MutableList<ArchiveEntryItem>) {
        var offset = 7
        val length = bytes.size

        while (offset + 7 <= length) {
            // Header CRC: 2 bytes, Type: 1 byte, Flags: 2 bytes, HeadSize: 2 bytes
            val type = bytes[offset + 2].toInt() and 0xFF
            val flags = (bytes[offset + 3].toInt() and 0xFF) or ((bytes[offset + 4].toInt() and 0xFF) shl 8)
            val headSize = (bytes[offset + 5].toInt() and 0xFF) or ((bytes[offset + 6].toInt() and 0xFF) shl 8)

            if (headSize < 7) break

            if (type == 0x74) { // File Header
                if (offset + 32 <= length) {
                    var packSize = (bytes[offset + 7].toLong() and 0xFF) or
                            ((bytes[offset + 8].toLong() and 0xFF) shl 8) or
                            ((bytes[offset + 9].toLong() and 0xFF) shl 16) or
                            ((bytes[offset + 10].toLong() and 0xFF) shl 24)

                    var unpSize = (bytes[offset + 11].toLong() and 0xFF) or
                            ((bytes[offset + 12].toLong() and 0xFF) shl 8) or
                            ((bytes[offset + 13].toLong() and 0xFF) shl 16) or
                            ((bytes[offset + 14].toLong() and 0xFF) shl 24)

                    val nameSize = (bytes[offset + 26].toInt() and 0xFF) or
                            ((bytes[offset + 27].toInt() and 0xFF) shl 8)

                    var nameOffset = offset + 32
                    if ((flags and 0x0100) != 0 && offset + 40 <= length) { // LHD_LARGE (64-bit sizes)
                        val highPack = (bytes[offset + 32].toLong() and 0xFF) or
                                ((bytes[offset + 33].toLong() and 0xFF) shl 8) or
                                ((bytes[offset + 34].toLong() and 0xFF) shl 16) or
                                ((bytes[offset + 35].toLong() and 0xFF) shl 24)
                        val highUnp = (bytes[offset + 36].toLong() and 0xFF) or
                                ((bytes[offset + 37].toLong() and 0xFF) shl 8) or
                                ((bytes[offset + 38].toLong() and 0xFF) shl 16) or
                                ((bytes[offset + 39].toLong() and 0xFF) shl 24)
                        packSize = packSize or (highPack shl 32)
                        unpSize = unpSize or (highUnp shl 32)
                        nameOffset = offset + 40
                    }

                    if (nameOffset + nameSize <= length) {
                        val fileName = String(bytes, nameOffset, nameSize, Charsets.UTF_8).replace('\\', '/')
                        val isDir = (flags and 0x00E0) == 0x00E0 || fileName.endsWith('/')
                        val cleanPath = fileName.removeSuffix("/")
                        val shortName = cleanPath.substringAfterLast('/')

                        outList.add(
                            ArchiveEntryItem(
                                path = fileName,
                                name = shortName.ifBlank { fileName },
                                isDirectory = isDir,
                                sizeBytes = if (isDir) 0L else unpSize,
                                compressedSizeBytes = packSize,
                                formattedSize = if (isDir) "Klasör" else FileItem.formatSize(unpSize)
                            )
                        )
                    }
                    offset += headSize + packSize.toInt()
                    continue
                }
            } else if (type == 0x7B) { // End of Archive
                break
            }

            offset += headSize
        }
    }

    private fun parseRar5(bytes: ByteArray, outList: MutableList<ArchiveEntryItem>) {
        var offset = 8
        val length = bytes.size

        while (offset < length) {
            val headCrc = readVint(bytes, offset)
            offset += headCrc.bytesRead
            if (offset >= length) break

            val headSizeVint = readVint(bytes, offset)
            offset += headSizeVint.bytesRead
            val headDataEnd = offset + headSizeVint.value.toInt()
            if (headDataEnd > length) break

            val headTypeVint = readVint(bytes, offset)
            offset += headTypeVint.bytesRead

            val headFlagsVint = readVint(bytes, offset)
            offset += headFlagsVint.bytesRead

            var extraAreaSize = 0L
            if ((headFlagsVint.value and 0x0001L) != 0L) {
                val extraVint = readVint(bytes, offset)
                offset += extraVint.bytesRead
                extraAreaSize = extraVint.value
            }

            var dataSize = 0L
            if ((headFlagsVint.value and 0x0002L) != 0L) {
                val dataSizeVint = readVint(bytes, offset)
                offset += dataSizeVint.bytesRead
                dataSize = dataSizeVint.value
            }

            // HeadType 2 = File Header
            if (headTypeVint.value == 2L) {
                val fileFlagsVint = readVint(bytes, offset)
                offset += fileFlagsVint.bytesRead

                val unpSizeVint = readVint(bytes, offset)
                offset += unpSizeVint.bytesRead

                val fileAttrVint = readVint(bytes, offset)
                offset += fileAttrVint.bytesRead

                // Name length
                val nameLenVint = readVint(bytes, offset)
                offset += nameLenVint.bytesRead
                val nameLen = nameLenVint.value.toInt()

                if (offset + nameLen <= length) {
                    val name = String(bytes, offset, nameLen, Charsets.UTF_8).replace('\\', '/')
                    val isDir = (fileFlagsVint.value and 0x0001L) != 0L || name.endsWith('/')
                    val clean = name.removeSuffix("/")
                    val shortName = clean.substringAfterLast('/')

                    outList.add(
                        ArchiveEntryItem(
                            path = name,
                            name = shortName.ifBlank { name },
                            isDirectory = isDir,
                            sizeBytes = if (isDir) 0L else unpSizeVint.value,
                            compressedSizeBytes = dataSize,
                            formattedSize = if (isDir) "Klasör" else FileItem.formatSize(unpSizeVint.value)
                        )
                    )
                }
            } else if (headTypeVint.value == 5L) { // End of Archive
                break
            }

            offset = headDataEnd + dataSize.toInt()
        }
    }

    private data class VintResult(val value: Long, val bytesRead: Int)

    private fun readVint(bytes: ByteArray, startOffset: Int): VintResult {
        var result = 0L
        var shift = 0
        var count = 0
        var i = startOffset
        while (i < bytes.size && count < 10) {
            val b = bytes[i].toInt() and 0xFF
            count++
            i++
            result = result or ((b.toLong() and 0x7FL) shl shift)
            if ((b and 0x80) == 0) break
            shift += 7
        }
        return VintResult(result, count)
    }

    fun extractZip(archiveFile: File, targetDir: File): Boolean {
        return try {
            if (!targetDir.exists()) targetDir.mkdirs()
            ZipFile(archiveFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val destFile = File(targetDir, entry.name)
                    if (entry.isDirectory) {
                        destFile.mkdirs()
                    } else {
                        destFile.parentFile?.mkdirs()
                        zip.getInputStream(entry).use { input ->
                            FileOutputStream(destFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun extractZipSingle(archiveFile: File, entryPath: String, targetDir: File): Boolean {
        return try {
            if (!targetDir.exists()) targetDir.mkdirs()
            ZipFile(archiveFile).use { zip ->
                val entry = zip.getEntry(entryPath) ?: return false
                val destFile = File(targetDir, entry.name.substringAfterLast('/'))
                if (entry.isDirectory) {
                    destFile.mkdirs()
                } else {
                    destFile.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        FileOutputStream(destFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
