package com.falcon.notch.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.falcon.notch.data.AppThemeMode

/**
 * Monochrome Editorial Studio Palette matching 3-Finger Shot:
 * - Zero cards anywhere — flat, crisp rows separated by subtle hairlines.
 * - Dark Mode: Pure Black (#000000) background + Off-White (#E8E5DE) borders + transparent buttons.
 * - Light Mode: Pure White (#FFFFFF) background + Black (#111111) borders + transparent buttons.
 * - Distinct blue section headers (#60A5FA dark / #1D4ED8 light).
 * - ZERO green anywhere in the app.
 */
@Immutable
data class FalconPalette(
    val isDark: Boolean,
    val bg: Color,
    val border: Color,
    val borderSubtle: Color,
    val divider: Color,
    val cardSurfaceSolid: Color,
    val subtleFill: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textReadyMuted: Color,
    val sectionLabel: Color,
    val accent: Color,
    val navBarBg: Color,
    val pausedFillRed: Color,
    val pausedStrokeRed: Color,
    val pausedTextRed: Color,
    val switchOnTrack: Color,
    val switchThumbOn: Color,
    val switchThumbOff: Color,
    val success: Color,
    val warning: Color,
    val danger: Color
)

private val DarkFalconPalette = FalconPalette(
    isDark = true,
    bg = Color(0xFF000000),
    border = Color(0xFFE8E5DE),           // Crisp Off-White borders
    borderSubtle = Color(0xFF4A4843),     // Subtle secondary outline
    divider = Color(0xFF1F1E1C),          // Clean flat row hairline
    cardSurfaceSolid = Color(0xFF000000),
    subtleFill = Color(0x14E8E5DE),
    textPrimary = Color(0xFFF5F3EE),      // Crisp Off-White text
    textSecondary = Color(0xFF9A9892),    // Balanced secondary text
    textReadyMuted = Color(0xFFB5B2AA),   // Calm monochrome ready text (ZERO green!)
    sectionLabel = Color(0xFF60A5FA),     // Distinct Electric Blue section headers
    accent = Color(0xFF60A5FA),           // Electric Blue accent (ZERO green!)
    navBarBg = Color(0xFF000000),
    pausedFillRed = Color(0x40EF4444),    // Translucent red when paused
    pausedStrokeRed = Color(0xFFEF4444),
    pausedTextRed = Color(0xFFFCA5A5),
    switchOnTrack = Color(0xFFE8E5DE),
    switchThumbOn = Color(0xFF000000),
    switchThumbOff = Color(0xFFE8E5DE),
    success = Color(0xFF60A5FA),          // Electric Blue (ZERO green!)
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444)
)

private val LightFalconPalette = FalconPalette(
    isDark = false,
    bg = Color(0xFFFFFFFF),
    border = Color(0xFF111111),           // Crisp Black borders
    borderSubtle = Color(0xFFB8B8B8),     // Subtle secondary outline
    divider = Color(0xFFE6E6E6),          // Clean flat row hairline
    cardSurfaceSolid = Color(0xFFFFFFFF),
    subtleFill = Color(0x0D111111),
    textPrimary = Color(0xFF0A0A0A),      // Crisp Black text
    textSecondary = Color(0xFF5C5C5C),    // Balanced secondary text
    textReadyMuted = Color(0xFF555555),   // Calm monochrome ready text (ZERO green!)
    sectionLabel = Color(0xFF1D4ED8),     // Distinct Royal Cobalt section headers
    accent = Color(0xFF1D4ED8),           // Royal Cobalt accent (ZERO green!)
    navBarBg = Color(0xFFFFFFFF),
    pausedFillRed = Color(0x2EDC2626),    // Translucent red when paused
    pausedStrokeRed = Color(0xFFDC2626),
    pausedTextRed = Color(0xFFB91C1C),
    switchOnTrack = Color(0xFF111111),
    switchThumbOn = Color(0xFFFFFFFF),
    switchThumbOff = Color(0xFF111111),
    success = Color(0xFF1D4ED8),          // Royal Cobalt (ZERO green!)
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626)
)

val FalconTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Bold
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.5.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Bold
    ),
    labelMedium = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelSmall = TextStyle(
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium
    )
)

val LocalFalconPalette = staticCompositionLocalOf { DarkFalconPalette }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun rememberEditorialBuzz(): () -> Unit {
    val view = LocalView.current
    val enabled by rememberUpdatedState(LocalHapticsEnabled.current)
    return remember(view) {
        {
            if (enabled) {
                val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    HapticFeedbackConstants.TEXT_HANDLE_MOVE
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
                view.performHapticFeedback(flag)
            }
        }
    }
}

