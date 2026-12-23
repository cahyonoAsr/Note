package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * CapLensa-inspired Animated Frosted Crystal Web Screen Cover Themes (10 frost themes)
 * + 1 Pure Black AMOLED Clock Theme ("Jam Layar Hitam").
 * Every single theme features continuous, seamless 60fps motion tailored to its palette.
 */
enum class FrostCoverTheme(
    val id: Int,
    val label: String,
    val subtitle: String,
    val isBlackClock: Boolean,
    val baseTop: Color,
    val baseBottom: Color,
    val cardFill: Color,
    val crystalPrimary: Color,
    val crystalAccent: Color,
    val dropletColor: Color,
    val textColor: Color
) {
    ARCTIC_ICE(
        id = 0,
        label = "Es Arktik",
        subtitle = "Hujan salju & jaring es CapLensa",
        isBlackClock = false,
        baseTop = Color(0xFF1A3045),
        baseBottom = Color(0xFF223D57),
        cardFill = Color(0xFF102030),
        crystalPrimary = Color(0xFFE3F4FF),
        crystalAccent = Color(0xFF8CCBFF),
        dropletColor = Color(0xFF7FD4FF),
        textColor = Color(0xFFF3F9FF)
    ),
    BLACK_CLOCK(
        id = 5,
        label = "Jam Layar Hitam",
        subtitle = "AMOLED hitam pekat & cincin orbit",
        isBlackClock = true,
        baseTop = Color(0xFF000000),
        baseBottom = Color(0xFF000000),
        cardFill = Color(0xFF000000),
        crystalPrimary = Color(0xFFBEE3FF),
        crystalAccent = Color(0xFF6DA8D6),
        dropletColor = Color(0xFF7FD4FF),
        textColor = Color(0xFFF5F8FC)
    ),
    NORTHERN_AURORA(
        id = 1,
        label = "Aurora Utara",
        subtitle = "Gelombang aurora & embun frost",
        isBlackClock = false,
        baseTop = Color(0xFF0C2330),
        baseBottom = Color(0xFF123B3F),
        cardFill = Color(0xFF091B24),
        crystalPrimary = Color(0xFFD6FFF4),
        crystalAccent = Color(0xFF5CE8C8),
        dropletColor = Color(0xFF5CE8C8),
        textColor = Color(0xFFECFFF9)
    ),
    SAKURA_FROST(
        id = 2,
        label = "Kaca Sakura",
        subtitle = "Kelopak sakura gugur berkilau",
        isBlackClock = false,
        baseTop = Color(0xFF331826),
        baseBottom = Color(0xFF4B2437),
        cardFill = Color(0xFF24101B),
        crystalPrimary = Color(0xFFFFEAF2),
        crystalAccent = Color(0xFFFFA8CC),
        dropletColor = Color(0xFFFF9EC6),
        textColor = Color(0xFFFFF4F8)
    ),
    EMERALD_MIST(
        id = 3,
        label = "Embun Zamrud",
        subtitle = "Kunang-kunang & kabut zamrud",
        isBlackClock = false,
        baseTop = Color(0xFF0E2920),
        baseBottom = Color(0xFF174435),
        cardFill = Color(0xFF0A1D17),
        crystalPrimary = Color(0xFFDEFFEF),
        crystalAccent = Color(0xFF72E6B3),
        dropletColor = Color(0xFF66E0AA),
        textColor = Color(0xFFEDFFF6)
    ),
    GOLDEN_CRYSTAL(
        id = 4,
        label = "Kristal Emas",
        subtitle = "Serbuk emas & sinar prisma",
        isBlackClock = false,
        baseTop = Color(0xFF2B1F11),
        baseBottom = Color(0xFF42301A),
        cardFill = Color(0xFF1E150B),
        crystalPrimary = Color(0xFFFFF4DC),
        crystalAccent = Color(0xFFFFCE73),
        dropletColor = Color(0xFFFFC85C),
        textColor = Color(0xFFFFF8EA)
    ),
    LAVENDER_MIST(
        id = 6,
        label = "Kabut Lavender",
        subtitle = "Cincin prisma & debu bintang",
        isBlackClock = false,
        baseTop = Color(0xFF221A3B),
        baseBottom = Color(0xFF342758),
        cardFill = Color(0xFF171129),
        crystalPrimary = Color(0xFFF0E8FF),
        crystalAccent = Color(0xFFC4A7FF),
        dropletColor = Color(0xFFBA9BFF),
        textColor = Color(0xFFF7F2FF)
    ),
    SAPPHIRE_ICE(
        id = 7,
        label = "Es Safir",
        subtitle = "Komet es & salju biru malam",
        isBlackClock = false,
        baseTop = Color(0xFF0E1B3D),
        baseBottom = Color(0xFF172D61),
        cardFill = Color(0xFF091229),
        crystalPrimary = Color(0xFFDFE9FF),
        crystalAccent = Color(0xFF7EB0FF),
        dropletColor = Color(0xFF73A9FF),
        textColor = Color(0xFFF0F5FF)
    ),
    RUBY_FROST(
        id = 8,
        label = "Embun Ruby",
        subtitle = "Bara embun & kristal marun",
        isBlackClock = false,
        baseTop = Color(0xFF36121A),
        baseBottom = Color(0xFF521C29),
        cardFill = Color(0xFF260C12),
        crystalPrimary = Color(0xFFFFE5EB),
        crystalAccent = Color(0xFFFF8DA6),
        dropletColor = Color(0xFFFF7A98),
        textColor = Color(0xFFFFF2F5)
    ),
    SILVER_MIRROR(
        id = 9,
        label = "Kristal Perak",
        subtitle = "Kilau perak & berlian es jatuh",
        isBlackClock = false,
        baseTop = Color(0xFF20252C),
        baseBottom = Color(0xFF313944),
        cardFill = Color(0xFF15191F),
        crystalPrimary = Color(0xFFF2F6FA),
        crystalAccent = Color(0xFFC4D1DE),
        dropletColor = Color(0xFFB7CBE0),
        textColor = Color(0xFFF8FAFC)
    ),
    CORAL_TWILIGHT(
        id = 10,
        label = "Senja Koral",
        subtitle = "Gelembung senja & sinar hangat",
        isBlackClock = false,
        baseTop = Color(0xFF361D19),
        baseBottom = Color(0xFF502B24),
        cardFill = Color(0xFF261310),
        crystalPrimary = Color(0xFFFFECE6),
        crystalAccent = Color(0xFFFFA68A),
        dropletColor = Color(0xFFFF9A7A),
        textColor = Color(0xFFFFF5F2)
    );

    companion object {
        fun fromId(id: Int): FrostCoverTheme = entries.firstOrNull { it.id == id } ?: ARCTIC_ICE
    }
}

