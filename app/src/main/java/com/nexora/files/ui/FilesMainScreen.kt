package com.nexora.files.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.files.model.FileType
import com.nexora.files.model.StorageDevice
import com.nexora.files.ui.viewers.ArchiveViewerDialog
import com.nexora.files.ui.viewers.ImageViewerDialog
import com.nexora.files.ui.viewers.PdfViewerDialog
import com.nexora.files.ui.viewers.TextViewerDialog
import com.nexora.files.ui.viewers.VideoPlayerDialog
import com.nexora.files.viewmodel.FilesUiState
import com.nexora.files.viewmodel.FilesViewModel
import com.nexora.files.viewmodel.NavCategory
import kotlinx.coroutines.delay

@Composable
fun FilesMainScreen(
    viewModel: FilesViewModel,
    onRequestAllFilesAccess: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(3000)
            viewModel.clearToast()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NexoraColors.Background)
            .systemBarsPadding()
    ) {
        val isCompact = maxWidth < 600.dp

        val mainContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isCompact) 8.dp else 14.dp)
            ) {
                if (isCompact) {
                    CompactPhoneTopHeader(
                        state = state,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onPasteClick = { viewModel.pasteToCurrentDirectory() },
                        onToggleViewMode = { viewModel.toggleViewMode() },
                        onToggleMultiSelect = { viewModel.toggleMultiSelectMode() },
                        onOpenScaleSettings = { viewModel.showScaleSettingsDialog() }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    PhonePathBar(
                        state = state,
                        onNavigateUp = { viewModel.navigateUp() },
                        onStorageSelect = { viewModel.selectStorage(it) }
                    )
                } else {
                    TopHeaderSection(
                        state = state,
                        onStorageSelect = { viewModel.selectStorage(it) },
                        onPasteClick = { viewModel.pasteToCurrentDirectory() },
                        onToggleViewMode = { viewModel.toggleViewMode() },
                        onToggleMultiSelect = { viewModel.toggleMultiSelectMode() },
                        onOpenScaleSettings = { viewModel.showScaleSettingsDialog() }
                    )
                }

                if (!state.hasAllFilesAccess) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AllFilesPermissionBanner(onRequestPermission = onRequestAllFilesAccess)
                }

                Spacer(modifier = Modifier.height(if (isCompact) 8.dp else 10.dp))

                Row(modifier = Modifier.fillMaxSize()) {
                    if (!isCompact) {
                        LeftCategorySidebar(
                            state = state,
                            activeCategory = state.activeCategory,
                            onStorageSelect = { viewModel.selectStorage(it) },
                            onCategorySelect = { viewModel.selectCategory(it) },
                            onRefresh = { viewModel.refresh() },
                            onOpenScaleSettings = { viewModel.showScaleSettingsDialog() }
                        )

                        Spacer(modifier = Modifier.width(14.dp))
                    }

                    RightFilesSection(
                        state = state,
                        isCompact = isCompact,
                        onItemClick = { viewModel.onFileItemClicked(it) },
                        onItemLongClick = { viewModel.showActionDialog(it) },
                        onSelectAll = { viewModel.selectAll() },
                        onCopySelected = { viewModel.copySelected(isCut = false) },
                        onCutSelected = { viewModel.copySelected(isCut = true) },
                        onDeleteSelected = { viewModel.deleteSelected() },
                        onCancelMultiSelect = { viewModel.clearSelection() }
                    )
                }
            }
        }

        if (isCompact) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = NexoraColors.Background,
                        modifier = Modifier.width(260.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                            LeftCategorySidebar(
                                state = state,
                                activeCategory = state.activeCategory,
                                onStorageSelect = {
                                    viewModel.selectStorage(it)
                                    scope.launch { drawerState.close() }
                                },
                                onCategorySelect = {
                                    viewModel.selectCategory(it)
                                    scope.launch { drawerState.close() }
                                },
                                onRefresh = {
                                    viewModel.refresh()
                                    scope.launch { drawerState.close() }
                                },
                                onOpenScaleSettings = {
                                    scope.launch { drawerState.close() }
                                    viewModel.showScaleSettingsDialog()
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                },
                content = mainContent
            )
        } else {
            mainContent()
        }

        state.toastMessage?.let { msg ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
                shape = RoundedCornerShape(8.dp),
                color = NexoraColors.CardFocused,
                border = BorderStroke(1.dp, NexoraColors.White)
            ) {
                Text(
                    text = msg,
                    color = NexoraColors.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        // Action Dialog (Sağ tık / Uzun basma menüsü)
        state.actionItem?.let { item ->
            TvActionDialog(
                item = item,
                onDismiss = { viewModel.dismissActionDialog() },
                onOpen = {
                    viewModel.dismissActionDialog()
                    viewModel.onFileItemClicked(item)
                },
                onCopy = { viewModel.copyItem(item, isCut = false) },
                onCut = { viewModel.copyItem(item, isCut = true) },
                onRename = { viewModel.showRenameDialog(item) },
                onDelete = { viewModel.deleteItem(item) },
                onChangeColor = if (item.isDirectory) { { viewModel.showColorPickerDialog(item) } } else null,
                onStartMultiSelect = {
                    viewModel.dismissActionDialog()
                    viewModel.toggleItemSelection(item)
                }
            )
        }

        // Rename Dialog
        state.renameItem?.let { item ->
            TvRenameDialog(
                item = item,
                onDismiss = { viewModel.dismissRenameDialog() },
                onConfirm = { newName -> viewModel.renameItem(item, newName) }
            )
        }

        // Folder Color Dialog
        state.colorPickerItem?.let { item ->
            TvFolderColorDialog(
                item = item,
                onDismiss = { viewModel.dismissColorPickerDialog() },
                onColorSelected = { colorVal -> viewModel.setFolderColor(item, colorVal) }
            )
        }

        // Scale & Display Settings Dialog
        if (state.isScaleSettingsOpen) {
            TvScaleSettingsDialog(
                currentUiScale = state.uiScaleLevel,
                currentGridSize = state.gridSizeLevel,
                onUiScaleChange = { viewModel.setUiScaleLevel(it) },
                onGridSizeChange = { viewModel.setGridSizeLevel(it) },
                onDismiss = { viewModel.dismissScaleSettingsDialog() }
            )
        }

        // Viewers
        state.activeViewerItem?.let { viewerFile ->
            when (viewerFile.type) {
                FileType.PDF -> {
                    PdfViewerDialog(
                        item = viewerFile,
                        onDismiss = { viewModel.dismissViewer() }
                    )
                }
                FileType.ARCHIVE -> {
                    ArchiveViewerDialog(
                        item = viewerFile,
                        onDismiss = { viewModel.dismissViewer() },
                        onExtractCompleted = { viewModel.refresh() }
                    )
                }
                FileType.TEXT, FileType.HTML -> {
                    TextViewerDialog(
                        item = viewerFile,
                        onDismiss = { viewModel.dismissViewer() }
                    )
                }
                FileType.VIDEO -> {
                    VideoPlayerDialog(
                        item = viewerFile,
                        onDismiss = { viewModel.dismissViewer() }
                    )
                }
                FileType.IMAGE -> {
                    val folderImages = remember(state.items) {
                        state.items.filter { it.type == FileType.IMAGE }
                    }
                    ImageViewerDialog(
                        initialItem = viewerFile,
                        allFolderImages = folderImages,
                        onDismiss = { viewModel.dismissViewer() }
                    )
                }
                else -> {}
            }
        }
    }
}

