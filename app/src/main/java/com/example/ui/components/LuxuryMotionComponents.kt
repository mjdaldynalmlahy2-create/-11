package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.SoundEvent
import com.example.core.common.MoneyUtils
import com.example.ui.icons.AppIcons
import com.example.ui.theme.AppThemes
import com.example.ui.theme.LocalFamilyColors
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.MotionTokens
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Immediate <=100ms tactile press scale (0.96f) per Section 17.1 & 17.4.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    if (!enabled || reduceMotion) return@composed this

    val source = interactionSource ?: remember { MutableInteractionSource() }
    var isPressed by remember(source) { mutableStateOf(false) }

    LaunchedEffect(source) {
        source.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> isPressed = true
                is PressInteraction.Release, is PressInteraction.Cancel -> isPressed = false
            }
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = tween(
            durationMillis = MotionTokens.InstantMs,
            easing = MotionTokens.StandardEasing
        ),
        label = "pressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * One-time staggered reveal (fade + 12dp upward slide) capped at 8 items (Section 17.2 & 17.4).
 */
fun Modifier.staggeredReveal(
    index: Int,
    revealKey: Any = Unit
): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    var played by rememberSaveable(revealKey, index) { mutableStateOf(false) }
    if (reduceMotion || played) return@composed this

    val alphaAnim = remember { Animatable(0f) }
    val offsetAnim = remember { Animatable(12f) }

    LaunchedEffect(revealKey, index) {
        if (!played) {
            val delayMs = MotionTokens.staggerDelayMs(index)
            if (delayMs > 0) delay(delayMs.toLong())
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(MotionTokens.NormalMs, easing = MotionTokens.LuxuryEasing)
            )
            played = true
        }
    }

    LaunchedEffect(revealKey, index) {
        if (!played) {
            val delayMs = MotionTokens.staggerDelayMs(index)
            if (delayMs > 0) delay(delayMs.toLong())
            offsetAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(MotionTokens.NormalMs, easing = MotionTokens.LuxuryEasing)
            )
        }
    }

    this.graphicsLayer {
        alpha = alphaAnim.value
        translationY = offsetAnim.value * density
    }
}

/**
 * Horizontal error shake (+/-6dp twice) per Section 17.4.
 */
fun Modifier.shakeOnError(errorCount: Int): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    if (reduceMotion || errorCount <= 0) return@composed this

    val offsetDp = remember { Animatable(0f) }
    LaunchedEffect(errorCount) {
        val sequence = listOf(-6f, 6f, -6f, 6f, 0f)
        for (target in sequence) {
            offsetDp.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 55, easing = MotionTokens.StandardEasing)
            )
        }
    }
    this.offset { IntOffset((offsetDp.value * density).roundToInt(), 0) }
}

/**
 * Subtle gold/white diagonal shine sweep across hero total card every ~8 seconds (Section 17.5).
 */
fun Modifier.luxuryShineSweep(enabled: Boolean = true): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    if (!enabled || reduceMotion) return@composed this

    val infinite = rememberInfiniteTransition(label = "heroShine")
    val progress by infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = MotionTokens.ShineCycleMs,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "shineProgress"
    )

    // Active sweep window covers the first 1.2s of the 8s cycle (~15%)
    this.drawWithContent {
        drawContent()
        val normalized = (progress + 0.35f) / 1.8f
        if (normalized in 0f..0.22f) {
            val sweepFrac = (normalized / 0.22f)
            val startX = -size.width * 0.3f + (size.width * 1.6f) * sweepFrac
            val bandW = size.width * 0.26f
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    start = Offset(startX, 0f),
                    end = Offset(startX + bandW, size.height)
                )
            )
        }
    }
}

/**
 * Living Mesh Gradient container using active theme's 3 colors with AA contrast scrim (Section 17.5).
 */
@Composable
fun LivingMeshGradientBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val ext = LocalFamilyColors.current
    val reduceMotion = LocalReduceMotion.current
    val spec = ext.themeSpec

    val phase = if (reduceMotion) {
        0.25f
    } else {
        val infinite = rememberInfiniteTransition(label = "meshGradient")
        val anim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(MotionTokens.MeshCycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "meshPhase"
        )
        anim
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(ext.primaryGradient)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.22f),
                shape = shape
            )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx1 = size.width * (0.22f + 0.18f * cos(phase))
            val cy1 = size.height * (0.28f + 0.20f * sin(phase))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(spec.accent.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(cx1, cy1),
                    radius = size.maxDimension * 0.72f
                ),
                radius = size.maxDimension * 0.72f,
                center = Offset(cx1, cy1)
            )

            val cx2 = size.width * (0.78f + 0.16f * sin(phase * 0.8f))
            val cy2 = size.height * (0.74f + 0.18f * cos(phase * 0.8f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(spec.secondary.copy(alpha = 0.60f), Color.Transparent),
                    center = Offset(cx2, cy2),
                    radius = size.maxDimension * 0.78f
                ),
                radius = size.maxDimension * 0.78f,
                center = Offset(cx2, cy2)
            )

            // Contrast guard overlay to guarantee WCAG AA readability for white text
            drawRect(color = Color.Black.copy(alpha = 0.14f))
        }
        content()
    }
}