private data class FrostWebSpec(
    val anchorX: Float,
    val anchorY: Float,
    val startAngleDeg: Float,
    val sweepAngleDeg: Float,
    val spokeCount: Int,
    val ringCount: Int,
    val radiusFraction: Float,
    val phaseOffset: Float
)

private data class FallingBokehSpec(
    val startX: Float,
    val startY: Float,
    val coreRadiusDp: Float,
    val haloMultiplier: Float,
    val fallSpeedPerSec: Float,
    val swayAmplitude: Float,
    val swayFreq: Float,
    val phase: Float,
    val alphaBase: Float
)

private data class FallingStarSpec(
    val startX: Float,
    val startY: Float,
    val radiusDp: Float,
    val fallSpeedPerSec: Float,
    val swayAmplitude: Float,
    val swayFreq: Float,
    val rotationDegPerSec: Float,
    val phase: Float,
    val alphaBase: Float
)

private data class ThemeAmbientParticle(
    val startX: Float,
    val startY: Float,
    val sizeDp: Float,
    val speedY: Float,
    val speedX: Float,
    val swayAmp: Float,
    val phase: Float,
    val rotSpeed: Float,
    val alphaBase: Float
)

/**
 * CapLensa-style full-screen animated frost screen cover & AMOLED Pure Black Clock overlay.
 * Uses a single zero-recomposition frame clock (withFrameNanos) while mounted so every theme
 * displays silky-smooth continuous falling snow/bokeh, rotating crystals, sweeping frost light,
 * living shimmer webs, and theme-unique signature motion (0% CPU/battery when hidden).
 */
