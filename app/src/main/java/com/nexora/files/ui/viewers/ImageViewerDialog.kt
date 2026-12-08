package com.nexora.files.ui.viewers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun ImageViewerDialog(
    initialItem: FileItem,
    allFolderImages: List<FileItem>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val imageList = remember(allFolderImages) {
        if (allFolderImages.isNotEmpty()) allFolderImages else listOf(initialItem)
    }

    var currentIndex by remember {
        val idx = imageList.indexOfFirst { it.file.absolutePath == initialItem.file.absolutePath }
        mutableIntStateOf(if (idx >= 0) idx else 0)
    }

    val currentItem = imageList.getOrNull(currentIndex) ?: initialItem
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rotationDegrees by remember { mutableFloatStateOf(0f) }
    var isLoading by remember { mutableStateOf(true) }
    var imageDimensions by remember { mutableStateOf("") }

    val nextBtnFocus = remember { FocusRequester() }

    // Load Image Bitmap with safe inSampleSize
    LaunchedEffect(currentItem.file, rotationDegrees) {
        isLoading = true
        withContext(Dispatchers.IO) {
            try {
                val file = currentItem.file
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
                val origW = boundsOpts.outWidth
                val origH = boundsOpts.outHeight
                imageDimensions = "$origW × $origH"

                // Target TV screen resolution 1920x1080
                val displayMetrics = context.resources.displayMetrics
                val reqW = displayMetrics.widthPixels.coerceAtLeast(1920)
                val reqH = displayMetrics.heightPixels.coerceAtLeast(1080)

                var sampleSize = 1
                while (origW / (sampleSize * 2) >= reqW || origH / (sampleSize * 2) >= reqH) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val rawBmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)

                if (rawBmp != null) {
                    val finalBmp = if (rotationDegrees != 0f) {
                        val matrix = Matrix().apply { postRotate(rotationDegrees) }
                        Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, true)
                    } else {
                        rawBmp
                    }
                    currentBitmap = finalBmp
                }
            } catch (e: Exception) {
                currentBitmap = null
            }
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
                .background(Color.Black)
                .padding(16.dp)
                .onKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                if (currentIndex > 0) {
                                    currentIndex--
                                    rotationDegrees = 0f
                                    true
                                } else false
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (currentIndex < imageList.size - 1) {
                                    currentIndex++
                                    rotationDegrees = 0f
                                    true
                                } else false
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                rotationDegrees = (rotationDegrees + 90f) % 360f
                                true
                            }
                            else -> false
                        }
                    } else false
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {

                // Top Information Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(NexoraColors.SurfaceDark.copy(alpha = 0.9f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, null, tint = NexoraColors.White, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = currentItem.name,
                            color = NexoraColors.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = NexoraColors.CardDefault,
                            border = BorderStroke(1.dp, NexoraColors.BorderSubtle)
                        ) {
                            Text(
                                text = "${currentIndex + 1} / ${imageList.size}  •  $imageDimensions  •  ${currentItem.sizeFormatted}",
                                color = NexoraColors.TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Navigation & Actions
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Previous Photo
                        TvFocusableCard(
                            modifier = Modifier.height(36.dp),
                            onClick = {
                                if (currentIndex > 0) {
                                    currentIndex--
                                    rotationDegrees = 0f
                                }
                            }
                        ) { isFocused ->
                            Text(
                                text = "◄ Önceki",
                                color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }

                        // Next Photo
                        TvFocusableCard(
                            modifier = Modifier.height(36.dp),
                            onClick = {
                                if (currentIndex < imageList.size - 1) {
                                    currentIndex++
                                    rotationDegrees = 0f
                                }
                            },
                            focusRequester = nextBtnFocus
                        ) { isFocused ->
                            Text(
                                text = "Sonraki ►",
                                color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }

                        // Rotate 90 degrees
                        TvFocusableCard(
                            modifier = Modifier.height(36.dp),
                            onClick = { rotationDegrees = (rotationDegrees + 90f) % 360f }
                        ) { isFocused ->
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Refresh, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Döndür", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 12.sp)
                            }
                        }

                        // Close
                        TvFocusableCard(
                            modifier = Modifier.height(36.dp),
                            onClick = onDismiss
                        ) { isFocused ->
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Close, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kapat", color = if (isFocused) NexoraColors.White else NexoraColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Image display container
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading -> {
                            CircularProgressIndicator(color = NexoraColors.White, modifier = Modifier.size(42.dp))
                        }
                        currentBitmap != null -> {
                            Image(
                                bitmap = currentBitmap!!.asImageBitmap(),
                                contentDescription = currentItem.name,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Text("Resim yüklenemedi", color = NexoraColors.RedDanger, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}