/**
 * Vector Canvas Islamic 8-Point Star (Rub el Hizb) Watermark at 4.5% alpha, 120s rotation (Section 17.5).
 */
@Composable
fun IslamicGeometricWatermark(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    alpha: Float = 0.045f
) {
    val reduceMotion = LocalReduceMotion.current
    val angle = if (reduceMotion) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "islamicStar")
        val anim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(MotionTokens.GeometricCycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "starRotation"
        )
        anim
    }

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        val radius = minDim * 0.34f
        val strokeWidth = 1.5.dp.toPx()
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val drawColor = tint.copy(alpha = alpha.coerceIn(0.02f, 0.12f))

        val centers = listOf(
            Offset(size.width * 0.5f, size.height * 0.38f),
            Offset(size.width * 0.15f, size.height * 0.12f),
            Offset(size.width * 0.85f, size.height * 0.86f)
        )

        centers.forEachIndexed { idx, c ->
            val r = if (idx == 0) radius else radius * 0.52f
            val dir = if (idx % 2 == 0) angle else -angle
            rotate(degrees = dir, pivot = c) {
                val half = r * 0.7071f
                drawRect(
                    color = drawColor,
                    topLeft = Offset(c.x - half, c.y - half),
                    size = Size(half * 2f, half * 2f),
                    style = stroke
                )
                rotate(degrees = 45f, pivot = c) {
                    drawRect(
                        color = drawColor,
                        topLeft = Offset(c.x - half, c.y - half),
                        size = Size(half * 2f, half * 2f),
                        style = stroke
                    )
                }
                drawCircle(
                    color = drawColor,
                    radius = r * 0.38f,
                    center = c,
                    style = stroke
                )
            }
        }
    }
}

/**
 * Odometer Amount Display (800ms count-up on first appearance + per-character spring rolling) per Section 17.4.
 */
@Composable
fun OdometerAmountText(
    amountMinor: Long,
    useArabicDigits: Boolean,
    currencyLabel: String,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    var targetMajor by remember { mutableStateOf(0) }
    LaunchedEffect(amountMinor) {
        targetMajor = (amountMinor / 100L).toInt()
    }

    val animatedMajor by animateIntAsState(
        targetValue = targetMajor,
        animationSpec = if (reduceMotion) tween(1) else tween(
            durationMillis = MotionTokens.OdometerMs,
            easing = MotionTokens.LuxuryEasing
        ),
        label = "odometerCountUp"
    )

    val displayMajor = if (reduceMotion) (amountMinor / 100L).toInt() else animatedMajor
    val formatted = MoneyUtils.formatAmount(
        displayMajor * 100L,
        useArabicDigits = useArabicDigits,
        currencyLabel = currencyLabel
    )

    if (reduceMotion) {
        Text(
            text = formatted,
            style = style,
            color = color,
            fontWeight = fontWeight,
            modifier = modifier
        )
    } else {
        // Preserve LTR digit slot ordering while showing Arabic currency cleanly
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically
            ) {
                formatted.forEachIndexed { idx, ch ->
                    AnimatedContent(
                        targetState = ch,
                        transitionSpec = {
                            (slideInVertically(
                                animationSpec = tween(MotionTokens.FastMs, easing = MotionTokens.LuxuryEasing)
                            ) { h -> h / 2 } + fadeIn(tween(MotionTokens.FastMs)))
                                .togetherWith(
                                    slideOutVertically(
                                        animationSpec = tween(MotionTokens.exitDuration(MotionTokens.FastMs), easing = MotionTokens.AccelerateEasing)
                                    ) { h -> -h / 2 } + fadeOut(tween(MotionTokens.exitDuration(MotionTokens.FastMs)))
                                )
                        },
                        label = "digit_$idx"
                    ) { charState ->
                        Text(
                            text = charState.toString(),
                            style = style,
                            color = color,
                            fontWeight = fontWeight,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated Path-Trim Checkmark celebratory overlay (400ms) synced with EXPENSE_ADDED (Section 17.4).
 */
@Composable
fun SuccessCheckmarkOverlay(
    visible: Boolean,
    message: String = "تم الحفظ بنجاح",
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val trimAnim = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.75f) }

    LaunchedEffect(visible) {
        if (visible) {
            if (reduceMotion) {
                trimAnim.snapTo(1f)
                ringScale.snapTo(1f)
                delay(900L)
            } else {
                trimAnim.snapTo(0f)
                ringScale.snapTo(0.7f)
                ringScale.animateTo(1f, animationSpec = MotionTokens.playfulSpring())
                trimAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = MotionTokens.CheckmarkTrimMs,
                        easing = MotionTokens.LuxuryEasing
                    )
                )
                delay(750L)
            }
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(MotionTokens.FastMs)) + scaleIn(
            initialScale = 0.88f,
            animationSpec = MotionTokens.softSpring()
        ),
        exit = fadeOut(tween(MotionTokens.exitDuration(MotionTokens.NormalMs))),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 10.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .border(1.5.dp, AppThemes.SafeGreen.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .testTag("success_checkmark_overlay")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer {
                            scaleX = ringScale.value
                            scaleY = ringScale.value
                        }
                        .clip(CircleShape)
                        .background(AppThemes.SafeGreen.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(34.dp)) {
                        val fullPath = Path().apply {
                            moveTo(size.width * 0.18f, size.height * 0.54f)
                            lineTo(size.width * 0.42f, size.height * 0.78f)
                            lineTo(size.width * 0.84f, size.height * 0.24f)
                        }
                        val measure = PathMeasure().apply { setPath(fullPath, false) }
                        val trimmed = Path()
                        measure.getSegment(0f, measure.length * trimAnim.value, trimmed, true)
                        drawPath(
                            path = trimmed,
                            color = AppThemes.SafeGreen,
                            style = Stroke(
                                width = 4.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * Angled 20-degree shimmer skeleton placeholder (1400ms cycle) per Section 17.4.
 */
@Composable
fun LuxuryShimmerBox(
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
    shape: Shape = RoundedCornerShape(16.dp)
) {
    val reduceMotion = LocalReduceMotion.current
    val baseColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val highlightColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)

    if (reduceMotion) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(baseColor)
        )
    } else {
        val infinite = rememberInfiniteTransition(label = "shimmer")
        val offsetFrac by infinite.animateFloat(
            initialValue = -0.5f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(MotionTokens.ShimmerCycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmerFrac"
        )
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .drawWithContent {
                    val x = size.width * offsetFrac
                    val w = size.width * 0.45f
                    // ~20-degree tilt via vertical offset
                    val dy = w * 0.36f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(baseColor, highlightColor, baseColor),
                            start = Offset(x, 0f),
                            end = Offset(x + w, dy)
                        )
                    )
                }
        )
    }
}

/**
 * Dialog entry wrapper: 0.92 -> 1.0 scale + fade (FastMs) per Section 17.3.
 */
@Composable
fun LuxuryDialogContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) {
        visible = true
    }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = if (reduceMotion) tween(1) else tween(
            durationMillis = MotionTokens.FastMs,
            easing = MotionTokens.LuxuryEasing
        ),
        label = "dialogScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reduceMotion) tween(1) else tween(
            durationMillis = MotionTokens.FastMs,
            easing = MotionTokens.LuxuryEasing
        ),
        label = "dialogAlpha"
    )

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
    ) {
        content()
    }
}