@Composable
fun FrostCoverOverlay(
    visible: Boolean,
    themeId: Int,
    timeoutSeconds: Int,
    animSpeedMs: Int,
    intensity: Float,
    showClock: Boolean,
    showSeconds: Boolean,
    onRevealFractionChanged: (Float) -> Unit,
    onDismissComplete: () -> Unit
) {
    val theme = remember(themeId) { FrostCoverTheme.fromId(themeId) }
    val scope = rememberCoroutineScope()
    val revealAnim = remember { Animatable(0f) }
    var isMounted by remember { mutableStateOf(visible) }
    var isDismissing by remember { mutableStateOf(false) }
    var swipeMeltFraction by remember { mutableFloatStateOf(0f) }

    // Monotonic elapsed seconds driven by withFrameNanos — read ONLY in draw/graphicsLayer phases!
    val animTimeState = remember { mutableFloatStateOf(0f) }

    val frostEasing = remember { CubicBezierEasing(0.18f, 0.90f, 0.24f, 1f) }
    val meltEasing = remember { CubicBezierEasing(0.32f, 0f, 0.2f, 1f) }

    fun triggerMeltDismiss() {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            revealAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 280, easing = meltEasing)
            )
            swipeMeltFraction = 0f
            isMounted = false
            isDismissing = false
            onRevealFractionChanged(0f)
            onDismissComplete()
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            isMounted = true
            isDismissing = false
            swipeMeltFraction = 0f
            revealAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = animSpeedMs.coerceIn(500, 2400),
                    easing = frostEasing
                )
            )
        } else if (isMounted && !isDismissing) {
            revealAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 260, easing = meltEasing)
            )
            isMounted = false
            onRevealFractionChanged(0f)
        }
    }

    val effectiveReveal = (revealAnim.value * (1f - swipeMeltFraction * 0.72f)).coerceIn(0f, 1f)

    LaunchedEffect(effectiveReveal, isMounted) {
        onRevealFractionChanged(if (isMounted) effectiveReveal else 0f)
    }

    if (!isMounted && !visible) return

    BackHandler(enabled = isMounted) {
        triggerMeltDismiss()
    }

    // Continuous 60fps monotonic frame clock (runs ONLY while overlay is visible)
    LaunchedEffect(isMounted) {
        var lastFrameNanos = 0L
        while (isActive && isMounted) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val dtSec = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    animTimeState.floatValue += dtSec
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    // Live 1-second digital clock ticker
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isMounted) {
        while (isMounted) {
            nowMillis = System.currentTimeMillis()
            val delayMs = 1000L - (nowMillis % 1000L)
            delay(delayMs.coerceIn(250L, 1000L))
        }
    }

    val timeMain = remember(nowMillis) {
        SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMillis))
    }
    val timeWithSeconds = remember(nowMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(nowMillis))
    }
    val timeSeconds = remember(nowMillis) {
        SimpleDateFormat("ss", Locale.US).format(Date(nowMillis))
    }
    val shortDateLabel = remember(nowMillis) {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(nowMillis))
    }
    val fullDateLabel = remember(nowMillis) {
        SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(nowMillis))
    }
    val modeBadgeText = remember(timeoutSeconds) {
        when {
            timeoutSeconds <= 0 -> "MODE BEKU • Manual"
            timeoutSeconds < 60 -> "MODE BEKU • $timeoutSeconds dtk"
            timeoutSeconds % 60 == 0 -> "MODE BEKU • ${timeoutSeconds / 60} mnt"
            else -> "MODE BEKU • ${timeoutSeconds / 60}m ${timeoutSeconds % 60}d"
        }
    }

    // Speed multiplier respects user's chosen Animation Speed setting (Cepat / Normal / Lambat)
    val motionSpeedScale = remember(animSpeedMs) {
        when {
            animSpeedMs <= 750 -> 1.38f
            animSpeedMs >= 1650 -> 0.72f
            else -> 1.0f
        }
    }

    // Precomputed geometric spiderweb frost lattices anchored at top & bottom corners/edges
    val frostWebs = remember {
        listOf(
            FrostWebSpec(0.0f, 0.0f, 2f, 94f, spokeCount = 6, ringCount = 5, radiusFraction = 0.60f, phaseOffset = 0.00f),
            FrostWebSpec(0.36f, -0.02f, 25f, 130f, spokeCount = 5, ringCount = 4, radiusFraction = 0.42f, phaseOffset = 0.07f),
            FrostWebSpec(1.0f, 0.0f, 88f, 94f, spokeCount = 6, ringCount = 5, radiusFraction = 0.62f, phaseOffset = 0.03f),
            FrostWebSpec(0.74f, -0.01f, 38f, 118f, spokeCount = 5, ringCount = 4, radiusFraction = 0.44f, phaseOffset = 0.10f),
            FrostWebSpec(0.0f, 1.0f, -94f, 94f, spokeCount = 6, ringCount = 5, radiusFraction = 0.58f, phaseOffset = 0.02f),
            FrostWebSpec(0.30f, 1.02f, -150f, 122f, spokeCount = 5, ringCount = 4, radiusFraction = 0.40f, phaseOffset = 0.09f),
            FrostWebSpec(1.0f, 1.0f, -182f, 94f, spokeCount = 6, ringCount = 5, radiusFraction = 0.60f, phaseOffset = 0.04f),
            FrostWebSpec(0.72f, 1.01f, -155f, 124f, spokeCount = 5, ringCount = 4, radiusFraction = 0.43f, phaseOffset = 0.11f)
        )
    }

    // Continuous falling CapLensa bokeh frost orbs (layered parallax depth speeds)
    val fallingBokehOrbs = remember {
        List(24) { idx ->
            val depth = (idx % 3) // 0=far, 1=mid, 2=near
            FallingBokehSpec(
                startX = ((idx * 41 + 13) % 94 + 3) / 100f,
                startY = ((idx * 67 + 17) % 100) / 100f,
                coreRadiusDp = 2.1f + depth * 1.15f + ((idx * 19) % 5) * 0.22f,
                haloMultiplier = 2.4f + (idx % 3) * 0.25f,
                fallSpeedPerSec = 0.042f + depth * 0.026f + (idx % 4) * 0.008f,
                swayAmplitude = 0.016f + (idx % 4) * 0.008f,
                swayFreq = 0.55f + (idx % 5) * 0.14f,
                phase = idx * 0.73f,
                alphaBase = 0.58f + depth * 0.14f
            )
        }
    }

    // Continuous falling & rotating 6-pointed CapLensa star crystals
    val fallingStars = remember {
        List(16) { idx ->
            val isPairSmall = idx % 2 == 1
            FallingStarSpec(
                startX = ((idx * 53 + 9) % 92 + 4) / 100f,
                startY = ((idx * 47 + 23) % 100) / 100f,
                radiusDp = if (isPairSmall) 5.2f + (idx % 3) * 1.1f else 8.4f + (idx % 3) * 1.4f,
                fallSpeedPerSec = 0.036f + (idx % 4) * 0.016f,
                swayAmplitude = 0.020f + (idx % 3) * 0.010f,
                swayFreq = 0.48f + (idx % 4) * 0.16f,
                rotationDegPerSec = (if (idx % 2 == 0) 1f else -1f) * (24f + (idx % 4) * 11f),
                phase = idx * 1.17f,
                alphaBase = if (isPairSmall) 0.68f else 0.88f
            )
        }
    }

    // Theme-specific moving accent particles (petals, fireflies, stardust, diamonds, bubbles, embers)
    val themeParticles = remember {
        List(18) { idx ->
            ThemeAmbientParticle(
                startX = ((idx * 37 + 19) % 94 + 3) / 100f,
                startY = ((idx * 61 + 11) % 100) / 100f,
                sizeDp = 4.2f + (idx % 5) * 1.9f,
                speedY = 0.048f + (idx % 4) * 0.022f,
                speedX = (if (idx % 2 == 0) 1f else -1f) * (0.012f + (idx % 3) * 0.008f),
                swayAmp = 0.025f + (idx % 4) * 0.012f,
                phase = idx * 0.91f,
                rotSpeed = (if (idx % 2 == 0) 1f else -1f) * (32f + (idx % 5) * 14f),
                alphaBase = 0.50f + (idx % 4) * 0.12f
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("frost_cover_overlay")
            .pointerInput(isMounted) {
                detectTapGestures(onTap = { triggerMeltDismiss() })
            }
            .pointerInput(isMounted) {
                var cumulativeDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { cumulativeDrag = 0f },
                    onDragEnd = {
                        if (swipeMeltFraction > 0.24f) {
                            triggerMeltDismiss()
                        } else {
                            swipeMeltFraction = 0f
                        }
                    },
                    onDragCancel = { swipeMeltFraction = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount < 0f || cumulativeDrag < 0f) {
                            cumulativeDrag = (cumulativeDrag + dragAmount).coerceAtMost(0f)
                            swipeMeltFraction = (-cumulativeDrag / 300f).coerceIn(0f, 1f)
                        }
                    }
                )
            }
    ) {
        // Full-Screen Living Animated Canvas (reads animTimeState ONLY in draw phase -> 0 recompositions)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f || effectiveReveal <= 0.001f) return@Canvas

            val t = animTimeState.floatValue * motionSpeedScale
            val shimmerWave = (sin(t * 1.45f) * 0.5f + 0.5f)

            if (theme.isBlackClock) {
                // PURE AMOLED #000000 Background
                drawRect(color = Color.Black.copy(alpha = effectiveReveal))

                // Delicate breathing spiderweb corners on AMOLED black
                val blackWebAlpha = effectiveReveal * (0.16f + 0.08f * shimmerWave) * intensity
                frostWebs.take(4).forEachIndexed { idx, web ->
                    val localProgress = ((effectiveReveal - web.phaseOffset) / (1f - web.phaseOffset)).coerceIn(0f, 1f)
                    if (localProgress > 0.02f) {
                        drawFrostSpiderWeb(
                            web = web,
                            progress = localProgress,
                            shimmerTime = t + idx * 0.6f,
                            baseColor = theme.crystalAccent,
                            alpha = blackWebAlpha
                        )
                    }
                }

                // Continuously falling subtle AMOLED starlight snow (tiny pixel footprint -> battery safe!)
                val blackReveal = ((effectiveReveal - 0.14f) / 0.86f).coerceIn(0f, 1f)
                if (blackReveal > 0.01f) {
                    fallingStars.take(10).forEach { star ->
                        val rawY = (star.startY + t * star.fallSpeedPerSec * 0.8f) % 1.14f - 0.07f
                        val xFrac = (star.startX + sin(t * star.swayFreq + star.phase) * star.swayAmplitude).coerceIn(0.02f, 0.98f)
                        val twinkle = 0.45f + 0.55f * (sin(t * 2.1f + star.phase) * 0.5f + 0.5f)
                        drawStarSnowflake(
                            center = Offset(xFrac * w, rawY * h),
                            radiusPx = (star.radiusDp * 0.72f).dp.toPx(),
                            rotationDeg = t * star.rotationDegPerSec + star.phase * 45f,
                            color = theme.crystalPrimary.copy(alpha = 0.42f * twinkle * blackReveal),
                            strokeWidthPx = 1.0.dp.toPx()
                        )
                    }

                    // Smoothly orbiting luminous seconds ring centered around the clock
                    val driftX = cos(t * 0.18f) * 14.dp.toPx()
                    val driftY = sin(t * 0.13f) * 18.dp.toPx()
                    val ringCenter = Offset(w * 0.5f + driftX, h * 0.5f + driftY)
                    val ringRadius = (size.minDimension * 0.39f).coerceIn(120.dp.toPx(), 178.dp.toPx())
                    val ringTopLeft = Offset(ringCenter.x - ringRadius, ringCenter.y - ringRadius)
                    val ringSize = Size(ringRadius * 2f, ringRadius * 2f)

                    // Faint circular hairline track
                    drawCircle(
                        color = theme.crystalAccent.copy(alpha = 0.14f * blackReveal),
                        radius = ringRadius,
                        center = ringCenter,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    // Continuously gliding glowing comet arc
                    val sweepStart = (t * 28f) % 360f
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.72f to theme.crystalAccent.copy(alpha = 0.18f * blackReveal),
                            0.94f to theme.crystalPrimary.copy(alpha = 0.75f * blackReveal),
                            1.0f to Color.Transparent,
                            center = ringCenter
                        ),
                        startAngle = sweepStart,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = ringSize,
                        style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Leading luminous star dot on the orbit ring
                    val headAngleRad = Math.toRadians((sweepStart + 104f).toDouble())
                    val headPos = Offset(
                        ringCenter.x + (cos(headAngleRad) * ringRadius).toFloat(),
                        ringCenter.y + (sin(headAngleRad) * ringRadius).toFloat()
                    )
                    drawCircle(
                        color = theme.crystalAccent.copy(alpha = 0.28f * blackReveal),
                        radius = 7.dp.toPx(),
                        center = headPos
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.90f * blackReveal),
                        radius = 2.6.dp.toPx(),
                        center = headPos
                    )
                }
            } else {
                // 1. Translucent Frosted Glass Tint (underlying app remains softly visible like CapLensa!)
                val glassAlpha = ((0.50f + 0.28f * intensity) * effectiveReveal).coerceIn(0f, 0.86f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            theme.baseTop.copy(alpha = glassAlpha),
                            theme.baseBottom.copy(alpha = (glassAlpha * 0.95f).coerceIn(0f, 0.84f)),
                            theme.baseTop.copy(alpha = (glassAlpha * 1.03f).coerceIn(0f, 0.88f))
                        )
                    )
                )

                // 2. Living Theme-Specific Signature Background Motion (unique for every single theme!)
                drawThemeSignatureMotion(
                    theme = theme,
                    t = t,
                    reveal = effectiveReveal,
                    intensity = intensity,
                    particles = themeParticles
                )

                // 3. Breathing Edge Cold-Frost Vignette Glow
                val edgeGlowAlpha = (0.12f + 0.06f * shimmerWave) * intensity * effectiveReveal
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to theme.crystalPrimary.copy(alpha = edgeGlowAlpha),
                        0.22f to Color.Transparent,
                        0.78f to Color.Transparent,
                        1.0f to theme.crystalPrimary.copy(alpha = edgeGlowAlpha * 1.1f)
                    )
                )

                // 4. Sweeping Diagonal Frosted Glass Refraction Sheen (glides slowly across the screen!)
                val sweepProgress = (t * 0.11f) % 1f
                val bandOffset = (sweepProgress * 2.2f - 0.6f) * w
                drawLine(
                    color = theme.crystalPrimary.copy(alpha = 0.11f * effectiveReveal * intensity),
                    start = Offset(bandOffset - w * 0.15f, 0f),
                    end = Offset(bandOffset + w * 0.55f, h),
                    strokeWidth = 28.dp.toPx()
                )
                drawLine(
                    color = theme.crystalPrimary.copy(alpha = (0.09f + 0.05f * shimmerWave) * effectiveReveal * intensity),
                    start = Offset(bandOffset - w * 0.12f, 0f),
                    end = Offset(bandOffset + w * 0.58f, h),
                    strokeWidth = 1.6.dp.toPx()
                )
                // Secondary counter-drifting hairline ice reflection
                val crossShift = sin(t * 0.35f) * w * 0.06f
                drawLine(
                    color = theme.crystalPrimary.copy(alpha = 0.08f * effectiveReveal * intensity),
                    start = Offset(w * 0.78f + crossShift, h * 0.02f),
                    end = Offset(w * 0.04f - crossShift, h * 0.74f),
                    strokeWidth = 1.3.dp.toPx()
                )

                // 5. Living Spreading Geometric Spiderweb Frost Lattices (top & bottom edges with shimmer wave!)
                val webAlpha = (0.48f + 0.34f * intensity) * effectiveReveal
                frostWebs.forEachIndexed { idx, web ->
                    val localProgress = ((effectiveReveal - web.phaseOffset) / (1f - web.phaseOffset)).coerceIn(0f, 1f)
                    if (localProgress > 0.01f) {
                        drawFrostSpiderWeb(
                            web = web,
                            progress = localProgress,
                            shimmerTime = t + idx * 0.45f,
                            baseColor = theme.crystalPrimary,
                            alpha = webAlpha
                        )
                    }
                }

                // 6. Continuous Falling Glowing Bokeh Frost Orbs (authentic CapLensa snowfall motion!)
                val particleReveal = ((effectiveReveal - 0.12f) / 0.88f).coerceIn(0f, 1f)
                if (particleReveal > 0.01f) {
                    fallingBokehOrbs.forEach { orb ->
                        // Smooth continuous top-to-bottom wrap with zero jumps
                        val yFrac = ((orb.startY + t * orb.fallSpeedPerSec) % 1.16f) - 0.08f
                        val xFrac = (orb.startX + sin(t * orb.swayFreq + orb.phase) * orb.swayAmplitude).coerceIn(0.01f, 0.99f)
                        val cx = xFrac * w
                        val cy = yFrac * h
                        val coreR = orb.coreRadiusDp.dp.toPx()
                        val haloR = coreR * orb.haloMultiplier
                        val pulse = 0.78f + 0.22f * sin(t * 2.2f + orb.phase)
                        val alpha = (orb.alphaBase * particleReveal * pulse).coerceIn(0f, 1f)

                        // Soft translucent outer frost bokeh halo
                        drawCircle(
                            color = theme.crystalPrimary.copy(alpha = alpha * 0.25f),
                            radius = haloR,
                            center = Offset(cx, cy)
                        )
                        // Subtle glowing rim
                        drawCircle(
                            color = theme.crystalAccent.copy(alpha = alpha * 0.22f),
                            radius = haloR,
                            center = Offset(cx, cy),
                            style = Stroke(width = 0.8.dp.toPx())
                        )
                        // Crisp bright center snow core dot
                        drawCircle(
                            color = Color.White.copy(alpha = alpha),
                            radius = coreR,
                            center = Offset(cx, cy)
                        )
                    }

                    // 7. Continuous Falling & Spinning 6-Pointed Star Snowflakes
                    fallingStars.forEach { star ->
                        val yFrac = ((star.startY + t * star.fallSpeedPerSec) % 1.14f) - 0.07f
                        val xFrac = (star.startX + sin(t * star.swayFreq + star.phase) * star.swayAmplitude).coerceIn(0.02f, 0.98f)
                        val twinkle = 0.68f + 0.32f * (sin(t * 2.6f + star.phase) * 0.5f + 0.5f)
                        val starAlpha = (star.alphaBase * particleReveal * twinkle).coerceIn(0f, 1f)
                        drawStarSnowflake(
                            center = Offset(xFrac * w, yFrac * h),
                            radiusPx = star.radiusDp.dp.toPx(),
                            rotationDeg = t * star.rotationDegPerSec + star.phase * 40f,
                            color = theme.crystalPrimary.copy(alpha = starAlpha),
                            strokeWidthPx = 1.25.dp.toPx()
                        )
                    }
                }
            }
        }

        // Foreground CapLensa HUD Overlay
        val contentAlpha = ((effectiveReveal - 0.14f) / 0.86f).coerceIn(0f, 1f)
        val contentScale = 0.94f + 0.06f * contentAlpha

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .graphicsLayer { alpha = contentAlpha }
        ) {
            // Top HUD Row: Left "MODE BEKU • <waktu>" pill + Right circular Close (X) button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (theme.isBlackClock) {
                        Color(0xFF0C1117).copy(alpha = 0.82f)
                    } else {
                        theme.cardFill.copy(alpha = 0.56f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = theme.crystalAccent.copy(alpha = if (theme.isBlackClock) 0.32f else 0.46f)
                    ),
                    modifier = Modifier.testTag("frost_mode_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FrostDropletIcon(
                            color = theme.dropletColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = modeBadgeText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.4.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = theme.textColor
                        )
                    }
                }

                // 48.dp accessible circular close button matching CapLensa top-right X
                Surface(
                    onClick = { triggerMeltDismiss() },
                    shape = CircleShape,
                    color = if (theme.isBlackClock) {
                        Color(0xFF0C1117).copy(alpha = 0.82f)
                    } else {
                        theme.cardFill.copy(alpha = 0.56f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = theme.crystalAccent.copy(alpha = if (theme.isBlackClock) 0.34f else 0.48f)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("frost_close_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup layar beku",
                            tint = theme.textColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Center Panel: Either AMOLED Pure Black Clock OR CapLensa Frosted Glass Card
            if (theme.isBlackClock) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            val t = animTimeState.floatValue * motionSpeedScale
                            translationX = cos(t * 0.18f) * 14.dp.toPx()
                            translationY = sin(t * 0.13f) * 18.dp.toPx()
                            scaleX = contentScale
                            scaleY = contentScale
                        }
                ) {
                    Surface(
                        shape = CircleShape,
                        color = theme.crystalAccent.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, theme.crystalAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            SnowflakeEmblemIcon(
                                color = theme.crystalPrimary.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .size(28.dp)
                                    .graphicsLayer {
                                        rotationZ = (animTimeState.floatValue * 18f * motionSpeedScale) % 360f
                                    }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = timeMain,
                            fontSize = 80.sp,
                            fontWeight = FontWeight.ExtraLight,
                            letterSpacing = (-2).sp,
                            color = theme.textColor
                        )
                        if (showSeconds) {
                            Text(
                                text = ":$timeSeconds",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Light,
                                color = theme.crystalAccent,
                                modifier = Modifier.padding(bottom = 14.dp, start = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = fullDateLabel.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textColor.copy(alpha = 0.78f),
                        letterSpacing = 0.5.sp
                    )

                    Text(
                        text = "Jam Layar Hitam • Hemat Baterai AMOLED",
                        style = MaterialTheme.typography.labelLarge,
                        color = theme.crystalAccent
                    )

                    Text(
                        text = "Ketuk di mana saja untuk melanjutkan catatan",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textColor.copy(alpha = 0.58f),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                // Authentic CapLensa Centered Frosted Glass Card with rotating & gently breathing snowflake badge
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = theme.cardFill.copy(alpha = 0.68f),
                    border = BorderStroke(
                        width = 1.25.dp,
                        color = theme.crystalAccent.copy(alpha = 0.46f)
                    ),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(min = 264.dp, max = 328.dp)
                        .graphicsLayer {
                            val t = animTimeState.floatValue * motionSpeedScale
                            val gentleFloat = sin(t * 1.15f) * 3.dp.toPx()
                            translationY = gentleFloat
                            scaleX = contentScale
                            scaleY = contentScale
                        }
                        .testTag("frost_center_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp)
                    ) {
                        // Circular Snowflake Badge with continuous slow crystal spin & soft pulse
                        Surface(
                            shape = CircleShape,
                            color = theme.crystalAccent.copy(alpha = 0.18f),
                            border = BorderStroke(1.5.dp, theme.crystalAccent.copy(alpha = 0.68f)),
                            modifier = Modifier
                                .size(62.dp)
                                .graphicsLayer {
                                    val t = animTimeState.floatValue * motionSpeedScale
                                    val pulseScale = 1f + sin(t * 2.1f) * 0.035f
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                SnowflakeEmblemIcon(
                                    color = Color.White,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .graphicsLayer {
                                            rotationZ = (animTimeState.floatValue * 22f * motionSpeedScale) % 360f
                                        }
                                )
                            }
                        }

                        if (showClock) {
                            val clockDisplay = if (showSeconds) timeWithSeconds else timeMain
                            Text(
                                text = "$shortDateLabel • $clockDisplay",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.4.sp
                                ),
                                color = theme.textColor,
                                textAlign = TextAlign.Center
                            )
                        }

                        Text(
                            text = "Layar Beku • Hemat Baterai",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = theme.crystalAccent,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "Ketuk di mana saja untuk melanjutkan catatan",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textColor.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom Action Capsule matching CapLensa's "Cairkan & Lanjutkan"
            Surface(
                onClick = { triggerMeltDismiss() },
                shape = RoundedCornerShape(50),
                color = if (theme.isBlackClock) {
                    Color(0xFF0C1117).copy(alpha = 0.86f)
                } else {
                    theme.cardFill.copy(alpha = 0.62f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = theme.crystalAccent.copy(alpha = if (theme.isBlackClock) 0.36f else 0.50f)
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .heightIn(min = 48.dp)
                    .testTag("frost_melt_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FrostDropletIcon(
                        color = theme.dropletColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Cairkan & Lanjutkan",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = theme.textColor
                    )
                }
            }
        }
    }
}

/**
 * Renders distinct, continuously moving ambient animations tailored to each of the 10 frost themes
 * so switching themes changes both palette AND live animated motion!
 */
private fun DrawScope.drawThemeSignatureMotion(
    theme: FrostCoverTheme,
    t: Float,
    reveal: Float,
    intensity: Float,
    particles: List<ThemeAmbientParticle>
) {
    val w = size.width
    val h = size.height
    val baseAlpha = reveal * intensity

    when (theme) {
        FrostCoverTheme.ARCTIC_ICE -> {
            // Drifting arctic cold mist clouds gliding gently across top & bottom
            val drift1 = sin(t * 0.42f) * w * 0.16f
            val drift2 = cos(t * 0.34f) * w * 0.14f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.crystalAccent.copy(alpha = 0.15f * baseAlpha), Color.Transparent),
                    center = Offset(w * 0.28f + drift1, h * 0.24f),
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = Offset(w * 0.28f + drift1, h * 0.24f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.crystalPrimary.copy(alpha = 0.12f * baseAlpha), Color.Transparent),
                    center = Offset(w * 0.74f + drift2, h * 0.76f),
                    radius = w * 0.50f
                ),
                radius = w * 0.50f,
                center = Offset(w * 0.74f + drift2, h * 0.76f)
            )
        }

        FrostCoverTheme.NORTHERN_AURORA -> {
            // Undulating northern-lights aurora silk ribbons waving smoothly across the sky
            val auroraPath = Path()
            for (ribbon in 0 until 3) {
                auroraPath.reset()
                val baseY = h * (0.22f + ribbon * 0.17f)
                val amp = h * (0.045f + ribbon * 0.014f)
                val phase = t * (0.85f + ribbon * 0.28f) + ribbon * 1.9f
                val steps = 18
                for (s in 0..steps) {
                    val xf = s.toFloat() / steps
                    val x = xf * w
                    val y = baseY + sin(xf * 2.0 * PI * 1.3 + phase).toFloat() * amp +
                        cos(xf * 2.0 * PI * 0.7 - phase * 0.6).toFloat() * (amp * 0.5f)
                    if (s == 0) auroraPath.moveTo(x, y) else auroraPath.lineTo(x, y)
                }
                drawPath(
                    path = auroraPath,
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            theme.crystalAccent.copy(alpha = 0.20f * baseAlpha),
                            theme.crystalPrimary.copy(alpha = 0.24f * baseAlpha),
                            Color(0xFF60A5FA).copy(alpha = 0.18f * baseAlpha),
                            Color.Transparent
                        )
                    ),
                    style = Stroke(width = (34 - ribbon * 6).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        FrostCoverTheme.SAKURA_FROST -> {
            // Tumbling & fluttering sakura rose petals drifting diagonally across the glass
            val petalPath = Path()
            particles.forEach { p ->
                val yFrac = ((p.startY + t * p.speedY * 1.15f) % 1.16f) - 0.08f
                val xFrac = ((p.startX + t * 0.025f + sin(t * 1.4f + p.phase) * p.swayAmp) % 1.12f + 1.12f) % 1.12f - 0.06f
                val center = Offset(xFrac * w, yFrac * h)
                val r = p.sizeDp.dp.toPx() * 1.25f
                val rot = t * p.rotSpeed + p.phase * 50f
                val flutter = 0.55f + 0.45f * sin(t * 3.0f + p.phase)
                rotate(degrees = rot, pivot = center) {
                    petalPath.reset()
                    petalPath.moveTo(center.x, center.y - r)
                    petalPath.cubicTo(
                        center.x + r * 0.85f * flutter, center.y - r * 0.35f,
                        center.x + r * 0.75f * flutter, center.y + r * 0.65f,
                        center.x, center.y + r
                    )
                    petalPath.cubicTo(
                        center.x - r * 0.75f * flutter, center.y + r * 0.65f,
                        center.x - r * 0.85f * flutter, center.y - r * 0.35f,
                        center.x, center.y - r
                    )
                    petalPath.close()
                    drawPath(
                        path = petalPath,
                        color = theme.crystalAccent.copy(alpha = p.alphaBase * 0.52f * baseAlpha)
                    )
                }
            }
        }

        FrostCoverTheme.EMERALD_MIST -> {
            // Rising glowing emerald firefly orbs weaving upward through forest mist
            particles.forEach { p ->
                val yFrac = 1.08f - ((p.startY + t * p.speedY * 0.85f) % 1.16f)
                val xFrac = (p.startX + sin(t * 1.15f + p.phase) * (p.swayAmp * 1.6f)).coerceIn(0.03f, 0.97f)
                val pos = Offset(xFrac * w, yFrac * h)
                val glowPulse = 0.35f + 0.65f * (sin(t * 2.8f + p.phase) * 0.5f + 0.5f)
                val r = p.sizeDp.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(theme.crystalAccent.copy(alpha = 0.42f * glowPulse * baseAlpha), Color.Transparent),
                        center = pos,
                        radius = r * 3.4f
                    ),
                    radius = r * 3.4f,
                    center = pos
                )
                drawCircle(
                    color = theme.crystalPrimary.copy(alpha = 0.88f * glowPulse * baseAlpha),
                    radius = r * 0.55f,
                    center = pos
                )
            }
        }

        FrostCoverTheme.GOLDEN_CRYSTAL -> {
            // Rotating warm golden prism rays + rising champagne gold sparkle motes
            val sunCenter = Offset(w * 0.5f, h * 0.48f)
            val rayLen = size.maxDimension * 0.72f
            for (i in 0 until 6) {
                val angle = Math.toRadians((t * 8f + i * 60f).toDouble())
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(theme.crystalAccent.copy(alpha = 0.14f * baseAlpha), Color.Transparent),
                        start = sunCenter,
                        end = Offset(sunCenter.x + cos(angle).toFloat() * rayLen, sunCenter.y + sin(angle).toFloat() * rayLen)
                    ),
                    start = sunCenter,
                    end = Offset(sunCenter.x + cos(angle).toFloat() * rayLen, sunCenter.y + sin(angle).toFloat() * rayLen),
                    strokeWidth = 22.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            particles.forEach { p ->
                val yFrac = 1.06f - ((p.startY + t * p.speedY) % 1.12f)
                val xFrac = (p.startX + cos(t * 1.2f + p.phase) * p.swayAmp).coerceIn(0.03f, 0.97f)
                val twinkle = 0.4f + 0.6f * (sin(t * 3.5f + p.phase) * 0.5f + 0.5f)
                drawCircle(
                    color = theme.crystalAccent.copy(alpha = 0.72f * twinkle * baseAlpha),
                    radius = (p.sizeDp * 0.45f).dp.toPx(),
                    center = Offset(xFrac * w, yFrac * h)
                )
            }
        }

        FrostCoverTheme.LAVENDER_MIST -> {
            // Expanding translucent violet prism rings pulsing gently + drifting stardust
            for (ringIdx in 0 until 3) {
                val cycle = (t * 0.18f + ringIdx * 0.333f) % 1f
                val r = cycle * size.minDimension * 0.65f
                val ringAlpha = (1f - cycle) * 0.24f * baseAlpha
                drawCircle(
                    color = theme.crystalAccent.copy(alpha = ringAlpha),
                    radius = r,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
            particles.forEach { p ->
                val yFrac = ((p.startY + t * p.speedY * 0.7f) % 1.12f) - 0.06f
                val xFrac = ((p.startX + t * p.speedX) % 1.08f + 1.08f) % 1.08f - 0.04f
                val twinkle = 0.45f + 0.55f * (sin(t * 2.4f + p.phase) * 0.5f + 0.5f)
                drawCircle(
                    color = theme.crystalPrimary.copy(alpha = 0.55f * twinkle * baseAlpha),
                    radius = (p.sizeDp * 0.4f).dp.toPx(),
                    center = Offset(xFrac * w, yFrac * h)
                )
            }
        }

        FrostCoverTheme.SAPPHIRE_ICE -> {
            // Diagonal shooting ice-comet streaks gliding across the midnight sapphire glass
            for (c in 0 until 4) {
                val cycle = (t * 0.32f + c * 0.27f) % 1.4f
                if (cycle < 0.85f) {
                    val p = cycle / 0.85f
                    val startX = w * (0.15f + c * 0.24f) + p * w * 0.55f
                    val startY = h * (0.08f + (c % 2) * 0.28f) + p * h * 0.36f
                    val tailLen = 64.dp.toPx()
                    val cometAlpha = sin(p * PI).toFloat() * 0.55f * baseAlpha
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, theme.crystalPrimary.copy(alpha = cometAlpha)),
                            start = Offset(startX - tailLen, startY - tailLen * 0.65f),
                            end = Offset(startX, startY)
                        ),
                        start = Offset(startX - tailLen, startY - tailLen * 0.65f),
                        end = Offset(startX, startY),
                        strokeWidth = 2.0.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = cometAlpha),
                        radius = 2.4.dp.toPx(),
                        center = Offset(startX, startY)
                    )
                }
            }
        }

        FrostCoverTheme.RUBY_FROST -> {
            // Rising swirling velvet crimson frost embers & ruby glow motes
            particles.forEach { p ->
                val yFrac = 1.08f - ((p.startY + t * p.speedY * 1.05f) % 1.16f)
                val xFrac = (p.startX + sin(t * 1.6f + p.phase) * (p.swayAmp * 1.4f)).coerceIn(0.02f, 0.98f)
                val pos = Offset(xFrac * w, yFrac * h)
                val flicker = 0.5f + 0.5f * sin(t * 3.8f + p.phase)
                val r = p.sizeDp.dp.toPx()
                drawCircle(
                    color = theme.crystalAccent.copy(alpha = 0.28f * flicker * baseAlpha),
                    radius = r * 2.1f,
                    center = pos
                )
                drawCircle(
                    color = theme.crystalPrimary.copy(alpha = 0.78f * flicker * baseAlpha),
                    radius = r * 0.55f,
                    center = pos
                )
            }
        }

        FrostCoverTheme.SILVER_MIRROR -> {
            // Falling rotating geometric silver ice-diamonds + gleaming platinum vertical sheen
            val sheenX = ((t * 0.16f) % 1.4f - 0.2f) * w
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, theme.crystalPrimary.copy(alpha = 0.13f * baseAlpha), Color.Transparent),
                    startX = sheenX - w * 0.18f,
                    endX = sheenX + w * 0.18f
                )
            )
            val diamondPath = Path()
            particles.forEach { p ->
                val yFrac = ((p.startY + t * p.speedY * 0.95f) % 1.14f) - 0.07f
                val xFrac = (p.startX + sin(t * 0.9f + p.phase) * p.swayAmp).coerceIn(0.03f, 0.97f)
                val c = Offset(xFrac * w, yFrac * h)
                val r = p.sizeDp.dp.toPx() * 0.9f
                rotate(degrees = t * p.rotSpeed, pivot = c) {
                    diamondPath.reset()
                    diamondPath.moveTo(c.x, c.y - r)
                    diamondPath.lineTo(c.x + r * 0.65f, c.y)
                    diamondPath.lineTo(c.x, c.y + r)
                    diamondPath.lineTo(c.x - r * 0.65f, c.y)
                    diamondPath.close()
                    drawPath(
                        path = diamondPath,
                        color = theme.crystalPrimary.copy(alpha = p.alphaBase * 0.45f * baseAlpha),
                        style = Stroke(width = 1.1.dp.toPx())
                    )
                }
            }
        }

        FrostCoverTheme.CORAL_TWILIGHT -> {
            // Soft floating warm coral-peach bokeh bubbles drifting upward & glowing
            particles.forEach { p ->
                val yFrac = 1.08f - ((p.startY + t * p.speedY * 0.78f) % 1.16f)
                val xFrac = (p.startX + sin(t * 0.95f + p.phase) * (p.swayAmp * 1.5f)).coerceIn(0.04f, 0.96f)
                val c = Offset(xFrac * w, yFrac * h)
                val r = p.sizeDp.dp.toPx() * 1.7f
                val pulse = 0.72f + 0.28f * sin(t * 1.8f + p.phase)
                drawCircle(
                    color = theme.crystalAccent.copy(alpha = 0.16f * pulse * baseAlpha),
                    radius = r,
                    center = c
                )
                drawCircle(
                    color = theme.crystalPrimary.copy(alpha = 0.34f * pulse * baseAlpha),
                    radius = r,
                    center = c,
                    style = Stroke(width = 1.0.dp.toPx())
                )
            }
        }

        FrostCoverTheme.BLACK_CLOCK -> Unit
    }
}

