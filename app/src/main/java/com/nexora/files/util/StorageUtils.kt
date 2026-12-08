package com.nexora.files.util

import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import com.nexora.files.model.StorageDevice
import java.io.BufferedReader
import java.io.File
import java.io.FileReader

object StorageUtils {

    fun getStorageDevices(context: Context): List<StorageDevice> {
        val list = mutableListOf<StorageDevice>()
        val seenPaths = mutableSetOf<String>()

        // 1. Dahili Depolama (Internal Storage)
        try {
            val internal = Environment.getExternalStorageDirectory()
            if (internal != null && internal.exists()) {
                val stat = StatFs(internal.absolutePath)
                val total = stat.totalBytes
                val free = stat.availableBytes
                list.add(
                    StorageDevice(
                        name = "Dahili Depolama",
                        rootFile = internal,
                        isUsb = false,
                        totalBytes = total,
                        freeBytes = free
                    )
                )
                seenPaths.add(internal.absolutePath)
                seenPaths.add(internal.canonicalPath)
            }
        } catch (_: Exception) {}

        // 2. StorageManager (Resmi Android API)
        try {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            if (sm != null) {
                val volumes = sm.storageVolumes
                for (vol in volumes) {
                    val isPrimary = vol.isPrimary
                    if (!isPrimary) {
                        var mountPath: String? = null
                        // Android 9/10 reflection getPath()
                        try {
                            val getPathMethod = vol.javaClass.getMethod("getPath")
                            mountPath = getPathMethod.invoke(vol) as? String
                        } catch (_: Exception) {}

                        // Android 11+ getDirectory()
                        if (mountPath == null) {
                            try {
                                val getDirMethod = vol.javaClass.getMethod("getDirectory")
                                val dir = getDirMethod.invoke(vol) as? File
                                mountPath = dir?.absolutePath
                            } catch (_: Exception) {}
                        }

                        if (mountPath != null) {
                            val file = File(mountPath)
                            if (file.exists() && !seenPaths.contains(file.absolutePath)) {
                                addDevice(list, seenPaths, file, vol.getDescription(context) ?: "USB Bellek")
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 3. /proc/mounts Dosyasını Okuma (En Güvenilir Linux/Android Yöntemi)
        try {
            val mountsFile = File("/proc/mounts")
            if (mountsFile.exists() && mountsFile.canRead()) {
                BufferedReader(FileReader(mountsFile)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val currentLine = line ?: continue
                        val tokens = currentLine.split("\\s+".toRegex())
                        if (tokens.size >= 2) {
                            val mountPoint = tokens[1]
                            // /storage/ altındaki emulated/self harici tüm bağlama noktaları USB/SD'dir
                            if (mountPoint.startsWith("/storage/") &&
                                !mountPoint.contains("/emulated") &&
                                !mountPoint.contains("/self") &&
                                mountPoint != "/storage"
                            ) {
                                val file = File(mountPoint)
                                if (file.exists() && !seenPaths.contains(file.absolutePath)) {
                                    val usbName = "USB: ${file.name}"
                                    addDevice(list, seenPaths, file, usbName)
                                }
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 4. getExternalFilesDirs & getExternalMediaDirs Taraması
        try {
            val dirs = context.getExternalFilesDirs(null)
            if (dirs != null) {
                for (dir in dirs) {
                    if (dir != null) {
                        var root: File? = dir
                        while (root != null && root.parentFile != null && root.parentFile?.absolutePath != "/storage") {
                            root = root.parentFile
                        }
                        if (root != null && root.exists() && !seenPaths.contains(root.absolutePath)) {
                            if (!root.absolutePath.contains("emulated") && root.absolutePath != "/storage") {
                                addDevice(list, seenPaths, root, "USB: ${root.name}")
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 5. Bilinen doğrudan USB dizinleri kontrolü (/storage/ altı ve /mnt/media_rw)
        try {
            val storageRoot = File("/storage")
            storageRoot.listFiles()?.forEach { f ->
                if (f.isDirectory && f.name != "emulated" && f.name != "self" && !seenPaths.contains(f.absolutePath)) {
                    addDevice(list, seenPaths, f, "USB: ${f.name}")
                }
            }
        } catch (_: Exception) {}

        return list
    }

    private fun addDevice(list: MutableList<StorageDevice>, seen: MutableSet<String>, file: File, label: String) {
        seen.add(file.absolutePath)
        try {
            seen.add(file.canonicalPath)
        } catch (_: Exception) {}

        var total = 0L
        var free = 0L
        try {
            val stat = StatFs(file.absolutePath)
            total = stat.totalBytes
            free = stat.availableBytes
        } catch (_: Exception) {}

        list.add(
            StorageDevice(
                name = label,
                rootFile = file,
                isUsb = true,
                totalBytes = total,
                freeBytes = free
            )
        )
    }
}
