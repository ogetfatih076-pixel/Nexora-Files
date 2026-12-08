package com.nexora.files.ui.viewers

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.KeyEvent
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexora.files.model.FileItem
import com.nexora.files.model.FileType
import com.nexora.files.ui.NexoraColors
import com.nexora.files.ui.TvFocusableCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TextViewerDialog(
    item: FileItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val clipboard = remember { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val imm = remember { context.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager }

    var textFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var lastSelectionRange by remember { mutableStateOf<TextRange?>(null) }
    var isLoaded by remember { mutableStateOf(false) }
    var isModified by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var fontSizeSp by remember { mutableFloatStateOf(14f) }
    var isHtmlWebView by remember { mutableStateOf(item.type == FileType.HTML) }

    // Sağ tık / metin seçim menüsü kontrolü
    var showContextMenu by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val hScrollState = rememberScrollState()

    val copyBtnFocus = remember { FocusRequester() }
    val saveBtnFocus = remember { FocusRequester() }
    val editorFocus = remember { FocusRequester() }

    val hideKeyboard = {
        keyboardController?.hide()
        focusManager.clearFocus()
        val view = (context as? android.app.Activity)?.currentFocus
        if (view != null && imm != null) {
            imm.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }

    val showKeyboard = {
        runCatching { editorFocus.requestFocus() }
        keyboardController?.show()
        val view = (context as? android.app.Activity)?.currentFocus
        if (view != null && imm != null) {
            imm.showSoftInput(view, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }
    }

    // Menü açıldığında kumanda/klavye odağını ilk butona ver
    LaunchedEffect(showContextMenu) {
        if (showContextMenu) {
            kotlinx.coroutines.delay(100)
            runCatching { copyBtnFocus.requestFocus() }
        }
    }

    // Fareyle veya kumandayla metin seçildiği an:
    // 1) Sanal klavye ekrandan kapansın (ekranı kapatmasın)
    // 2) Sağ tık / eylem menüsü açılsın
    LaunchedEffect(textFieldValue.selection) {
        val hasSelection = textFieldValue.selection.min != textFieldValue.selection.max
        if (hasSelection) {
            lastSelectionRange = textFieldValue.selection
            hideKeyboard()
            showContextMenu = true
        }
    }

    // Seçim yardımcısı
    val getEffectiveSelection = {
        if (textFieldValue.selection.min != textFieldValue.selection.max) {
            textFieldValue.selection
        } else {
            lastSelectionRange ?: TextRange.Zero
        }
    }

    val doCopy = {
        val sel = getEffectiveSelection()
        val textToCopy = if (sel.min != sel.max) {
            textFieldValue.text.substring(sel.min, sel.max)
        } else {
            textFieldValue.text
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("text", textToCopy))
        statusMessage = "Kopyalandı (${textToCopy.length} karakter)"
        showContextMenu = false
    }

    val doCut = {
        val sel = getEffectiveSelection()
        if (sel.min != sel.max) {
            val cutText = textFieldValue.text.substring(sel.min, sel.max)
            clipboard.setPrimaryClip(ClipData.newPlainText("text", cutText))
            val newText = textFieldValue.text.removeRange(sel.min, sel.max)
            textFieldValue = textFieldValue.copy(
                text = newText,
                selection = TextRange(sel.min)
            )
            lastSelectionRange = null
            isModified = true
            statusMessage = "Kesildi"
        } else {
            statusMessage = "Önce metin seçin"
        }
        showContextMenu = false
    }

    val doPaste = {
        val pasteText = clipboard.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
        if (pasteText.isNotEmpty()) {
            val sel = getEffectiveSelection()
            val start = sel.min
            val end = sel.max
            val newText = textFieldValue.text.replaceRange(start, end, pasteText)
            textFieldValue = textFieldValue.copy(
                text = newText,
                selection = TextRange(start + pasteText.length)
            )
            lastSelectionRange = null
            isModified = true
            statusMessage = "Yapıştırıldı"
        } else {
            statusMessage = "Pano boş"
        }
        showContextMenu = false
    }

    val doSelectAll = {
        val fullRange = TextRange(0, textFieldValue.text.length)
        textFieldValue = textFieldValue.copy(selection = fullRange)
        lastSelectionRange = fullRange
        hideKeyboard()
        showContextMenu = true
        statusMessage = "Tüm metin seçildi (${textFieldValue.text.length} krk)"
    }

    val doClearSelection = {
        val sel = getEffectiveSelection()
        if (sel.min != sel.max) {
            val newText = textFieldValue.text.removeRange(sel.min, sel.max)
            textFieldValue = textFieldValue.copy(
                text = newText,
                selection = TextRange(sel.min)
            )
            lastSelectionRange = null
            isModified = true
            statusMessage = "Seçilen metin temizlendi"
        } else {
            statusMessage = "Temizlenecek seçim yok"
        }
        showContextMenu = false
    }

    val doBold = {
        val sel = getEffectiveSelection()
        if (sel.min != sel.max) {
            val selected = textFieldValue.text.substring(sel.min, sel.max)
            val formatted = "**$selected**"
            val newText = textFieldValue.text.replaceRange(sel.min, sel.max, formatted)
            val newRange = TextRange(sel.min, sel.min + formatted.length)
            textFieldValue = textFieldValue.copy(text = newText, selection = newRange)
            lastSelectionRange = newRange
        } else {
            val start = textFieldValue.selection.min
            val newText = textFieldValue.text.substring(0, start) + "****" + textFieldValue.text.substring(start)
            val newRange = TextRange(start + 2)
            textFieldValue = textFieldValue.copy(text = newText, selection = newRange)
            lastSelectionRange = null
        }
        isModified = true
        statusMessage = "Kalın (Bold) format eklendi"
        showContextMenu = false
    }

    val doItalic = {
        val sel = getEffectiveSelection()
        if (sel.min != sel.max) {
            val selected = textFieldValue.text.substring(sel.min, sel.max)
            val formatted = "*$selected*"
            val newText = textFieldValue.text.replaceRange(sel.min, sel.max, formatted)
            val newRange = TextRange(sel.min, sel.min + formatted.length)
            textFieldValue = textFieldValue.copy(text = newText, selection = newRange)
            lastSelectionRange = newRange
        } else {
            val start = textFieldValue.selection.min
            val newText = textFieldValue.text.substring(0, start) + "**" + textFieldValue.text.substring(start)
            val newRange = TextRange(start + 1)
            textFieldValue = textFieldValue.copy(text = newText, selection = newRange)
            lastSelectionRange = null
        }
        isModified = true
        statusMessage = "İtalik format eklendi"
        showContextMenu = false
    }

    // Dosyayı oku
    LaunchedEffect(item.file) {
        withContext(Dispatchers.IO) {
            try {
                val maxBytes = 512 * 1024
                val file = item.file
                val bytesToRead = file.length().coerceAtMost(maxBytes.toLong()).toInt()
                val buffer = ByteArray(bytesToRead)
                file.inputStream().use { it.read(buffer) }

                val text = try {
                    String(buffer, Charsets.UTF_8)
                } catch (_: Exception) {
                    String(buffer, Charsets.ISO_8859_1)
                }

                val truncatedNotice = if (file.length() > maxBytes) "\n\n--- [İçerik çok büyük, ilk 512 KB gösteriliyor] ---" else ""
                val fullText = text + truncatedNotice

                withContext(Dispatchers.Main) {
                    textFieldValue = TextFieldValue(fullText)
                    isLoaded = true
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    textFieldValue = TextFieldValue("Dosya okunamadı: ${e.message}")
                    isLoaded = true
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (isModified) {
                try {
                    item.file.writeText(textFieldValue.text, Charsets.UTF_8)
                } catch (_: Exception) {}
            }
            onDismiss()
        },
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
                            KeyEvent.KEYCODE_PROG_YELLOW -> {
                                doCopy()
                                true
                            }
                            KeyEvent.KEYCODE_PROG_RED -> {
                                doCut()
                                true
                            }
                            KeyEvent.KEYCODE_PROG_GREEN -> {
                                doPaste()
                                true
                            }
                            KeyEvent.KEYCODE_PROG_BLUE -> {
                                doSelectAll()
                                true
                            }
                            KeyEvent.KEYCODE_MENU -> {
                                hideKeyboard()
                                showContextMenu = !showContextMenu
                                true
                            }
                            else -> false
                        }
                    } else false
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {

                // ÜST BAŞLIK BARI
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
                        Icon(
                            imageVector = if (item.type == FileType.HTML) Icons.Default.Share else Icons.Default.Edit,
                            contentDescription = null,
                            tint = NexoraColors.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.name,
                            color = NexoraColors.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (isModified) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(shape = RoundedCornerShape(4.dp), color = NexoraColors.RedDanger) {
                                Text(
                                    text = "Değiştirildi",
                                    color = NexoraColors.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${textFieldValue.text.lines().size} satır • ${textFieldValue.text.length} krk",
                            color = NexoraColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }

                    // Kaydet, Yazı Boyutu ve Kapat
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (item.type == FileType.HTML) {
                            TvFocusableCard(
                                modifier = Modifier.height(34.dp),
                                onClick = { isHtmlWebView = !isHtmlWebView }
                            ) { isFocused ->
                                Text(
                                    text = if (isHtmlWebView) "Editör Modu" else "Web Görünümü",
                                    color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Menü Butonu (Manuel Sağ Tık Menüsü Çağırıcı)
                        TvFocusableCard(
                            modifier = Modifier.height(34.dp),
                            onClick = {
                                keyboardController?.hide()
                                showContextMenu = !showContextMenu
                            }
                        ) { isFocused ->
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Menu, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("İşlem Menüsü", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // A- / A+
                        TvFocusableCard(
                            modifier = Modifier.height(34.dp),
                            onClick = { if (fontSizeSp > 10f) fontSizeSp -= 2f }
                        ) { isFocused ->
                            Text("A-", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                        }

                        TvFocusableCard(
                            modifier = Modifier.height(34.dp),
                            onClick = { if (fontSizeSp < 26f) fontSizeSp += 2f }
                        ) { isFocused ->
                            Text("A+", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                        }

                        // KAYDET
                        TvFocusableCard(
                            modifier = Modifier.height(34.dp),
                            onClick = {
                                coroutineScope.launch(Dispatchers.IO) {
                                    try {
                                        item.file.writeText(textFieldValue.text, Charsets.UTF_8)
                                        withContext(Dispatchers.Main) {
                                            isModified = false
                                            statusMessage = "Kaydedildi: ${item.name}"
                                        }
                                    } catch (e: Exception) {
                                        withContext(Dispatchers.Main) {
                                            statusMessage = "Kaydedilemedi: ${e.message}"
                                        }
                                    }
                                }
                            },
                            focusRequester = saveBtnFocus
                        ) { isFocused ->
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Check, null, tint = if (isFocused || isModified) NexoraColors.White else NexoraColors.TextSecondary, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kaydet", color = if (isFocused || isModified) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // KAPAT
                        TvFocusableCard(
                            modifier = Modifier.height(34.dp),
                            onClick = {
                                if (isModified) {
                                    try {
                                        item.file.writeText(textFieldValue.text, Charsets.UTF_8)
                                    } catch (_: Exception) {}
                                }
                                onDismiss()
                            }
                        ) { isFocused ->
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Close, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kapat", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // ORTA METİN DÜZENLEME ALANI
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = {
                                    keyboardController?.hide()
                                    showContextMenu = true
                                },
                                onTap = {
                                    if (showContextMenu) {
                                        showContextMenu = false
                                    }
                                    // Boş alana veya metne tıklandığında klavye açılsın
                                    keyboardController?.show()
                                }
                            )
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = NexoraColors.SurfaceDark,
                    border = BorderStroke(1.dp, NexoraColors.BorderSubtle)
                ) {
                    when {
                        !isLoaded -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = NexoraColors.White, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Belge Yükleniyor...", color = NexoraColors.TextSecondary, fontSize = 13.sp)
                            }
                        }
                        isHtmlWebView -> {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        webViewClient = WebViewClient()
                                        settings.javaScriptEnabled = true
                                        settings.builtInZoomControls = true
                                        settings.displayZoomControls = false
                                        loadUrl("file://" + item.file.absolutePath)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scrollState)
                                    .horizontalScroll(hScrollState)
                                    .padding(14.dp)
                            ) {
                                BasicTextField(
                                    value = textFieldValue,
                                    onValueChange = {
                                        textFieldValue = it
                                        isModified = true
                                    },
                                    textStyle = TextStyle(
                                        color = NexoraColors.White,
                                        fontSize = fontSizeSp.sp,
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = (fontSizeSp * 1.5f).sp
                                    ),
                                    cursorBrush = SolidColor(NexoraColors.White),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(editorFocus)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // ALT BİLGİ VE KONTROL BARI
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(NexoraColors.SurfaceDark, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = statusMessage ?: "İpucu: Fareyle metin seçtiğinizde veya boş alana tıkladığınızda klavye otomatik yönetilir.",
                        color = if (statusMessage != null) NexoraColors.White else NexoraColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = if (statusMessage != null) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Boş Alana Tıkla: [Klavye Aç]",
                            color = NexoraColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // ==============================================================
            // SAĞ TIK / METİN SEÇİM EKRANI (Aynen bilgisayar sağ tık menüsü gibi)
            // ==============================================================
            if (showContextMenu) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable {
                            showContextMenu = false
                            // Boş alana tıklandığı için klavye tekrar açılsın
                            keyboardController?.show()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NexoraColors.SurfaceDark,
                        border = BorderStroke(2.dp, NexoraColors.White),
                        modifier = Modifier
                            .widthIn(max = 380.dp)
                            .fillMaxWidth(0.92f)
                            .clickable(enabled = false) {} // Tıklamanın arkaya geçmesini engelle
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val effSel = getEffectiveSelection()
                            val selCount = effSel.max - effSel.min
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selCount > 0) "Metin Seçildi ($selCount krk)" else "Metin Seçenekleri",
                                    color = NexoraColors.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                TvFocusableCard(
                                    modifier = Modifier.height(28.dp),
                                    onClick = {
                                        showContextMenu = false
                                        keyboardController?.show()
                                    }
                                ) { isFocused ->
                                    Icon(Icons.Default.Close, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Satır 1: Kopyala, Kes, Yapıştır
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TvFocusableCard(
                                    modifier = Modifier.weight(1f).height(42.dp),
                                    onClick = doCopy,
                                    focusRequester = copyBtnFocus
                                ) { isFocused ->
                                    Row(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Icon(Icons.Default.Share, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Kopyala", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                TvFocusableCard(
                                    modifier = Modifier.weight(1f).height(42.dp),
                                    onClick = doCut
                                ) { isFocused ->
                                    Row(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Icon(Icons.Default.Delete, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Kes", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                TvFocusableCard(
                                    modifier = Modifier.weight(1f).height(42.dp),
                                    onClick = doPaste
                                ) { isFocused ->
                                    Row(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Icon(Icons.Default.Add, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Yapıştır", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Satır 2: Tümünü Seç, Temizle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TvFocusableCard(
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    onClick = doSelectAll
                                ) { isFocused ->
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("🔲 Tümünü Seç", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                TvFocusableCard(
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    onClick = doClearSelection,
                                    isDanger = true
                                ) { isFocused ->
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("🗑️ Temizle", color = if (isFocused) NexoraColors.RedDanger else NexoraColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Satır 3: Kalın, İtalik, Düzenlemeye Dön
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TvFocusableCard(
                                    modifier = Modifier.weight(1f).height(38.dp),
                                    onClick = doBold
                                ) { isFocused ->
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("𝗕 Kalın", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }

                                TvFocusableCard(
                                    modifier = Modifier.weight(1f).height(38.dp),
                                    onClick = doItalic
                                ) { isFocused ->
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("𝘐 İtalik", color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                TvFocusableCard(
                                    modifier = Modifier.weight(1f).height(38.dp),
                                    onClick = {
                                        showContextMenu = false
                                        keyboardController?.show()
                                    }
                                ) { isFocused ->
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("Yazmaya Dön", color = if (isFocused) NexoraColors.White else NexoraColors.TextMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