/**
 * Clean flat monochrome press highlight — completely eliminates Android 12–16's noisy
 * colored sparkle-dot ripple shader while keeping crisp tactile visual feedback on tap!
 */
private data class EditorialPressIndication(private val pressColor: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        EditorialPressNode(interactionSource, pressColor)

    private class EditorialPressNode(
        private val interactionSource: InteractionSource,
        private val pressColor: Color
    ) : Modifier.Node(), DrawModifierNode {
        private var isPressed = false

        override fun onAttach() {
            coroutineScope.launch {
                interactionSource.interactions.collect { interaction ->
                    val next = when (interaction) {
                        is PressInteraction.Press -> true
                        is PressInteraction.Release, is PressInteraction.Cancel -> false
                        else -> isPressed
                    }
                    if (next != isPressed) {
                        isPressed = next
                        invalidateDraw()
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (isPressed) {
                drawRect(color = pressColor, size = size)
            }
        }
    }
}

@Composable
fun FalconTheme(
    themeMode: AppThemeMode,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDark) DarkFalconPalette else LightFalconPalette
    val pressIndication = remember(useDark) {
        EditorialPressIndication(
            if (useDark) Color(0x1AE8E5DE) else Color(0x12111111)
        )
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.border,
            secondary = palette.accent,
            background = palette.bg,
            surface = palette.bg,
            surfaceVariant = palette.bg,
            onPrimary = Color.Black,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderSubtle
        )
    } else {
        lightColorScheme(
            primary = palette.border,
            secondary = palette.accent,
            background = palette.bg,
            surface = palette.bg,
            surfaceVariant = palette.bg,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderSubtle
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.setBackgroundDrawable(ColorDrawable(palette.bg.toArgb()))
                val ctrl = WindowCompat.getInsetsController(window, view)
                ctrl.isAppearanceLightStatusBars = !useDark
                ctrl.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(
        LocalFalconPalette provides palette,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalIndication provides pressIndication
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FalconTypography,
            content = content
        )
    }
}

/**
 * Pure flat monochrome canvas (#000000 Dark / #FFFFFF Light) — zero gradients, zero orbs.
 */
@Composable
fun FalconAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalFalconPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.bg),
        content = content
    )
}

/**
 * Distinct colored editorial section header with a crisp vertical accent bar + hairline underline,
 * matching 3-Finger Shot's exact visual hierarchy.
 */
@Composable
fun EditorialSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    val p = LocalFalconPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(p.sectionLabel)
            )
            Text(
                text = title.uppercase(),
                color = p.sectionLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 1.dp, color = p.borderSubtle)
    }
}

@Composable
fun EditorialRowDivider(modifier: Modifier = Modifier) {
    val p = LocalFalconPalette.current
    HorizontalDivider(modifier = modifier, thickness = 1.dp, color = p.divider)
}

/**
 * Framed monochrome icon container (38dp square, 10dp corners, transparent interior, crisp outline).
 */