@Composable
fun CompactPhoneTopHeader(
    state: FilesUiState,
    onOpenDrawer: () -> Unit,
    onPasteClick: () -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleMultiSelect: () -> Unit,
    onOpenScaleSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(NexoraColors.SurfaceDark, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onOpenDrawer) {
                Icon(Icons.Default.Menu, contentDescription = "Menü", tint = NexoraColors.White)
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = NexoraColors.White,
                modifier = Modifier.size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("N", color = NexoraColors.Background, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "NEXORA",
                color = NexoraColors.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (state.clipboardFiles.isNotEmpty()) {
                TvFocusableCard(
                    modifier = Modifier.height(34.dp),
                    onClick = onPasteClick
                ) { _ ->
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Check, null, tint = NexoraColors.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${state.clipboardFiles.size}",
                            color = NexoraColors.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            IconButton(onClick = onToggleViewMode) {
                Icon(
                    imageVector = if (state.isGridMode) Icons.Default.Menu else Icons.Default.Home,
                    contentDescription = "Görünüm",
                    tint = NexoraColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(onClick = onToggleMultiSelect) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Çoklu Seçim",
                    tint = if (state.isMultiSelectMode) NexoraColors.GreenSuccess else NexoraColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(onClick = onOpenScaleSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Ölçek Ayarları",
                    tint = NexoraColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun PhonePathBar(
    state: FilesUiState,
    onNavigateUp: () -> Unit,
    onStorageSelect: (StorageDevice) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(NexoraColors.SurfaceDark, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.canNavigateUp) {
            TvFocusableCard(
                modifier = Modifier.size(32.dp),
                onClick = onNavigateUp
            ) { _ ->
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri",
                        tint = NexoraColors.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.activeCategory.title,
                color = NexoraColors.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = state.currentPath?.absolutePath ?: "/",
                color = NexoraColors.TextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (state.storages.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                state.storages.forEach { storage ->
                    val isSelected = storage == state.currentStorage
                    TvFocusableCard(
                        modifier = Modifier.height(28.dp),
                        onClick = { onStorageSelect(storage) },
                        isSelected = isSelected
                    ) { _ ->
                        Text(
                            text = if (storage.isUsb) "USB" else "Dahili",
                            color = if (isSelected) NexoraColors.White else NexoraColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AllFilesPermissionBanner(onRequestPermission: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = NexoraColors.CardFocused,
        border = BorderStroke(1.dp, NexoraColors.RedDanger),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Info, null, tint = NexoraColors.RedDanger, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Bluetooth ve tüm klasörleri görmek için Tüm Dosyalara Erişim izni verin.",
                    color = NexoraColors.White,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            TvFocusableCard(
                modifier = Modifier.height(32.dp),
                onClick = onRequestPermission
            ) { _ ->
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "İzin Ver",
                        color = NexoraColors.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun TopHeaderSection(
    state: FilesUiState,
    onStorageSelect: (StorageDevice) -> Unit,
    onPasteClick: () -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleMultiSelect: () -> Unit,
    onOpenScaleSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(NexoraColors.SurfaceDark, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand Title
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = NexoraColors.White,
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("N", color = NexoraColors.Background, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "NEXORA FILES",
                color = NexoraColors.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
        }

        // Storage Devices Pills & Controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.storages.forEach { storage ->
                val isSelected = storage == state.currentStorage
                TvFocusableCard(
                    modifier = Modifier.height(34.dp),
                    onClick = { onStorageSelect(storage) }
                ) { isFocused ->
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (storage.isUsb) Icons.Default.Share else FolderIcon,
                            contentDescription = null,
                            tint = if (isSelected || isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${storage.name} (${storage.freeFormatted} boş)",
                            color = if (isSelected || isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Paste Button
            if (state.clipboardFiles.isNotEmpty()) {
                TvFocusableCard(
                    modifier = Modifier.height(34.dp),
                    onClick = onPasteClick
                ) { isFocused ->
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Check, null, tint = NexoraColors.White, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isCut) "Buraya Taşı (${state.clipboardFiles.size})" else "Buraya Yapıştır (${state.clipboardFiles.size})",
                            color = NexoraColors.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // View Mode Toggle (Izgara / Liste)
            TvFocusableCard(
                modifier = Modifier.height(34.dp),
                onClick = onToggleViewMode
            ) { isFocused ->
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (state.isGridMode) Icons.Default.Menu else Icons.Default.Home,
                        contentDescription = null,
                        tint = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.isGridMode) "Izgara Kartlar" else "Liste Görünümü",
                        color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Multi-Select Toggle
            TvFocusableCard(
                modifier = Modifier.height(34.dp),
                onClick = onToggleMultiSelect
            ) { isFocused ->
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = if (state.isMultiSelectMode || isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.isMultiSelectMode) "Seçim Açık" else "Çoklu Seç",
                        color = if (state.isMultiSelectMode || isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (state.isMultiSelectMode) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            // Scale & Display Settings Button
            TvFocusableCard(
                modifier = Modifier.height(34.dp),
                onClick = onOpenScaleSettings
            ) { isFocused ->
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ölçek: ${state.uiScaleLevel.shortLabel}",
                        color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Breadcrumb Path
        Text(
            text = state.currentPath?.absolutePath ?: "/",
            color = NexoraColors.TextMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp)
        )
    }
}

@Composable
fun LeftCategorySidebar(
    state: FilesUiState,
    activeCategory: NavCategory,
    onStorageSelect: (StorageDevice) -> Unit,
    onCategorySelect: (NavCategory) -> Unit,
    onRefresh: () -> Unit,
    onOpenScaleSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .width(220.dp)
            .fillMaxHeight(),
        shape = RoundedCornerShape(12.dp),
        color = NexoraColors.SurfaceDark,
        border = BorderStroke(1.dp, NexoraColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // DEPOLAMA ALANLARI
            Text(
                text = "DEPOLAMA",
                color = NexoraColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 8.dp, bottom = 2.dp, top = 2.dp)
            )

            state.storages.forEach { storage ->
                val isSelected = storage == state.currentStorage
                CategoryButton(
                    title = if (storage.isUsb) "USB: ${storage.name.removePrefix("USB: ")}" else "Dahili Depolama",
                    icon = if (storage.isUsb) Icons.Default.Share else FolderIcon,
                    isSelected = isSelected,
                    onClick = { onStorageSelect(storage) }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // KATEGORİLER
            Text(
                text = "KATEGORİLER",
                color = NexoraColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
            )

            CategoryButton(
                title = "Dosya Gezgini",
                icon = FolderIcon,
                isSelected = activeCategory == NavCategory.EXPLORER,
                onClick = { onCategorySelect(NavCategory.EXPLORER) }
            )

            CategoryButton(
                title = "Uygulamalar (APK)",
                icon = Icons.Default.PlayArrow,
                isSelected = activeCategory == NavCategory.APKS,
                onClick = { onCategorySelect(NavCategory.APKS) }
            )

            CategoryButton(
                title = "Videolar",
                icon = Icons.Default.PlayArrow,
                isSelected = activeCategory == NavCategory.VIDEOS,
                onClick = { onCategorySelect(NavCategory.VIDEOS) }
            )

            CategoryButton(
                title = "Müzikler",
                icon = Icons.Default.Star,
                isSelected = activeCategory == NavCategory.MUSIC,
                onClick = { onCategorySelect(NavCategory.MUSIC) }
            )

            CategoryButton(
                title = "İndirilenler",
                icon = Icons.Default.Info,
                isSelected = activeCategory == NavCategory.DOWNLOADS,
                onClick = { onCategorySelect(NavCategory.DOWNLOADS) }
            )

            CategoryButton(
                title = "Bluetooth",
                icon = Icons.Default.Share,
                isSelected = activeCategory == NavCategory.BLUETOOTH,
                onClick = { onCategorySelect(NavCategory.BLUETOOTH) }
            )

            Spacer(modifier = Modifier.weight(1f))

            CategoryButton(
                title = "Görünüm & Ölçek",
                icon = Icons.Default.Settings,
                isSelected = false,
                onClick = onOpenScaleSettings
            )

            CategoryButton(
                title = "Yenile",
                icon = Icons.Default.Refresh,
                isSelected = false,
                onClick = onRefresh
            )
        }
    }
}

@Composable
fun CategoryButton(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    TvFocusableCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        onClick = onClick
    ) { isFocused ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected || isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                color = if (isSelected || isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RightFilesSection(
    state: FilesUiState,
    isCompact: Boolean = false,
    onItemClick: (com.nexora.files.model.FileItem) -> Unit,
    onItemLongClick: (com.nexora.files.model.FileItem) -> Unit,
    onSelectAll: () -> Unit,
    onCopySelected: () -> Unit,
    onCutSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onCancelMultiSelect: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(12.dp),
        color = NexoraColors.SurfaceDark,
        border = BorderStroke(1.dp, NexoraColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(if (isCompact) 8.dp else 10.dp)) {

            // Çoklu Seçim Aksiyon Çubuğu
            if (state.isMultiSelectMode) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NexoraColors.CardDefault,
                    border = BorderStroke(1.dp, NexoraColors.BorderFocused),
                    modifier = Modifier.fillMaxWidth().wrapContentHeight()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${state.selectedPaths.size} seçili",
                            color = NexoraColors.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )

                        TvFocusableCard(modifier = Modifier.height(30.dp), onClick = onSelectAll) { isFocused ->
                            Text("Tümünü Seç", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }

                        TvFocusableCard(modifier = Modifier.height(30.dp), onClick = onCopySelected) { isFocused ->
                            Text("Kopyala", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }

                        TvFocusableCard(modifier = Modifier.height(30.dp), onClick = onCutSelected) { isFocused ->
                            Text("Kes (Taşı)", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }

                        TvFocusableCard(modifier = Modifier.height(30.dp), onClick = onDeleteSelected, isDanger = true) { isFocused ->
                            Text("Sil", color = if (isFocused) NexoraColors.RedDanger else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }

                        TvFocusableCard(modifier = Modifier.height(30.dp), onClick = onCancelMultiSelect) { isFocused ->
                            Text("İptal", color = if (isFocused) NexoraColors.White else NexoraColors.TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Dosya Listesi / Izgarası
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    state.isLoading -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = NexoraColors.White, modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Taranıyor...", color = NexoraColors.TextSecondary, fontSize = 13.sp)
                        }
                    }
                    state.items.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Info, null, tint = NexoraColors.TextMuted, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Bu klasör boş", color = NexoraColors.TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Herhangi bir dosya bulunamadı.", color = NexoraColors.TextMuted, fontSize = 12.sp)
                        }
                    }
                    state.isGridMode -> {
                        // Bilgisayardaki gibi yatay masaüstü kartları ızgarası
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = state.gridSizeLevel.minGridSizeDp.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp, start = 4.dp, end = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.items, key = { it.file.absolutePath }) { item ->
                                FileItemGridCard(
                                    item = item,
                                    isMultiSelectMode = state.isMultiSelectMode,
                                    gridSizeLevel = state.gridSizeLevel,
                                    onClick = { onItemClick(item) },
                                    onLongClick = { onItemLongClick(item) }
                                )
                            }
                        }
                    }
                    else -> {
                        // Liste Görünümü
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp, start = 4.dp, end = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(state.items, key = { it.file.absolutePath }) { item ->
                                FileItemCard(
                                    item = item,
                                    isMultiSelectMode = state.isMultiSelectMode,
                                    gridSizeLevel = state.gridSizeLevel,
                                    onClick = { onItemClick(item) },
                                    onLongClick = { onItemLongClick(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
