package com.nexora.files.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.files.model.FileItem
import com.nexora.files.model.FileType
import com.nexora.files.model.StorageDevice
import com.nexora.files.util.FileUtils
import com.nexora.files.util.FolderColorStore
import com.nexora.files.util.GridSizeLevel
import com.nexora.files.util.ScaleSettingsStore
import com.nexora.files.util.StorageUtils
import com.nexora.files.util.UiScaleLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class NavCategory(val title: String) {
    EXPLORER("Gezgin"),
    APKS("Uygulamalar (APK)"),
    VIDEOS("Videolar"),
    MUSIC("Müzikler"),
    DOWNLOADS("İndirilenler"),
    BLUETOOTH("Bluetooth")
}

data class FilesUiState(
    val currentPath: File? = null,
    val items: List<FileItem> = emptyList(),
    val storages: List<StorageDevice> = emptyList(),
    val currentStorage: StorageDevice? = null,
    val activeCategory: NavCategory = NavCategory.EXPLORER,
    val isLoading: Boolean = false,
    val isGridMode: Boolean = true, // Bilgisayardaki gibi yatay ızgara kart görünümü
    val isMultiSelectMode: Boolean = false,
    val selectedPaths: Set<String> = emptySet(),
    val actionItem: FileItem? = null,
    val renameItem: FileItem? = null,
    val colorPickerItem: FileItem? = null,
    val clipboardFiles: List<File> = emptyList(),
    val isCut: Boolean = false,
    val toastMessage: String? = null,
    val activeViewerItem: FileItem? = null,
    val uiScaleLevel: UiScaleLevel = UiScaleLevel.EXTRA_LARGE,
    val gridSizeLevel: GridSizeLevel = GridSizeLevel.LARGE,
    val isScaleSettingsOpen: Boolean = false,
    val hasAllFilesAccess: Boolean = true
) {
    val canNavigateUp: Boolean
        get() = activeCategory == NavCategory.EXPLORER &&
            currentPath != null &&
            currentStorage != null &&
            currentPath.absolutePath != currentStorage.rootFile.absolutePath
}

class FilesViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(FilesUiState())
    val uiState = _uiState.asStateFlow()

    private val pathStack = mutableListOf<File>()

    init {
        val savedUiScale = ScaleSettingsStore.getUiScaleLevel(application)
        val savedGridSize = ScaleSettingsStore.getGridSizeLevel(application)
        _uiState.value = _uiState.value.copy(
            uiScaleLevel = savedUiScale,
            gridSizeLevel = savedGridSize
        )
        loadStorages()
    }

    fun loadStorages() {
        viewModelScope.launch {
            val storages = withContext(Dispatchers.IO) {
                StorageUtils.getStorageDevices(getApplication())
            }

            val prevStorage = _uiState.value.currentStorage
            val matchedCurrent = storages.find { it.rootFile.absolutePath == prevStorage?.rootFile?.absolutePath }
                ?: storages.firstOrNull()

            val newlyAddedUsb = storages.find { it.isUsb && (_uiState.value.storages.none { old -> old.rootFile.absolutePath == it.rootFile.absolutePath }) }

            val selected = newlyAddedUsb ?: matchedCurrent
            val toast = if (newlyAddedUsb != null && _uiState.value.storages.isNotEmpty()) "USB Bellek Algılandı: ${newlyAddedUsb.name}" else null

            _uiState.value = _uiState.value.copy(
                storages = storages,
                currentStorage = selected,
                currentPath = _uiState.value.currentPath ?: selected?.rootFile,
                toastMessage = toast ?: _uiState.value.toastMessage
            )

            if (_uiState.value.items.isEmpty() && selected != null) {
                loadDirectory(selected.rootFile)
            }
        }
    }

    fun toggleViewMode() {
        _uiState.value = _uiState.value.copy(isGridMode = !_uiState.value.isGridMode)
    }

    fun toggleMultiSelectMode() {
        val nextMode = !_uiState.value.isMultiSelectMode
        _uiState.value = _uiState.value.copy(
            isMultiSelectMode = nextMode,
            selectedPaths = if (!nextMode) emptySet() else _uiState.value.selectedPaths
        )
        updateItemsSelectionState()
    }

    fun toggleItemSelection(item: FileItem) {
        val path = item.file.absolutePath
        val current = _uiState.value.selectedPaths.toMutableSet()
        if (current.contains(path)) {
            current.remove(path)
        } else {
            current.add(path)
        }
        _uiState.value = _uiState.value.copy(
            selectedPaths = current,
            isMultiSelectMode = current.isNotEmpty()
        )
        updateItemsSelectionState()
    }

    fun selectAll() {
        val allPaths = _uiState.value.items.map { it.file.absolutePath }.toSet()
        _uiState.value = _uiState.value.copy(
            selectedPaths = allPaths,
            isMultiSelectMode = true
        )
        updateItemsSelectionState()
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            selectedPaths = emptySet(),
            isMultiSelectMode = false
        )
        updateItemsSelectionState()
    }

    private fun updateItemsSelectionState() {
        val paths = _uiState.value.selectedPaths
        val updated = _uiState.value.items.map {
            it.copy(isSelected = paths.contains(it.file.absolutePath))
        }
        _uiState.value = _uiState.value.copy(items = updated)
    }

    fun copySelected(isCut: Boolean) {
        val selected = _uiState.value.items
            .filter { _uiState.value.selectedPaths.contains(it.file.absolutePath) }
            .map { it.file }

        if (selected.isEmpty()) return

        _uiState.value = _uiState.value.copy(
            clipboardFiles = selected,
            isCut = isCut,
            isMultiSelectMode = false,
            selectedPaths = emptySet(),
            toastMessage = "${selected.size} öğe " + (if (isCut) "kesildi (taşınacak)" else "kopyalandı")
        )
        updateItemsSelectionState()
    }

    fun deleteSelected() {
        val selected = _uiState.value.items
            .filter { _uiState.value.selectedPaths.contains(it.file.absolutePath) }
            .map { it.file }

        if (selected.isEmpty()) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            var deletedCount = 0
            withContext(Dispatchers.IO) {
                for (f in selected) {
                    if (FileUtils.deleteFileOrDirectory(f)) deletedCount++
                }
            }
            _uiState.value = _uiState.value.copy(
                isMultiSelectMode = false,
                selectedPaths = emptySet(),
                isLoading = false,
                toastMessage = "$deletedCount öğe silindi."
            )
            refresh()
        }
    }

    fun selectStorage(storage: StorageDevice) {
        pathStack.clear()
        clearSelection()
        _uiState.value = _uiState.value.copy(
            currentStorage = storage,
            currentPath = storage.rootFile,
            activeCategory = NavCategory.EXPLORER,
            toastMessage = "${storage.name} seçildi"
        )
        loadDirectory(storage.rootFile)
    }

    fun selectCategory(category: NavCategory) {
        clearSelection()
        _uiState.value = _uiState.value.copy(activeCategory = category)
        val storage = _uiState.value.currentStorage ?: return

        when (category) {
            NavCategory.EXPLORER -> {
                loadDirectory(_uiState.value.currentPath ?: storage.rootFile)
            }
            NavCategory.DOWNLOADS -> {
                val dl = File(storage.rootFile, "Download")
                if (dl.exists()) {
                    loadDirectory(dl)
                } else {
                    loadDirectory(storage.rootFile)
                }
            }
            NavCategory.BLUETOOTH -> {
                val candidates = listOf(
                    File(storage.rootFile, "bluetooth"),
                    File(storage.rootFile, "Bluetooth"),
                    File(storage.rootFile, "Download/bluetooth"),
                    File(storage.rootFile, "Download/Bluetooth"),
                    File(storage.rootFile, "Documents/bluetooth")
                )
                val btDir = candidates.firstOrNull { it.exists() && it.isDirectory }
                if (btDir != null) {
                    loadDirectory(btDir)
                } else {
                    _uiState.value = _uiState.value.copy(
                        items = emptyList(),
                        toastMessage = if (!_uiState.value.hasAllFilesAccess) {
                            "Bluetooth klasörünü görmek için Tüm Dosyalara Erişim izni verin."
                        } else {
                            "Bluetooth klasörü bulunamadı (henüz Bluetooth ile dosya alınmamış olabilir)."
                        }
                    )
                }
            }
            NavCategory.APKS -> filterFilesByType(listOf(FileType.APK))
            NavCategory.VIDEOS -> filterFilesByType(listOf(FileType.VIDEO))
            NavCategory.MUSIC -> filterFilesByType(listOf(FileType.AUDIO))
        }
    }

    private fun filterFilesByType(types: List<FileType>) {
        val root = _uiState.value.currentStorage?.rootFile ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val filtered = withContext(Dispatchers.IO) {
                val results = mutableListOf<FileItem>()
                scanRecursive(root, types, results, maxDepth = 4, maxItems = 200)
                results.sortedByDescending { it.file.lastModified() }
            }
            _uiState.value = _uiState.value.copy(
                items = filtered,
                isLoading = false
            )
        }
    }

    private fun scanRecursive(dir: File, targetTypes: List<FileType>, outList: MutableList<FileItem>, maxDepth: Int, maxItems: Int) {
        if (maxDepth <= 0 || outList.size >= maxItems) return
        val files = dir.listFiles() ?: return
        for (f in files) {
            if (f.name.startsWith(".")) continue
            if (f.isDirectory) {
                if (f.name != "Android") {
                    scanRecursive(f, targetTypes, outList, maxDepth - 1, maxItems)
                }
            } else {
                val item = FileItem.fromFile(f)
                if (item.type in targetTypes) {
                    outList.add(item)
                    if (outList.size >= maxItems) return
                }
            }
        }
    }

    fun loadDirectory(directory: File) {
        if (!directory.exists() || !directory.isDirectory) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, currentPath = directory)
            val context = getApplication<Application>()
            val items = withContext(Dispatchers.IO) {
                val list = directory.listFiles() ?: emptyArray()
                list.filter { !it.name.startsWith(".") }
                    .map { f ->
                        val color = if (f.isDirectory) FolderColorStore.getColorForFolder(context, f.absolutePath) else null
                        val isSel = _uiState.value.selectedPaths.contains(f.absolutePath)
                        FileItem.fromFile(f, customColor = color, isSelected = isSel)
                    }
                    .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase(Locale.ROOT) }))
            }
            _uiState.value = _uiState.value.copy(
                items = items,
                isLoading = false
            )
        }
    }

    fun onFileItemClicked(item: FileItem) {
        if (_uiState.value.isMultiSelectMode) {
            toggleItemSelection(item)
            return
        }

        if (item.isDirectory) {
            _uiState.value.currentPath?.let { pathStack.add(it) }
            loadDirectory(item.file)
        } else if (item.type in listOf(FileType.PDF, FileType.ARCHIVE, FileType.TEXT, FileType.HTML, FileType.VIDEO, FileType.IMAGE)) {
            _uiState.value = _uiState.value.copy(activeViewerItem = item)
        } else {
            FileUtils.openFile(getApplication(), item.file, item.type)
        }
    }

    fun dismissViewer() {
        _uiState.value = _uiState.value.copy(activeViewerItem = null)
    }

    fun handleBackPress(): Boolean {
        if (_uiState.value.isScaleSettingsOpen) {
            _uiState.value = _uiState.value.copy(isScaleSettingsOpen = false)
            return true
        }

        if (_uiState.value.activeViewerItem != null) {
            _uiState.value = _uiState.value.copy(activeViewerItem = null)
            return true
        }

        if (_uiState.value.colorPickerItem != null) {
            _uiState.value = _uiState.value.copy(colorPickerItem = null)
            return true
        }

        if (_uiState.value.actionItem != null || _uiState.value.renameItem != null) {
            _uiState.value = _uiState.value.copy(actionItem = null, renameItem = null)
            return true
        }

        if (_uiState.value.isMultiSelectMode) {
            clearSelection()
            return true
        }

        if (pathStack.isNotEmpty()) {
            val previous = pathStack.removeAt(pathStack.size - 1)
            loadDirectory(previous)
            return true
        }

        if (_uiState.value.activeCategory != NavCategory.EXPLORER) {
            selectCategory(NavCategory.EXPLORER)
            return true
        }

        return false
    }

    fun showActionDialog(item: FileItem) {
        _uiState.value = _uiState.value.copy(actionItem = item)
    }

    fun dismissActionDialog() {
        _uiState.value = _uiState.value.copy(actionItem = null)
    }

    fun showRenameDialog(item: FileItem) {
        _uiState.value = _uiState.value.copy(actionItem = null, renameItem = item)
    }

    fun dismissRenameDialog() {
        _uiState.value = _uiState.value.copy(renameItem = null)
    }

    fun showColorPickerDialog(item: FileItem) {
        _uiState.value = _uiState.value.copy(actionItem = null, colorPickerItem = item)
    }

    fun dismissColorPickerDialog() {
        _uiState.value = _uiState.value.copy(colorPickerItem = null)
    }

    fun setFolderColor(item: FileItem, colorValue: Long?) {
        val context = getApplication<Application>()
        if (colorValue != null) {
            FolderColorStore.setColorForFolder(context, item.file.absolutePath, colorValue)
        } else {
            FolderColorStore.resetColorForFolder(context, item.file.absolutePath)
        }
        dismissColorPickerDialog()
        refresh()
    }

    fun deleteItem(item: FileItem) {
        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                FileUtils.deleteFileOrDirectory(item.file)
            }
            dismissActionDialog()
            if (success) {
                refresh()
                _uiState.value = _uiState.value.copy(toastMessage = "Silindi: ${item.name}")
            } else {
                _uiState.value = _uiState.value.copy(toastMessage = "Silme başarısız oldu!")
            }
        }
    }

    fun renameItem(item: FileItem, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank() || trimmed == item.name) {
            dismissRenameDialog()
            return
        }
        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                FileUtils.renameFile(item.file, trimmed)
            }
            dismissRenameDialog()
            if (success) {
                refresh()
                _uiState.value = _uiState.value.copy(toastMessage = "Yeniden adlandırıldı: $trimmed")
            } else {
                _uiState.value = _uiState.value.copy(toastMessage = "İsim değiştirilemedi!")
            }
        }
    }

    fun copyItem(item: FileItem, isCut: Boolean = false) {
        _uiState.value = _uiState.value.copy(
            clipboardFiles = listOf(item.file),
            isCut = isCut,
            actionItem = null,
            toastMessage = if (isCut) "'${item.name}' taşınacak (hedef klasörde 'Yapıştır'a basın)" else "'${item.name}' kopyalandı"
        )
    }

    fun pasteToCurrentDirectory() {
        val files = _uiState.value.clipboardFiles
        val destDir = _uiState.value.currentPath ?: return
        if (files.isEmpty()) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            var successCount = 0
            withContext(Dispatchers.IO) {
                for (src in files) {
                    val ok = FileUtils.copyFileOrDirectory(src, destDir)
                    if (ok) {
                        successCount++
                        if (_uiState.value.isCut) {
                            FileUtils.deleteFileOrDirectory(src)
                        }
                    }
                }
            }
            _uiState.value = _uiState.value.copy(
                clipboardFiles = emptyList(),
                isCut = false,
                isLoading = false,
                toastMessage = "$successCount öğe yapıştırıldı."
            )
            refresh()
        }
    }

    fun refresh() {
        loadStorages()
        _uiState.value.currentPath?.let { loadDirectory(it) }
    }

    fun updateAllFilesAccess(granted: Boolean) {
        val prev = _uiState.value.hasAllFilesAccess
        _uiState.value = _uiState.value.copy(hasAllFilesAccess = granted)
        if (!prev && granted) {
            refresh()
        }
    }

    fun navigateUp(): Boolean {
        if (pathStack.isNotEmpty()) {
            val previous = pathStack.removeAt(pathStack.size - 1)
            loadDirectory(previous)
            return true
        }
        val current = _uiState.value.currentPath
        val root = _uiState.value.currentStorage?.rootFile
        if (current != null && root != null && current.absolutePath != root.absolutePath) {
            val parent = current.parentFile
            if (parent != null && parent.exists()) {
                loadDirectory(parent)
                return true
            }
        }
        return false
    }

    fun clearToast() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    fun showScaleSettingsDialog() {
        _uiState.value = _uiState.value.copy(isScaleSettingsOpen = true)
    }

    fun dismissScaleSettingsDialog() {
        _uiState.value = _uiState.value.copy(isScaleSettingsOpen = false)
    }

    fun setUiScaleLevel(level: UiScaleLevel) {
        ScaleSettingsStore.setUiScaleLevel(getApplication(), level)
        _uiState.value = _uiState.value.copy(uiScaleLevel = level)
    }

    fun setGridSizeLevel(level: GridSizeLevel) {
        ScaleSettingsStore.setGridSizeLevel(getApplication(), level)
        _uiState.value = _uiState.value.copy(gridSizeLevel = level)
    }
}
