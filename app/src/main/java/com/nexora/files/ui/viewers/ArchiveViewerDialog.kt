package com.nexora.files.ui.viewers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexora.files.model.FileItem
import com.nexora.files.ui.NexoraColors
import com.nexora.files.ui.TvFocusableCard
import com.nexora.files.util.ArchiveEntryItem
import com.nexora.files.util.ArchiveParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ArchiveViewerDialog(
    item: FileItem,
    onDismiss: () -> Unit,
    onExtractCompleted: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<ArchiveEntryItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isExtracting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val extractBtnFocus = remember { FocusRequester() }

    LaunchedEffect(item.file) {
        isLoading = true
        withContext(Dispatchers.IO) {
            entries = ArchiveParser.listEntries(item.file)
        }
        isLoading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NexoraColors.Background)
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {

                // Header Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(NexoraColors.SurfaceDark, RoundedCornerShape(10.dp))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, null, tint = NexoraColors.White, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = item.name,
                            color = NexoraColors.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = NexoraColors.CardDefault,
                            border = BorderStroke(1.dp, NexoraColors.BorderSubtle)
                        ) {
                            Text(
                                text = "${entries.size} Öğe (${item.sizeFormatted})",
                                color = NexoraColors.TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Extract & Close Buttons
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (item.file.extension.lowercase() in listOf("zip", "apk", "jar", "cbz")) {
                            TvFocusableCard(
                                modifier = Modifier.height(38.dp),
                                onClick = {
                                    if (isExtracting) return@TvFocusableCard
                                    coroutineScope.launch {
                                        isExtracting = true
                                        val targetDir = File(item.file.parentFile, item.file.nameWithoutExtension + "_cikartilan")
                                        val success = withContext(Dispatchers.IO) {
                                            ArchiveParser.extractZip(item.file, targetDir)
                                        }
                                        isExtracting = false
                                        if (success) {
                                            statusMessage = "Tüm dosyalar çıkartıldı: ${targetDir.name}"
                                            onExtractCompleted()
                                        } else {
                                            statusMessage = "Çıkartma başarısız oldu!"
                                        }
                                    }
                                },
                                focusRequester = extractBtnFocus
                            ) { isFocused ->
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Done, null, tint = if (isFocused) NexoraColors.White else NexoraColors.LightGray, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isExtracting) "Çıkartılıyor..." else "Tümünü Klasöre Çıkart",
                                        color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        TvFocusableCard(
                            modifier = Modifier.height(38.dp),
                            onClick = onDismiss
                        ) { isFocused ->
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Close, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kapat", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (statusMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NexoraColors.SurfaceDark,
                        border = BorderStroke(1.dp, NexoraColors.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage ?: "",
                            color = NexoraColors.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Archive Content List
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(10.dp),
                    color = NexoraColors.SurfaceDark,
                    border = BorderStroke(1.dp, NexoraColors.BorderSubtle)
                ) {
                    when {
                        isLoading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = NexoraColors.White, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Arşiv Taranıyor...", color = NexoraColors.TextSecondary, fontSize = 14.sp)
                            }
                        }
                        entries.isEmpty() -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.Info, null, tint = NexoraColors.TextMuted, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Arşiv boş veya içerik okunamadı", color = NexoraColors.TextSecondary, fontSize = 15.sp)
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(entries, key = { it.path }) { entry ->
                                    ArchiveEntryCard(
                                        entry = entry,
                                        onExtractSingle = {
                                            if (item.file.extension.lowercase() in listOf("zip", "apk", "jar", "cbz")) {
                                                coroutineScope.launch {
                                                    val targetDir = File(item.file.parentFile, item.file.nameWithoutExtension + "_cikartilan")
                                                    val ok = withContext(Dispatchers.IO) {
                                                        ArchiveParser.extractZipSingle(item.file, entry.path, targetDir)
                                                    }
                                                    if (ok) {
                                                        statusMessage = "Çıkartıldı: ${entry.name}"
                                                        onExtractCompleted()
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArchiveEntryCard(
    entry: ArchiveEntryItem,
    onExtractSingle: () -> Unit
) {
    TvFocusableCard(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        onClick = onExtractSingle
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
                Icon(
                    imageVector = if (entry.isDirectory) Icons.Default.Home else Icons.Default.Info,
                    contentDescription = null,
                    tint = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = entry.name,
                        color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.path != entry.name) {
                        Text(
                            text = entry.path,
                            color = NexoraColors.TextMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Text(
                text = entry.formattedSize,
                color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}
