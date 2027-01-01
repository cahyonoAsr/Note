package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.example.media.ImageAssetHelper
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private const val MIN_ZOOM_SCALE = 1f
private const val MAX_ZOOM_SCALE = 5f
private const val DOUBLE_TAP_ZOOM_SCALE = 2.6f

/**
 * Fullscreen edge-to-edge image lightbox supporting pinch-to-zoom, pan, double-tap zoom,
 * single-tap HUD toggle, and accessible +/-/reset zoom controls.
 */
@Composable
fun FullscreenImagePreviewDialog(
    title: String,
    localPath: String,
    thumbBase64: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var showHud by remember { mutableStateOf(true) }

    val scaleAnim = remember { Animatable(MIN_ZOOM_SCALE) }
    val offsetXAnim = remember { Animatable(0f) }
    val offsetYAnim = remember { Animatable(0f) }

    fun clampOffset(x: Float, y: Float, targetScale: Float): Offset {
        if (targetScale <= MIN_ZOOM_SCALE + 0.01f) return Offset.Zero
        val maxX = ((containerSize.width * (targetScale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((containerSize.height * (targetScale - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = x.coerceIn(-maxX, maxX),
            y = y.coerceIn(-maxY, maxY)
        )
    }

    fun animateZoomTo(targetScale: Float, targetOffset: Offset = Offset.Zero) {
        val clampedScale = targetScale.coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
        val clamped = clampOffset(targetOffset.x, targetOffset.y, clampedScale)
        val animSpec = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
        scope.launch { scaleAnim.animateTo(clampedScale, animSpec) }
        scope.launch { offsetXAnim.animateTo(clamped.x, animSpec) }
        scope.launch { offsetYAnim.animateTo(clamped.y, animSpec) }
    }

    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scaleAnim.value * zoomChange).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
        val nextOffset = if (nextScale <= MIN_ZOOM_SCALE + 0.01f) {
            Offset.Zero
        } else {
            clampOffset(
                x = offsetXAnim.value + panChange.x,
                y = offsetYAnim.value + panChange.y,
                targetScale = nextScale
            )
        }
        scope.launch {
            scaleAnim.snapTo(nextScale)
            offsetXAnim.snapTo(nextOffset.x)
            offsetYAnim.snapTo(nextOffset.y)
        }
    }

    val hasLocalFile = remember(localPath) {
        localPath.isNotBlank() && File(localPath).exists()
    }
    val highResRequest = remember(localPath, hasLocalFile) {
        if (hasLocalFile) {
            ImageRequest.Builder(context)
                .data(File(localPath))
                .size(Size.ORIGINAL)
                .crossfade(true)
                .build()
        } else null
    }
    val fallbackBitmap = remember(thumbBase64, hasLocalFile) {
        if (!hasLocalFile && thumbBase64.isNotBlank()) {
            ImageAssetHelper.decodeThumbnailBase64(thumbBase64)
        } else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .clipToBounds()
                .onSizeChanged { containerSize = it }
                .testTag("fullscreen_image_preview")
        ) {
            // Interactive Zoomable Image Canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { showHud = !showHud },
                            onDoubleTap = { tapOffset ->
                                if (scaleAnim.value > MIN_ZOOM_SCALE + 0.1f) {
                                    animateZoomTo(MIN_ZOOM_SCALE, Offset.Zero)
                                } else {
                                    val centerX = containerSize.width / 2f
                                    val centerY = containerSize.height / 2f
                                    val targetOffset = Offset(
                                        x = (centerX - tapOffset.x) * (DOUBLE_TAP_ZOOM_SCALE - 1f),
                                        y = (centerY - tapOffset.y) * (DOUBLE_TAP_ZOOM_SCALE - 1f)
                                    )
                                    animateZoomTo(DOUBLE_TAP_ZOOM_SCALE, targetOffset)
                                }
                            }
                        )
                    }
                    .transformable(state = transformableState),
                contentAlignment = Alignment.Center
            ) {
                val zoomModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scaleAnim.value
                        scaleY = scaleAnim.value
                        translationX = offsetXAnim.value
                        translationY = offsetYAnim.value
                    }

                if (highResRequest != null) {
                    AsyncImage(
                        model = highResRequest,
                        contentDescription = "Pratinjau gambar layar penuh",
                        contentScale = ContentScale.Fit,
                        modifier = zoomModifier
                    )
                } else if (fallbackBitmap != null) {
                    Image(
                        bitmap = fallbackBitmap.asImageBitmap(),
                        contentDescription = "Pratinjau gambar layar penuh",
                        contentScale = ContentScale.Fit,
                        modifier = zoomModifier
                    )
                }
            }

            // Top HUD Bar (Title + Zoom Badge + Close)
            AnimatedVisibility(
                visible = showHud,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.78f),
                                    Color.Transparent
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp, end = 12.dp)
                        ) {
                            Text(
                                text = title.ifBlank { "Pratinjau Gambar" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Zoom ${(scaleAnim.value * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_image_preview_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Tutup pratinjau gambar",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Floating Zoom Controls Pill (One-handed +/-/Reset + Gesture Hint)
            AnimatedVisibility(
                visible = showHud,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.80f)
                                )
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xFF1A1C1E).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        tonalElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val canZoomOut = scaleAnim.value > MIN_ZOOM_SCALE + 0.05f
                            val canZoomIn = scaleAnim.value < MAX_ZOOM_SCALE - 0.05f

                            IconButton(
                                onClick = {
                                    val target = (scaleAnim.value - 0.75f).coerceAtLeast(MIN_ZOOM_SCALE)
                                    val ratio = if (scaleAnim.value > 0f) target / scaleAnim.value else 1f
                                    animateZoomTo(
                                        targetScale = target,
                                        targetOffset = Offset(offsetXAnim.value * ratio, offsetYAnim.value * ratio)
                                    )
                                },
                                enabled = canZoomOut,
                                modifier = Modifier.testTag("zoom_out_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HorizontalRule,
                                    contentDescription = "Perkecil gambar",
                                    tint = if (canZoomOut) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            TextButton(
                                onClick = { animateZoomTo(MIN_ZOOM_SCALE, Offset.Zero) },
                                enabled = canZoomOut,
                                modifier = Modifier.testTag("reset_zoom_image_button")
                            ) {
                                Text(
                                    text = "${(scaleAnim.value * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }

                            IconButton(
                                onClick = {
                                    val target = (scaleAnim.value + 0.75f).coerceAtMost(MAX_ZOOM_SCALE)
                                    animateZoomTo(
                                        targetScale = target,
                                        targetOffset = Offset(offsetXAnim.value, offsetYAnim.value)
                                    )
                                },
                                enabled = canZoomIn,
                                modifier = Modifier.testTag("zoom_in_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Perbesar gambar",
                                    tint = if (canZoomIn) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "Cubit atau ketuk 2x untuk memperbesar • Geser saat diperbesar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}