/**
 * Tactile spring-scale interactive wrapper with synchronized haptic + maqam sound feedback.
 */
fun Modifier.tactileCardInteractive(
    soundEvent: SoundEvent? = SoundEvent.TAP,
    hapticEnabled: Boolean = true,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    onClick: () -> Unit
): Modifier = composed {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    this
        .pressScale(interactionSource = interactionSource, enabled = enabled, pressedScale = pressedScale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled
        ) {
            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            soundEvent?.let { sound?.play(it) }
            onClick()
        }
}

/**
 * Animated gradient progress fill bar with spring/luxury easing.
 */
@Composable
fun AnimatedProgressFillBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    secondaryColor: Color = color.copy(alpha = 0.72f),
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    height: Dp = 8.dp
) {
    val reduceMotion = LocalReduceMotion.current
    val clamped = fraction.coerceIn(0f, 1f)
    val animatedFrac by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reduceMotion) tween(1) else tween(
            durationMillis = MotionTokens.SlowMs,
            easing = MotionTokens.LuxuryEasing
        ),
        label = "progressFillFrac"
    )
    val shape = RoundedCornerShape(height / 2)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor)
    ) {
        if (animatedFrac > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFrac.coerceAtLeast(0.02f))
                    .height(height)
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(color, secondaryColor)))
            )
        }
    }
}

/**
 * Collapsible luxury accordion panel with rotating chevron, sound feedback, and crisp M3 surface.
 */
@Composable
fun LuxuryExpandableSection(
    expanded: Boolean,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badgeText: String? = null,
    icon: ImageVector? = null,
    headerTestTag: String? = null,
    contentTestTag: String? = null,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) tween(1) else tween(MotionTokens.FastMs, easing = MotionTokens.LuxuryEasing),
        label = "expandChevron"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (expanded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (headerTestTag != null) Modifier.testTag(headerTestTag) else Modifier)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sound?.play(if (expanded) SoundEvent.TOGGLE_OFF else SoundEvent.TOGGLE_ON)
                        onToggle()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (icon != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Icon(
                    imageVector = AppIcons.ExpandMore,
                    contentDescription = if (expanded) "طي القسم" else "توسيع القسم",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (reduceMotion) fadeIn(tween(1)) else expandVertically(tween(MotionTokens.NormalMs, easing = MotionTokens.LuxuryEasing)) + fadeIn(tween(MotionTokens.FastMs)),
                exit = if (reduceMotion) fadeOut(tween(1)) else shrinkVertically(tween(MotionTokens.exitDuration(MotionTokens.NormalMs), easing = MotionTokens.AccelerateEasing)) + fadeOut(tween(MotionTokens.FastMs))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (contentTestTag != null) Modifier.testTag(contentTestTag) else Modifier)
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}
