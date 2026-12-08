package com.nexora.files.ui.viewers

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.KeyEvent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexora.files.model.FileItem
import com.nexora.files.ui.NexoraColors
import com.nexora.files.ui.TvFocusableCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PdfViewerDialog(
    item: FileItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var pageCount by remember { mutableIntStateOf(0) }
    var currentPageIndex by remember { mutableIntStateOf(0) }
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Multi-level zoom: 0.5x, 0.75x, 1.0x, 1.25x, 1.5x, 2.0x, 2.5x, 3.0x
    var zoomLevel by remember { mutableFloatStateOf(1.0f) }

    // Rotation: 0, 90, 180, 270 degrees
    var rotationDegrees by remember { mutableIntStateOf(0) }

    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val nextBtnFocus = remember { FocusRequester() }

    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var fileDescriptor by remember { mutableStateOf<ParcelFileDescriptor?>(null) }

    // Initialize PdfRenderer
    LaunchedEffect(item.file) {
        withContext(Dispatchers.IO) {
            try {
                val pfd = ParcelFileDescriptor.open(item.file, ParcelFileDescriptor.MODE_READ_ONLY)
                fileDescriptor = pfd
                val renderer = PdfRenderer(pfd)
                pdfRenderer = renderer
                pageCount = renderer.pageCount
            } catch (e: Exception) {
                errorMessage = "PDF dosyası açılamadı: ${e.message}"
                isLoading = false
            }
        }
    }

    // Render Page when page, zoom or rotation changes
    LaunchedEffect(pdfRenderer, currentPageIndex, zoomLevel, rotationDegrees) {
        val renderer = pdfRenderer ?: return@LaunchedEffect
        isLoading = true
        withContext(Dispatchers.IO) {
            try {
                val page = renderer.openPage(currentPageIndex)
                val displayMetrics = context.resources.displayMetrics
                val baseHeight = (displayMetrics.heightPixels * 0.82f).toInt()
                val scale = (baseHeight.toFloat() / page.height.toFloat()) * zoomLevel
                val w = (page.width * scale).toInt().coerceAtLeast(1)
                val h = (page.height * scale).toInt().coerceAtLeast(1)

                // Cap max dimensions to 4096 to prevent memory overflow
                val maxDim = 4096
                val finalW = if (w > maxDim || h > maxDim) {
                    val factor = maxDim.toFloat() / maxOf(w, h)
                    (w * factor).toInt()
                } else w
                val finalH = if (w > maxDim || h > maxDim) {
                    val factor = maxDim.toFloat() / maxOf(w, h)
                    (h * factor).toInt()
                } else h

                val rawBmp = Bitmap.createBitmap(finalW, finalH, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(rawBmp)
                canvas.drawColor(Color.WHITE)

                page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()

                // Apply rotation
                val finalBmp = if (rotationDegrees != 0) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                    Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, true)
                } else {
                    rawBmp
                }

                currentBitmap = finalBmp
                isLoading = false
            } catch (e: Exception) {
                errorMessage = "Sayfa yüklenirken hata: ${e.message}"
                isLoading = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                pdfRenderer?.close()
                fileDescriptor?.close()
            } catch (_: Exception) {}
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NexoraColors.Background)
                .padding(14.dp)
                .onKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            // Sol Tuş veya Page Up: Kesinlikle Önceki Sayfa!
                            KeyEvent.KEYCODE_DPAD_LEFT,
                            KeyEvent.KEYCODE_PAGE_UP,
                            KeyEvent.KEYCODE_CHANNEL_UP -> {
                                if (currentPageIndex > 0) {
                                    currentPageIndex--
                                    coroutineScope.launch {
                                        vScroll.scrollTo(0)
                                        hScroll.scrollTo(0)
                                    }
                                    true
                                } else false
                            }
                            // Sağ Tuş veya Page Down: Kesinlikle Sonraki Sayfa!
                            KeyEvent.KEYCODE_DPAD_RIGHT,
                            KeyEvent.KEYCODE_PAGE_DOWN,
                            KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                                if (currentPageIndex < pageCount - 1) {
                                    currentPageIndex++
                                    coroutineScope.launch {
                                        vScroll.scrollTo(0)
                                        hScroll.scrollTo(0)
                                    }
                                    true
                                } else false
                            }
                            // Yukarı ve Aşağı: Sayfayı dikey kaydırma
                            KeyEvent.KEYCODE_DPAD_UP -> {
                                if (vScroll.value > 0) {
                                    coroutineScope.launch {
                                        vScroll.animateScrollTo((vScroll.value - 300).coerceAtLeast(0))
                                    }
                                    true
                                } else false
                            }
                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                if (vScroll.maxValue > 0) {
                                    coroutineScope.launch {
                                        vScroll.animateScrollTo((vScroll.value + 300).coerceAtMost(vScroll.maxValue))
                                    }
                                    true
                                } else false
                            }
                            else -> false
                        }
                    } else false
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {

                // ÜST BİLGİ VE DURUM BARI
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(NexoraColors.SurfaceDark, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = NexoraColors.White, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.name,
                            color = NexoraColors.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        if (pageCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = NexoraColors.CardDefault,
                                border = BorderStroke(1.dp, NexoraColors.BorderSubtle)
                            ) {
                                Text(
                                    text = "Sayfa ${currentPageIndex + 1} / $pageCount",
                                    color = NexoraColors.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (zoomLevel != 1.0f) NexoraColors.White else NexoraColors.CardDefault,
                            border = BorderStroke(1.dp, NexoraColors.BorderSubtle)
                        ) {
                            Text(
                                text = "${(zoomLevel * 100).toInt()}%",
                                color = if (zoomLevel != 1.0f) NexoraColors.Background else NexoraColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (rotationDegrees != 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = NexoraColors.CardDefault,
                                border = BorderStroke(1.dp, NexoraColors.BorderSubtle)
                            ) {
                                Text(
                                    text = "${rotationDegrees}°",
                                    color = NexoraColors.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Kumanda Sol/Sağ İpucu ve Kapat Butonu
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Kumanda: [◄ Sol] Önceki • [Sağ ►] Sonraki",
                            color = NexoraColors.TextMuted,
                            fontSize = 11.sp
                        )

                        TvFocusableCard(
                            modifier = Modifier.height(34.dp),
                            onClick = onDismiss
                        ) { isFocused ->
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Close, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kapat", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // ALT KONTROL BARI: Sayfa Değiştirme, Yakınlaştır/Uzaklaştır, Çevir
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(NexoraColors.SurfaceDark, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // İlk Sayfa
                    TvFocusableCard(
                        modifier = Modifier.height(32.dp),
                        onClick = {
                            if (currentPageIndex > 0) {
                                currentPageIndex = 0
                                coroutineScope.launch { vScroll.scrollTo(0); hScroll.scrollTo(0) }
                            }
                        }
                    ) { isFocused ->
                        Text("|◄ İlk", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                    }

                    // Önceki Sayfa
                    TvFocusableCard(
                        modifier = Modifier.height(32.dp),
                        onClick = {
                            if (currentPageIndex > 0) {
                                currentPageIndex--
                                coroutineScope.launch { vScroll.scrollTo(0); hScroll.scrollTo(0) }
                            }
                        }
                    ) { isFocused ->
                        Text("◄ Önceki", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }

                    // Sonraki Sayfa
                    TvFocusableCard(
                        modifier = Modifier.height(32.dp),
                        onClick = {
                            if (currentPageIndex < pageCount - 1) {
                                currentPageIndex++
                                coroutineScope.launch { vScroll.scrollTo(0); hScroll.scrollTo(0) }
                            }
                        },
                        focusRequester = nextBtnFocus
                    ) { isFocused ->
                        Text("Sonraki ►", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }

                    // Son Sayfa
                    TvFocusableCard(
                        modifier = Modifier.height(32.dp),
                        onClick = {
                            if (currentPageIndex < pageCount - 1) {
                                currentPageIndex = pageCount - 1
                                coroutineScope.launch { vScroll.scrollTo(0); hScroll.scrollTo(0) }
                            }
                        }
                    ) { isFocused ->
                        Text("Son ►|", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Yakınlaştır (+)
                    TvFocusableCard(
                        modifier = Modifier.height(32.dp),
                        onClick = {
                            if (zoomLevel < 3.0f) {
                                zoomLevel = ((zoomLevel + 0.25f) * 100).toInt() / 100f
                            }
                        }
                    ) { isFocused ->
                        Text("🔍+ Yakınlaştır", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                    }

                    // Uzaklaştır (-)
                    TvFocusableCard(
                        modifier = Modifier.height(32.dp),
                        onClick = {
                            if (zoomLevel > 0.5f) {
                                zoomLevel = ((zoomLevel - 0.25f) * 100).toInt() / 100f
                            }
                        }
                    ) { isFocused ->
                        Text("🔍- Uzaklaştır", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                    }

                    // Çevir (90°)
                    TvFocusableCard(
                        modifier = Modifier.height(32.dp),
                        onClick = {
                            rotationDegrees = (rotationDegrees + 90) % 360
                        }
                    ) { isFocused ->
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Refresh, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Çevir (90°)", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Sıfırla
                    if (zoomLevel != 1.0f || rotationDegrees != 0) {
                        TvFocusableCard(
                            modifier = Modifier.height(32.dp),
                            onClick = {
                                zoomLevel = 1.0f
                                rotationDegrees = 0
                                coroutineScope.launch { vScroll.scrollTo(0); hScroll.scrollTo(0) }
                            }
                        ) { isFocused ->
                            Text("Sıfırla", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                        }
                    }

                    // Yatay kaydırma butonları (Sadece yakınlaştırma varken)
                    if (zoomLevel > 1.0f) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Yatay:", color = NexoraColors.TextMuted, fontSize = 10.sp)

                        TvFocusableCard(
                            modifier = Modifier.height(32.dp),
                            onClick = {
                                coroutineScope.launch {
                                    hScroll.animateScrollTo((hScroll.value - 300).coerceAtLeast(0))
                                }
                            }
                        ) { isFocused ->
                            Text("◄ Sol Kaydır", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp))
                        }

                        TvFocusableCard(
                            modifier = Modifier.height(32.dp),
                            onClick = {
                                coroutineScope.launch {
                                    hScroll.animateScrollTo((hScroll.value + 300).coerceAtMost(hScroll.maxValue))
                                }
                            }
                        ) { isFocused ->
                            Text("Sağ Kaydır ►", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // SAYFA GÖRÜNTÜ ALANI: Hem dikey hem yatay kaydırılabilir
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NexoraColors.CardDefault, RoundedCornerShape(10.dp))
                        .verticalScroll(vScroll)
                        .horizontalScroll(hScroll)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        errorMessage != null -> {
                            Text(
                                text = errorMessage ?: "",
                                color = NexoraColors.RedDanger,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        isLoading && currentBitmap == null -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = NexoraColors.White, modifier = Modifier.size(38.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("PDF Yükleniyor...", color = NexoraColors.TextSecondary, fontSize = 13.sp)
                            }
                        }
                        currentBitmap != null -> {
                            Image(
                                bitmap = currentBitmap!!.asImageBitmap(),
                                contentDescription = "PDF Sayfa ${currentPageIndex + 1}",
                                modifier = Modifier.wrapContentSize()
                            )
                        }
                    }
                }
            }
        }
    }
}
