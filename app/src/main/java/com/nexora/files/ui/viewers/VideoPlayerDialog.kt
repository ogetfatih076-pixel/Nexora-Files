package com.nexora.files.ui.viewers

import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexora.files.model.FileItem
import com.nexora.files.ui.NexoraColors
import com.nexora.files.ui.TvFocusableCard
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun VideoPlayerDialog(
    item: FileItem,
    onDismiss: () -> Unit
) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(0) }
    var showOsd by remember { mutableStateOf(true) }

    val playBtnFocus = remember { FocusRequester() }

    // Progress update timer
    LaunchedEffect(videoViewRef, isPlaying) {
        while (true) {
            val vv = videoViewRef
            if (vv != null) {
                currentPositionMs = vv.currentPosition
                durationMs = vv.duration.coerceAtLeast(0)
                isPlaying = vv.isPlaying
            }
            delay(500)
        }
    }

    // Auto-hide OSD after 4 seconds
    LaunchedEffect(showOsd) {
        if (showOsd) {
            delay(4000)
            showOsd = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        showOsd = true
                        val vv = videoViewRef ?: return@onKeyEvent false
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                val target = (vv.currentPosition - 10000).coerceAtLeast(0)
                                vv.seekTo(target)
                                currentPositionMs = target
                                true
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                val target = (vv.currentPosition + 10000).coerceAtMost(vv.duration)
                                vv.seekTo(target)
                                currentPositionMs = target
                                true
                            }
                            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                            android.view.KeyEvent.KEYCODE_DPAD_CENTER -> {
                                if (vv.isPlaying) {
                                    vv.pause()
                                    isPlaying = false
                                } else {
                                    vv.start()
                                    isPlaying = true
                                }
                                true
                            }
                            else -> false
                        }
                    } else false
                }
        ) {
            // Android VideoView
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.fromFile(item.file))
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            start()
                            this@apply.start()
                            isPlaying = true
                            durationMs = duration
                        }
                        setOnErrorListener { _, _, _ ->
                            true
                        }
                        videoViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // On-Screen Display (OSD) Overlay
            AnimatedVisibility(
                visible = showOsd,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(24.dp)
                ) {
                    // Top Info Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(NexoraColors.SurfaceDark.copy(alpha = 0.9f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PlayArrow, null, tint = NexoraColors.White, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = item.name,
                                color = NexoraColors.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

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

                    // Bottom Player Controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(NexoraColors.SurfaceDark.copy(alpha = 0.92f), RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Progress bar
                        val progress = if (durationMs > 0) currentPositionMs.toFloat() / durationMs.toFloat() else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = NexoraColors.White,
                            trackColor = NexoraColors.CardDefault
                        )

                        // Time labels & Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${formatDuration(currentPositionMs.toLong())} / ${formatDuration(durationMs.toLong())}",
                                color = NexoraColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // -10s
                                TvFocusableCard(
                                    modifier = Modifier.height(38.dp),
                                    onClick = {
                                        val vv = videoViewRef ?: return@TvFocusableCard
                                        val target = (vv.currentPosition - 10000).coerceAtLeast(0)
                                        vv.seekTo(target)
                                        currentPositionMs = target
                                    }
                                ) { isFocused ->
                                    Text(
                                        text = "⏮ -10s",
                                        color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }

                                // Play / Pause
                                TvFocusableCard(
                                    modifier = Modifier.height(38.dp),
                                    onClick = {
                                        val vv = videoViewRef ?: return@TvFocusableCard
                                        if (vv.isPlaying) {
                                            vv.pause()
                                            isPlaying = false
                                        } else {
                                            vv.start()
                                            isPlaying = true
                                        }
                                    },
                                    focusRequester = playBtnFocus
                                ) { isFocused ->
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, tint = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isPlaying) "Duraklat" else "Oynat",
                                            color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // +10s
                                TvFocusableCard(
                                    modifier = Modifier.height(38.dp),
                                    onClick = {
                                        val vv = videoViewRef ?: return@TvFocusableCard
                                        val target = (vv.currentPosition + 10000).coerceAtMost(vv.duration)
                                        vv.seekTo(target)
                                        currentPositionMs = target
                                    }
                                ) { isFocused ->
                                    Text(
                                        text = "+10s ⏭",
                                        color = if (isFocused) NexoraColors.White else NexoraColors.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Kumanda: [◄/►] 10s Atla • [OK] Oynat/Duraklat",
                                color = NexoraColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}
