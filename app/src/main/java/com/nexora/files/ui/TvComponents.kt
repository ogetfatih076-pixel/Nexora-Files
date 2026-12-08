package com.nexora.files.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nexora.files.model.FileItem
import com.nexora.files.model.FileType
import com.nexora.files.util.FolderColorStore
import com.nexora.files.util.GridSizeLevel
import com.nexora.files.util.UiScaleLevel
import kotlinx.coroutines.delay

val FolderIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Folder",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(fill = SolidColor(Color.White)) {
        moveTo(10f, 4f)
        lineTo(4f, 4f)
        curveTo(2.9f, 4f, 2.01f, 4.9f, 2.01f, 6f)
        lineTo(2f, 18f)
        curveTo(2f, 19.1f, 2.9f, 20f, 4f, 20f)
        lineTo(20f, 20f)
        curveTo(21.1f, 20f, 22f, 19.1f, 22f, 18f)
        lineTo(22f, 8f)
        curveTo(22f, 6.9f, 21.1f, 6f, 20f, 6f)
        lineTo(12f, 6f)
        lineTo(10f, 4f)
        close()
    }.build()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvFocusableCard(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    isDanger: Boolean = false,
    isSelected: Boolean = false,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(targetValue = if (isFocused) 1.02f else 1.0f, label = "scale")

    var cardModifier = modifier
        .zIndex(if (isFocused) 10f else 0f)
        .scale(scale)
        .onFocusChanged { isFocused = it.isFocused }
        .focusable()
        .combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )

    if (focusRequester != null) {
        cardModifier = cardModifier.focusRequester(focusRequester)
    }

    val borderColor = when {
        isFocused && isDanger -> NexoraColors.RedDanger
        isFocused -> NexoraColors.BorderFocused
        isSelected -> NexoraColors.White
        else -> NexoraColors.BorderSubtle
    }

    val bgColor = when {
        isFocused -> NexoraColors.CardFocused
        isSelected -> NexoraColors.SurfaceDark
        else -> NexoraColors.CardDefault
    }

    Surface(
        modifier = cardModifier,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(if (isFocused || isSelected) 2.dp else 1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.wrapContentSize(),
            content = { content(isFocused) }
        )
    }
}

/**
 * Bilgisayardaki gibi yatay/ızgara masaüstü kartı
 */
@Composable
fun FileItemGridCard(
    item: FileItem,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    gridSizeLevel: GridSizeLevel = GridSizeLevel.LARGE
) {
    TvFocusableCard(
        modifier = modifier
            .fillMaxWidth()
            .height(gridSizeLevel.cardHeightDp.dp),
        onClick = onClick,
        onLongClick = onLongClick,
        isSelected = item.isSelected
    ) { isFocused ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Üst Rozet & Çoklu Seçim İşareti
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isMultiSelectMode || item.isSelected) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (item.isSelected) NexoraColors.White else NexoraColors.CardDefault,
                        border = BorderStroke(1.dp, if (item.isSelected) NexoraColors.White else NexoraColors.TextMuted),
                        modifier = Modifier.size(16.dp)
                    ) {
                        if (item.isSelected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Check, null, tint = NexoraColors.Background, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.size(16.dp))
                }

                val tag = when (item.type) {
                    FileType.APK -> "APK"
                    FileType.PDF -> "PDF"
                    FileType.ARCHIVE -> "ZIP"
                    FileType.VIDEO -> "VİDEO"
                    FileType.IMAGE -> "RESİM"
                    FileType.TEXT -> "METİN"
                    FileType.HTML -> "HTML"
                    FileType.AUDIO -> "MÜZİK"
                    else -> null
                }
                if (tag != null) {
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = if (isFocused) NexoraColors.White else NexoraColors.SurfaceDark,
                        border = BorderStroke(1.dp, if (isFocused) NexoraColors.White else NexoraColors.BorderSubtle)
                    ) {
                        Text(
                            text = tag,
                            color = if (isFocused) NexoraColors.Background else NexoraColors.TextPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Dosya İkonu (Klasör rengi destekli)
            val icon = getFileIcon(item.type)
            val iconColor = if (item.type == FileType.FOLDER && item.customColor != null) {
                Color(item.customColor)
            } else if (isFocused) {
                NexoraColors.White
            } else {
                NexoraColors.LightGray
            }

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(gridSizeLevel.iconSizeDp.dp)
            )

            // İsim ve Boyut
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = item.name,
                    color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                    fontSize = gridSizeLevel.nameFontSizeSp.sp,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.sizeFormatted,
                    color = if (isFocused) NexoraColors.LightGray else NexoraColors.TextMuted,
                    fontSize = gridSizeLevel.subFontSizeSp.sp
                )
            }
        }
    }
}