/**
 * Draws a living CapLensa-style spreading geometric frost spiderweb lattice from a screen corner/edge,
 * with a gentle animated icy shimmer wave pulsing outward across the concentric rings.
 */
private fun DrawScope.drawFrostSpiderWeb(
    web: FrostWebSpec,
    progress: Float,
    shimmerTime: Float,
    baseColor: Color,
    alpha: Float
) {
    val origin = Offset(web.anchorX * size.width, web.anchorY * size.height)
    val breatheScale = 1f + sin(shimmerTime * 0.9f + web.phaseOffset * 10f) * 0.018f
    val maxRadius = size.minDimension * web.radiusFraction * progress * breatheScale
    if (maxRadius < 6f) return

    val spokeCount = web.spokeCount.coerceAtLeast(3)
    val angleStep = web.sweepAngleDeg / (spokeCount - 1)
    val spokeAnglesRad = DoubleArray(spokeCount) { idx ->
        Math.toRadians((web.startAngleDeg + idx * angleStep).toDouble())
    }
    val spokeLengths = FloatArray(spokeCount) { idx ->
        val wave = 0.84f + 0.16f * sin(idx * 1.9 + web.phaseOffset * 12.0).toFloat()
        maxRadius * wave
    }

    val spokeStroke = 1.35.dp.toPx()
    val ringStroke = 1.05.dp.toPx()
    val spurStroke = 0.85.dp.toPx()

    // 1. Radial crystal spokes + fine crystalline side spurs
    for (i in 0 until spokeCount) {
        val rad = spokeAnglesRad[i]
        val len = spokeLengths[i]
        val endX = origin.x + (cos(rad) * len).toFloat()
        val endY = origin.y + (sin(rad) * len).toFloat()
        val spokeShimmer = 0.84f + 0.16f * sin(shimmerTime * 1.6f + i * 0.8f)

        drawLine(
            color = baseColor.copy(alpha = (alpha * 0.82f * spokeShimmer).coerceIn(0f, 1f)),
            start = origin,
            end = Offset(endX, endY),
            strokeWidth = spokeStroke,
            cap = StrokeCap.Round
        )

        if (progress > 0.35f) {
            for (spurIdx in 1..2) {
                val frac = 0.38f + spurIdx * 0.24f
                val sx = origin.x + (cos(rad) * len * frac).toFloat()
                val sy = origin.y + (sin(rad) * len * frac).toFloat()
                val spurLen = len * 0.11f * ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                val leftRad = rad + Math.toRadians(34.0)
                val rightRad = rad - Math.toRadians(34.0)
                drawLine(
                    color = baseColor.copy(alpha = (alpha * 0.45f * spokeShimmer).coerceIn(0f, 1f)),
                    start = Offset(sx, sy),
                    end = Offset(
                        sx + (cos(leftRad) * spurLen).toFloat(),
                        sy + (sin(leftRad) * spurLen).toFloat()
                    ),
                    strokeWidth = spurStroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = baseColor.copy(alpha = (alpha * 0.45f * spokeShimmer).coerceIn(0f, 1f)),
                    start = Offset(sx, sy),
                    end = Offset(
                        sx + (cos(rightRad) * spurLen).toFloat(),
                        sy + (sin(rightRad) * spurLen).toFloat()
                    ),
                    strokeWidth = spurStroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // 2. Concentric curved spiderweb rings with outward traveling icy shimmer wave
    val webPath = Path()
    for (ring in 1..web.ringCount) {
        val ringFraction = ring.toFloat() / (web.ringCount + 0.25f)
        val ringReveal = ((progress - ringFraction * 0.42f) / 0.58f).coerceIn(0f, 1f)
        if (ringReveal <= 0.02f) continue

        webPath.reset()
        for (i in 0 until spokeCount - 1) {
            val r1 = spokeLengths[i] * ringFraction
            val r2 = spokeLengths[i + 1] * ringFraction
            val a1 = spokeAnglesRad[i]
            val a2 = spokeAnglesRad[i + 1]
            val p1 = Offset(origin.x + (cos(a1) * r1).toFloat(), origin.y + (sin(a1) * r1).toFloat())
            val p2 = Offset(origin.x + (cos(a2) * r2).toFloat(), origin.y + (sin(a2) * r2).toFloat())

            val midAngle = (a1 + a2) * 0.5
            val midRadius = ((r1 + r2) * 0.5f) * 0.87f
            val ctrl = Offset(
                origin.x + (cos(midAngle) * midRadius).toFloat(),
                origin.y + (sin(midAngle) * midRadius).toFloat()
            )
            if (i == 0) webPath.moveTo(p1.x, p1.y)
            webPath.quadraticTo(ctrl.x, ctrl.y, p2.x, p2.y)
        }

        // Traveling icy light wave pulsing outward from ring 1 -> outer ring
        val waveBoost = 0.78f + 0.30f * (sin(shimmerTime * 2.2f - ring * 0.95f) * 0.5f + 0.5f)
        val ringFade = (1f - ringFraction * 0.20f) * ringReveal
        drawPath(
            path = webPath,
            color = baseColor.copy(alpha = (alpha * 0.72f * ringFade * waveBoost).coerceIn(0f, 1f)),
            style = Stroke(width = ringStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Crisp 6-pointed crystalline star snowflake matching CapLensa's falling spinning crystals.
 */
private fun DrawScope.drawStarSnowflake(
    center: Offset,
    radiusPx: Float,
    rotationDeg: Float,
    color: Color,
    strokeWidthPx: Float
) {
    for (axis in 0 until 3) {
        val rad = Math.toRadians((rotationDeg + axis * 60f).toDouble())
        val dx = (cos(rad) * radiusPx).toFloat()
        val dy = (sin(rad) * radiusPx).toFloat()
        drawLine(
            color = color,
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = strokeWidthPx,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Custom vector snowflake emblem drawn inside the center circular badge (rotates smoothly).
 */
@Composable
private fun SnowflakeEmblemIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.44f
        val stroke = (size.minDimension * 0.085f).coerceAtLeast(1.8f)

        for (i in 0 until 6) {
            val angle = Math.toRadians((i * 60.0) - 90.0)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            val end = Offset(cx + cosA * r, cy + sinA * r)
            drawLine(
                color = color,
                start = Offset(cx, cy),
                end = end,
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )

            val forkBase = Offset(cx + cosA * r * 0.62f, cy + sinA * r * 0.62f)
            val forkLen = r * 0.30f
            val leftAngle = angle + Math.toRadians(42.0)
            val rightAngle = angle - Math.toRadians(42.0)
            drawLine(
                color = color,
                start = forkBase,
                end = Offset(
                    forkBase.x + cos(leftAngle).toFloat() * forkLen,
                    forkBase.y + sin(leftAngle).toFloat() * forkLen
                ),
                strokeWidth = stroke * 0.85f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = forkBase,
                end = Offset(
                    forkBase.x + cos(rightAngle).toFloat() * forkLen,
                    forkBase.y + sin(rightAngle).toFloat() * forkLen
                ),
                strokeWidth = stroke * 0.85f,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Custom glowing icy water droplet icon used in the top-left MODE BEKU pill & bottom Cairkan button.
 */
@Composable
private fun FrostDropletIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            cubicTo(w * 0.72f, h * 0.38f, w * 0.88f, h * 0.56f, w * 0.88f, h * 0.68f)
            cubicTo(w * 0.88f, h * 0.88f, w * 0.71f, h * 0.96f, w * 0.50f, h * 0.96f)
            cubicTo(w * 0.29f, h * 0.96f, w * 0.12f, h * 0.88f, w * 0.12f, h * 0.68f)
            cubicTo(w * 0.12f, h * 0.56f, w * 0.28f, h * 0.38f, w * 0.50f, h * 0.08f)
            close()
        }
        drawPath(path = path, color = color)
        drawCircle(
            color = Color.White.copy(alpha = 0.55f),
            radius = w * 0.11f,
            center = Offset(w * 0.39f, h * 0.64f)
        )
    }
}
