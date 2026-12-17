package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.media.ImageAssetHelper
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class CanvasTool(val label: String, val icon: ImageVector) {
    PEN("Pena", Icons.Filled.Edit),
    HIGHLIGHTER("Stabilo", Icons.Filled.BorderColor),
    LINE("Garis", Icons.Filled.HorizontalRule),
    ARROW("Panah", Icons.AutoMirrored.Filled.TrendingFlat),
    RECT("Kotak", Icons.Filled.CropSquare),
    CIRCLE("Lingkaran", Icons.Filled.Circle),
    ERASER("Hapus", Icons.Filled.CleaningServices)
}

data class DrawnStroke(
    val tool: CanvasTool,
    val color: Color,
    val strokeWidth: Float,
    val points: List<Offset>
)

private val CanvasInkColors = listOf(
    Color(0xFF1F1B1A),
    Color(0xFFC63E2A),
    Color(0xFF1565C0),
    Color(0xFF1E7E4E),
    Color(0xFFD97706),
    Color(0xFF7B1FA2),
    Color(0xFF00838F),
    Color(0xFF6D4C41)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanvasEditorScreen(
    onBack: () -> Unit,
    onSaveCanvas: (localPath: String, bitmap: Bitmap, thumbBase64: String, runAiScan: Boolean) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val strokes = remember { mutableStateListOf<DrawnStroke>() }
    val redoStack = remember { mutableStateListOf<DrawnStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedTool by remember { mutableStateOf(CanvasTool.PEN) }
    var selectedColor by remember { mutableStateOf(CanvasInkColors.first()) }
    var strokeWidth by remember { mutableFloatStateOf(8f) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1440)) }
    var isSaving by remember { mutableStateOf(false) }

    fun exportAndSave(runAiScan: Boolean) {
        if (strokes.isEmpty() || isSaving) return
        isSaving = true
        scope.launch {
            val w = canvasSize.width.coerceIn(720, 1440)
            val h = canvasSize.height.coerceIn(720, 1920)
            val bitmap = renderStrokesToBitmap(strokes.toList(), w, h, canvasSize)
            ImageAssetHelper.saveBitmapAsPng(context, bitmap, "sketch")
                .onSuccess { (path, thumb) ->
                    isSaving = false
                    onSaveCanvas(path, bitmap, thumb, runAiScan)
                }
                .onFailure {
                    isSaving = false
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kanvas Sketsa & Diagram") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("canvas_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (strokes.isNotEmpty()) {
                                redoStack.add(strokes.removeAt(strokes.lastIndex))
                            }
                        },
                        enabled = strokes.isNotEmpty()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Urungkan")
                    }
                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                strokes.add(redoStack.removeAt(redoStack.lastIndex))
                            }
                        },
                        enabled = redoStack.isNotEmpty()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Ulangi")
                    }
                    IconButton(
                        onClick = {
                            strokes.clear()
                            redoStack.clear()
                        },
                        enabled = strokes.isNotEmpty()
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Bersihkan kanvas")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Tool selector row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CanvasTool.entries.forEach { tool ->
                            val active = selectedTool == tool
                            Surface(
                                onClick = { selectedTool = tool },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = tool.icon,
                                        contentDescription = tool.label,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Ink color palette + Brush width slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CanvasInkColors.forEach { ink ->
                            val isSelected = selectedColor == ink && selectedTool != CanvasTool.ERASER
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(ink)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        selectedColor = ink
                                        if (selectedTool == CanvasTool.ERASER) {
                                            selectedTool = CanvasTool.PEN
                                        }
                                    }
                            )
                        }
                        Slider(
                            value = strokeWidth,
                            onValueChange = { strokeWidth = it },
                            valueRange = 3f..28f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Save actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportAndSave(runAiScan = true) },
                            enabled = strokes.isNotEmpty() && !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("canvas_save_ai_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simpan & Scan AI")
                        }
                        Button(
                            onClick = { exportAndSave(runAiScan = false) },
                            enabled = strokes.isNotEmpty() && !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("canvas_save_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simpan Sketsa")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFFFFCF9))
                .onSizeChanged { canvasSize = it }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(selectedTool, selectedColor, strokeWidth) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                activePoints = listOf(startOffset)
                                redoStack.clear()
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activePoints = activePoints + change.position
                            },
                            onDragEnd = {
                                if (activePoints.isNotEmpty()) {
                                    val drawColor = when (selectedTool) {
                                        CanvasTool.ERASER -> Color(0xFFFFFCF9)
                                        CanvasTool.HIGHLIGHTER -> selectedColor.copy(alpha = 0.32f)
                                        else -> selectedColor
                                    }
                                    val drawWidth = when (selectedTool) {
                                        CanvasTool.ERASER -> strokeWidth * 2.5f
                                        CanvasTool.HIGHLIGHTER -> strokeWidth * 2.4f
                                        else -> strokeWidth
                                    }
                                    strokes.add(
                                        DrawnStroke(
                                            tool = selectedTool,
                                            color = drawColor,
                                            strokeWidth = drawWidth,
                                            points = activePoints
                                        )
                                    )
                                }
                                activePoints = emptyList()
                            },
                            onDragCancel = {
                                activePoints = emptyList()
                            }
                        )
                    }
            ) {
                // Subtle dotted blueprint grid for diagram alignment
                val gridStep = 44f
                var gx = gridStep
                while (gx < size.width) {
                    var gy = gridStep
                    while (gy < size.height) {
                        drawCircle(
                            color = Color(0xFFD9CFCB),
                            radius = 1.6f,
                            center = Offset(gx, gy)
                        )
                        gy += gridStep
                    }
                    gx += gridStep
                }

                strokes.forEach { stroke ->
                    drawStroke(stroke)
                }

                if (activePoints.isNotEmpty()) {
                    val previewColor = when (selectedTool) {
                        CanvasTool.ERASER -> Color(0xFFFFFCF9)
                        CanvasTool.HIGHLIGHTER -> selectedColor.copy(alpha = 0.32f)
                        else -> selectedColor
                    }
                    val previewWidth = when (selectedTool) {
                        CanvasTool.ERASER -> strokeWidth * 2.5f
                        CanvasTool.HIGHLIGHTER -> strokeWidth * 2.4f
                        else -> strokeWidth
                    }
                    drawStroke(
                        DrawnStroke(
                            tool = selectedTool,
                            color = previewColor,
                            strokeWidth = previewWidth,
                            points = activePoints
                        )
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawStroke(stroke: DrawnStroke) {
    if (stroke.points.isEmpty()) return
    val start = stroke.points.first()
    val end = stroke.points.last()
    val style = Stroke(
        width = stroke.strokeWidth,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    when (stroke.tool) {
        CanvasTool.PEN, CanvasTool.HIGHLIGHTER, CanvasTool.ERASER -> {
            if (stroke.points.size == 1) {
                drawCircle(stroke.color, stroke.strokeWidth / 2f, start)
            } else {
                val path = Path().apply {
                    moveTo(start.x, start.y)
                    for (i in 1 until stroke.points.size) {
                        lineTo(stroke.points[i].x, stroke.points[i].y)
                    }
                }
                drawPath(path = path, color = stroke.color, style = style)
            }
        }
        CanvasTool.LINE -> {
            drawLine(
                color = stroke.color,
                start = start,
                end = end,
                strokeWidth = stroke.strokeWidth,
                cap = StrokeCap.Round
            )
        }
        CanvasTool.ARROW -> {
            drawLine(
                color = stroke.color,
                start = start,
                end = end,
                strokeWidth = stroke.strokeWidth,
                cap = StrokeCap.Round
            )
            val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
            val headLen = (stroke.strokeWidth * 3.4f).coerceAtLeast(22f)
            val wing1 = Offset(
                (end.x - headLen * cos(angle - Math.PI / 6)).toFloat(),
                (end.y - headLen * sin(angle - Math.PI / 6)).toFloat()
            )
            val wing2 = Offset(
                (end.x - headLen * cos(angle + Math.PI / 6)).toFloat(),
                (end.y - headLen * sin(angle + Math.PI / 6)).toFloat()
            )
            drawLine(stroke.color, end, wing1, stroke.strokeWidth, StrokeCap.Round)
            drawLine(stroke.color, end, wing2, stroke.strokeWidth, StrokeCap.Round)
        }
        CanvasTool.RECT -> {
            val left = min(start.x, end.x)
            val top = min(start.y, end.y)
            val w = kotlin.math.abs(end.x - start.x)
            val h = kotlin.math.abs(end.y - start.y)
            drawRect(
                color = stroke.color,
                topLeft = Offset(left, top),
                size = Size(w, h),
                style = style
            )
        }
        CanvasTool.CIRCLE -> {
            val left = min(start.x, end.x)
            val top = min(start.y, end.y)
            val w = kotlin.math.abs(end.x - start.x)
            val h = kotlin.math.abs(end.y - start.y)
            drawOval(
                color = stroke.color,
                topLeft = Offset(left, top),
                size = Size(w, h),
                style = style
            )
        }
    }
}

private fun renderStrokesToBitmap(
    strokes: List<DrawnStroke>,
    targetWidth: Int,
    targetHeight: Int,
    sourceSize: IntSize
): Bitmap {
    val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(android.graphics.Color.rgb(255, 252, 249))

    val sx = if (sourceSize.width > 0) targetWidth.toFloat() / sourceSize.width else 1f
    val sy = if (sourceSize.height > 0) targetHeight.toFloat() / sourceSize.height else 1f

    strokes.forEach { stroke ->
        if (stroke.points.isEmpty()) return@forEach
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = stroke.color.toArgb()
            strokeWidth = stroke.strokeWidth * ((sx + sy) / 2f)
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
        val start = Offset(stroke.points.first().x * sx, stroke.points.first().y * sy)
        val end = Offset(stroke.points.last().x * sx, stroke.points.last().y * sy)

        when (stroke.tool) {
            CanvasTool.PEN, CanvasTool.HIGHLIGHTER, CanvasTool.ERASER -> {
                val path = AndroidPath().apply {
                    moveTo(start.x, start.y)
                    for (i in 1 until stroke.points.size) {
                        lineTo(stroke.points[i].x * sx, stroke.points[i].y * sy)
                    }
                }
                canvas.drawPath(path, paint)
            }
            CanvasTool.LINE -> canvas.drawLine(start.x, start.y, end.x, end.y, paint)
            CanvasTool.ARROW -> {
                canvas.drawLine(start.x, start.y, end.x, end.y, paint)
                val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
                val headLen = (paint.strokeWidth * 3.4f).coerceAtLeast(22f)
                canvas.drawLine(
                    end.x, end.y,
                    (end.x - headLen * cos(angle - Math.PI / 6)).toFloat(),
                    (end.y - headLen * sin(angle - Math.PI / 6)).toFloat(),
                    paint
                )
                canvas.drawLine(
                    end.x, end.y,
                    (end.x - headLen * cos(angle + Math.PI / 6)).toFloat(),
                    (end.y - headLen * sin(angle + Math.PI / 6)).toFloat(),
                    paint
                )
            }
            CanvasTool.RECT -> {
                canvas.drawRect(
                    min(start.x, end.x),
                    min(start.y, end.y),
                    kotlin.math.max(start.x, end.x),
                    kotlin.math.max(start.y, end.y),
                    paint
                )
            }
            CanvasTool.CIRCLE -> {
                canvas.drawOval(
                    min(start.x, end.x),
                    min(start.y, end.y),
                    kotlin.math.max(start.x, end.x),
                    kotlin.math.max(start.y, end.y),
                    paint
                )
            }
        }
    }
    return bmp
}