@Composable
fun EditorialIconBox(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    tintOverride: Color? = null
) {
    val p = LocalFalconPalette.current
    val tint = tintOverride ?: if (dimmed) p.textSecondary else p.textPrimary
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Transparent)
            .border(1.dp, p.borderSubtle, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Outlined pill button with 100% transparent interior, crisp border, and subtle haptic tick.
 */
@Composable
fun EditorialOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    muted: Boolean = false,
    warning: Boolean = false,
    danger: Boolean = false,
    fullWidth: Boolean = false
) {
    val p = LocalFalconPalette.current
    val buzz = rememberEditorialBuzz()
    val strokeColor = when {
        danger -> p.danger
        warning -> p.warning
        muted -> p.borderSubtle
        else -> p.border
    }
    val textColor = when {
        danger -> p.danger
        warning -> p.warning
        muted -> p.textReadyMuted
        else -> p.textPrimary
    }

    Box(
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier.widthIn(min = 78.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Transparent)
            .border(width = if (muted) 1.dp else 1.2.dp, color = strokeColor, shape = RoundedCornerShape(999.dp))
            .clickable {
                buzz()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(15.dp))
            }
            Text(
                text = text,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = if (muted) FontWeight.Medium else FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Monochrome capsule switch matching 3-Finger Shot's PremiumSwitchView:
 * - ON: solid off-white (Dark) / black (Light) track with contrasting thumb.
 * - OFF: transparent track with subtle crisp outline and monochrome thumb.
 */
@Composable
fun EditorialSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalFalconPalette.current
    val buzz = rememberEditorialBuzz()
    val switchSpec = remember { tween<Color>(85, easing = FastOutSlowInEasing) }
    val trackColor by animateColorAsState(
        targetValue = if (checked) p.switchOnTrack else Color.Transparent,
        animationSpec = switchSpec,
        label = "switchTrack"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) p.switchThumbOn else p.switchThumbOff,
        animationSpec = switchSpec,
        label = "switchThumb"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) p.switchOnTrack else p.borderSubtle,
        animationSpec = switchSpec,
        label = "switchBorder"
    )
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(85, easing = FastOutSlowInEasing),
        label = "switchOffset"
    )
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(
        modifier = modifier
            .size(width = 48.dp, height = 40.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = { next ->
                    buzz()
                    onCheckedChange(next)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 46.dp, height = 26.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(1.4.dp, borderColor, CircleShape)
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val travelPx = 20.dp.toPx() * thumbProgress
                        translationX = if (isRtl) -travelPx else travelPx
                    }
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

/**
 * Clean always-LTR monochrome editorial slider:
 * - Dragging right ALWAYS increases / moves right even in Arabic UI!
 * - Sleek circular thumb + clean pill track (zero Material3 vertical stick or stray end dots).
 */
@Composable
fun EditorialSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0
) {
    val p = LocalFalconPalette.current
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = ((clamped - valueRange.start) / span).coerceIn(0f, 1f)

    fun mapXToValue(x: Float, widthPx: Float, thumbR: Float): Float {
        val usable = (widthPx - thumbR * 2f).coerceAtLeast(1f)
        val rawFrac = ((x - thumbR) / usable).coerceIn(0f, 1f)
        val rawVal = valueRange.start + rawFrac * span
        return if (steps > 0) {
            val stepCount = steps + 1
            val snappedIndex = (rawFrac * stepCount).roundToInt().coerceIn(0, stepCount)
            valueRange.start + (snappedIndex.toFloat() / stepCount.toFloat()) * span
        } else {
            rawVal
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(40.dp)
                // Use horizontal-only drag + tap so vertical LazyColumn scrolling is NEVER hijacked!
                .pointerInput(valueRange, steps) {
                    val thumbR = 10.dp.toPx()
                    detectTapGestures { offset ->
                        latestOnValueChange(mapXToValue(offset.x, size.width.toFloat(), thumbR))
                    }
                }
                .pointerInput(valueRange, steps) {
                    val thumbR = 10.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            latestOnValueChange(mapXToValue(startOffset.x, size.width.toFloat(), thumbR))
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            latestOnValueChange(mapXToValue(change.position.x, size.width.toFloat(), thumbR))
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val thumbR = 9.dp.toPx()
                val trackH = 4.dp.toPx()
                val cy = size.height * 0.5f
                val trackStart = thumbR
                val trackEnd = (size.width - thumbR).coerceAtLeast(trackStart + 1f)
                val trackW = trackEnd - trackStart
                val activeEnd = trackStart + trackW * fraction

                // Inactive track
                drawRoundRect(
                    color = p.borderSubtle.copy(alpha = 0.55f),
                    topLeft = Offset(trackStart, cy - trackH * 0.5f),
                    size = Size(trackW, trackH),
                    cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                )
                // Active track
                if (activeEnd > trackStart) {
                    drawRoundRect(
                        color = p.border,
                        topLeft = Offset(trackStart, cy - trackH * 0.5f),
                        size = Size(activeEnd - trackStart, trackH),
                        cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                    )
                }
                // Crisp circular thumb
                drawCircle(
                    color = p.bg,
                    radius = thumbR,
                    center = Offset(activeEnd, cy)
                )
                drawCircle(
                    color = p.border,
                    radius = thumbR,
                    center = Offset(activeEnd, cy),
                    style = Stroke(width = 2.2.dp.toPx())
                )
                drawCircle(
                    color = p.border,
                    radius = 3.2.dp.toPx(),
                    center = Offset(activeEnd, cy)
                )
            }
        }
    }
}

/**
 * Solid pure-black / pure-white framed container strictly for modal Dialogs (never used as inline cards).
 */
@Composable
fun EditorialDialogSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalFalconPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.cardSurfaceSolid)
            .border(1.2.dp, p.border, shape),
        content = content
    )
}