/**
 * Klasik Liste Görünümü Kartı
 */
@Composable
fun FileItemCard(
    item: FileItem,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    gridSizeLevel: GridSizeLevel = GridSizeLevel.LARGE
) {
    TvFocusableCard(
        modifier = modifier
            .fillMaxWidth()
            .height(gridSizeLevel.listHeightDp.dp),
        onClick = onClick,
        onLongClick = onLongClick,
        isSelected = item.isSelected
    ) { isFocused ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (isMultiSelectMode || item.isSelected) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (item.isSelected) NexoraColors.White else NexoraColors.CardDefault,
                        border = BorderStroke(1.dp, if (item.isSelected) NexoraColors.White else NexoraColors.TextMuted),
                        modifier = Modifier.size(18.dp)
                    ) {
                        if (item.isSelected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Check, null, tint = NexoraColors.Background, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }

                val icon = getFileIcon(item.type)
                val iconColor = if (item.type == FileType.FOLDER && item.customColor != null) {
                    Color(item.customColor)
                } else if (isFocused) {
                    NexoraColors.White
                } else {
                    NexoraColors.LightGray
                }

                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(gridSizeLevel.listIconSizeDp.dp)
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = item.name,
                        color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                        fontSize = gridSizeLevel.listNameFontSizeSp.sp,
                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "${item.sizeFormatted}  •  ${item.lastModifiedFormatted}",
                        color = if (isFocused) NexoraColors.LightGray else NexoraColors.TextMuted,
                        fontSize = (gridSizeLevel.listNameFontSizeSp - 3).coerceAtLeast(10).sp
                    )
                }
            }

            if (item.isDirectory) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = if (isFocused) NexoraColors.White else NexoraColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                val tag = when (item.type) {
                    FileType.APK -> "APK KUR"
                    FileType.PDF -> "PDF OKU"
                    FileType.ARCHIVE -> "ARŞİV"
                    FileType.VIDEO -> "OYNAT"
                    FileType.IMAGE -> "GÖRÜNTÜLE"
                    FileType.TEXT -> "METİN"
                    FileType.HTML -> "WEB / HTML"
                    FileType.AUDIO -> "MÜZİK"
                    else -> null
                }
                if (tag != null) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (isFocused) NexoraColors.White else NexoraColors.SurfaceDark,
                        border = BorderStroke(1.dp, if (isFocused) NexoraColors.White else NexoraColors.BorderSubtle)
                    ) {
                        Text(
                            text = tag,
                            color = if (isFocused) NexoraColors.Background else NexoraColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

fun getFileIcon(type: FileType): ImageVector {
    return when (type) {
        FileType.FOLDER -> FolderIcon
        FileType.APK -> Icons.Default.PlayArrow
        FileType.VIDEO -> Icons.Default.PlayArrow
        FileType.AUDIO -> Icons.Default.PlayArrow
        FileType.IMAGE -> Icons.Default.Star
        FileType.ARCHIVE -> Icons.Default.Info
        FileType.PDF -> Icons.Default.Info
        FileType.TEXT -> Icons.Default.Edit
        FileType.HTML -> Icons.Default.Share
        FileType.OTHER -> Icons.Default.Info
    }
}

/**
 * Öğeler için Aksiyon Menüsü Dialog'u
 */
@Composable
fun TvActionDialog(
    item: FileItem,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onChangeColor: (() -> Unit)? = null,
    onStartMultiSelect: (() -> Unit)? = null
) {
    val initialFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { initialFocus.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = NexoraColors.SurfaceDark,
            border = BorderStroke(2.dp, NexoraColors.BorderSubtle),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.94f)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val iconColor = if (item.type == FileType.FOLDER && item.customColor != null) {
                    Color(item.customColor)
                } else {
                    NexoraColors.White
                }

                Icon(
                    imageVector = getFileIcon(item.type),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(42.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.name,
                    color = NexoraColors.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.sizeFormatted}  •  ${item.lastModifiedFormatted}",
                    color = NexoraColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                val actionBtnModifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)

                // Aç / Kur
                TvFocusableCard(
                    modifier = actionBtnModifier,
                    onClick = onOpen,
                    focusRequester = initialFocus
                ) { isFocused ->
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(if (item.type == FileType.APK) "Uygulamayı Kur (APK)" else "Aç", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                // Klasör Rengi Değiştir (Sadece klasörler için)
                if (item.isDirectory && onChangeColor != null) {
                    TvFocusableCard(modifier = actionBtnModifier, onClick = onChangeColor) { isFocused ->
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Star, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Klasör Rengini Değiştir", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Kopyala
                TvFocusableCard(modifier = actionBtnModifier, onClick = onCopy) { isFocused ->
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Share, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Kopyala", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                // Kes (Taşı)
                TvFocusableCard(modifier = actionBtnModifier, onClick = onCut) { isFocused ->
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ArrowForward, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Kes (Taşı)", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                // Yeniden Adlandır
                TvFocusableCard(modifier = actionBtnModifier, onClick = onRename) { isFocused ->
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Edit, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Yeniden Adlandır", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                // Çoklu Seçimi Başlat
                if (onStartMultiSelect != null) {
                    TvFocusableCard(modifier = actionBtnModifier, onClick = onStartMultiSelect) { isFocused ->
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Check, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Çoklu Seçimi Başlat", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Sil
                TvFocusableCard(modifier = actionBtnModifier, onClick = onDelete, isDanger = true) { isFocused ->
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Delete, null, tint = if (isFocused) NexoraColors.RedDanger else NexoraColors.TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Sil", color = if (isFocused) NexoraColors.RedDanger else NexoraColors.TextPrimary, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                // Kapat
                TvFocusableCard(modifier = actionBtnModifier, onClick = onDismiss) { isFocused ->
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Kapat", color = if (isFocused) NexoraColors.White else NexoraColors.TextMuted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/**
 * Yeniden Adlandırma (Rename) Dialog'u
 */
@Composable
fun TvRenameDialog(
    item: FileItem,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var textValue by remember { mutableStateOf(item.name) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { focusRequester.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = NexoraColors.SurfaceDark,
            border = BorderStroke(2.dp, NexoraColors.BorderSubtle),
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(0.94f)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Yeniden Adlandır",
                    color = NexoraColors.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NexoraColors.CardDefault,
                    border = BorderStroke(1.5.dp, NexoraColors.BorderFocused),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = textValue,
                            onValueChange = { textValue = it },
                            textStyle = TextStyle(color = NexoraColors.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(NexoraColors.White),
                            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                            singleLine = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TvFocusableCard(
                        modifier = Modifier.weight(1f).height(42.dp),
                        onClick = onDismiss
                    ) { isFocused ->
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("İptal", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 13.sp)
                        }
                    }

                    TvFocusableCard(
                        modifier = Modifier.weight(1f).height(42.dp),
                        onClick = { onConfirm(textValue) }
                    ) { isFocused ->
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Değiştir", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Klasör Rengi Seçici Dialog'u
 */
@Composable
fun TvFolderColorDialog(
    item: FileItem,
    onDismiss: () -> Unit,
    onColorSelected: (Long?) -> Unit
) {
    val initialFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { initialFocus.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = NexoraColors.SurfaceDark,
            border = BorderStroke(2.dp, NexoraColors.BorderSubtle),
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(0.94f)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Klasör Rengini Seçin",
                    color = NexoraColors.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.name,
                    color = NexoraColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(18.dp))

                // Renk Paleti Izgarası (3 x 3)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val chunks = FolderColorStore.COLOR_PALETTE.chunked(3)
                    chunks.forEachIndexed { rowIndex, rowOptions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowOptions.forEachIndexed { colIndex, opt ->
                                val cardFocus = if (rowIndex == 0 && colIndex == 0) initialFocus else null
                                TvFocusableCard(
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    onClick = { onColorSelected(opt.colorValue) },
                                    focusRequester = cardFocus
                                ) { isFocused ->
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(Color(opt.colorValue))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = opt.name,
                                            color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TvFocusableCard(
                        modifier = Modifier.weight(1f).height(40.dp),
                        onClick = { onColorSelected(null) } // Varsayılana sıfırla
                    ) { isFocused ->
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Rengi Sıfırla", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 12.sp)
                        }
                    }

                    TvFocusableCard(
                        modifier = Modifier.weight(1f).height(40.dp),
                        onClick = onDismiss
                    ) { isFocused ->
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Kapat", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * TV Görünüm ve Ölçek Ayarları Dialog'u
 */
@Composable
fun TvScaleSettingsDialog(
    currentUiScale: UiScaleLevel,
    currentGridSize: GridSizeLevel,
    onUiScaleChange: (UiScaleLevel) -> Unit,
    onGridSizeChange: (GridSizeLevel) -> Unit,
    onDismiss: () -> Unit
) {
    val initialFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { initialFocus.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = NexoraColors.SurfaceDark,
            border = BorderStroke(2.dp, NexoraColors.BorderSubtle),
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth(0.95f)
                .wrapContentHeight()
        ) {
            BoxWithConstraints {
                val isNarrow = maxWidth < 460.dp
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(if (isNarrow) 16.dp else 22.dp)
                ) {
                // Başlık
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NexoraColors.CardFocused,
                        border = BorderStroke(1.dp, NexoraColors.BorderFocused),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Settings, null, tint = NexoraColors.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Görünüm ve Ölçek Ayarları",
                            color = NexoraColors.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "TV ve oturma mesafenize uygun yazı ve klasör büyüklüğünü seçin.",
                            color = NexoraColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 1. BÖLÜM: ARAYÜZ VE YAZI ÖLÇEĞİ (UI SCALE)
                Text(
                    text = "ARAYÜZ VE YAZI BOYUTU (GENEL ÖLÇEK)",
                    color = NexoraColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                val uiChunks = if (isNarrow) UiScaleLevel.values().toList().chunked(3) else listOf(UiScaleLevel.values().toList())
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiChunks.forEachIndexed { rowIdx, rowLevels ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowLevels.forEachIndexed { index, level ->
                                val isSelected = level == currentUiScale
                                TvFocusableCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    onClick = { onUiScaleChange(level) },
                                    isSelected = isSelected,
                                    focusRequester = if (rowIdx == 0 && index == 0) initialFocus else null
                                ) { isFocused ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(vertical = 4.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = level.shortLabel,
                                            color = if (isSelected || isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium
                                        )
                                        Text(
                                            text = level.label.split(" ").getOrNull(1)?.removeSurrounding("(", ")") ?: "",
                                            color = if (isSelected || isFocused) NexoraColors.LightGray else NexoraColors.TextMuted,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (rowLevels.size < 3 && isNarrow) {
                                repeat(3 - rowLevels.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 2. BÖLÜM: KLASÖR VE DOSYA KART BOYUTU (GRID SIZE)
                Text(
                    text = "KLASÖR VE DOSYA GÖRÜNÜMÜ (IZGARA BOYUTU)",
                    color = NexoraColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                val gridChunks = if (isNarrow) GridSizeLevel.values().toList().chunked(2) else listOf(GridSizeLevel.values().toList())
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    gridChunks.forEach { rowLevels ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowLevels.forEach { level ->
                                val isSelected = level == currentGridSize
                                TvFocusableCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp),
                                    onClick = { onGridSizeChange(level) },
                                    isSelected = isSelected
                                ) { isFocused ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = level.label,
                                            color = if (isSelected || isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = level.description,
                                            color = if (isSelected || isFocused) NexoraColors.LightGray else NexoraColors.TextMuted,
                                            fontSize = 9.sp,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Alt Kapat Butonu
                TvFocusableCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    onClick = onDismiss
                ) { isFocused ->
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Ayarları Kaydet ve Kapat",
                            color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                }
            }
        }
    }
}
