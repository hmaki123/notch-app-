package com.falcon.notch.overlay

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.falcon.notch.data.AlertIconStyle
import com.falcon.notch.data.CameraPosition
import com.falcon.notch.data.ExpandedCardStyle
import com.falcon.notch.data.GlassStyle
import com.falcon.notch.data.IconFrameStyle
import com.falcon.notch.data.IdleIndicatorStyle
import com.falcon.notch.data.MusicIconStyle
import com.falcon.notch.data.MusicWaveStyle
import kotlin.math.PI
import kotlin.math.sin

private val sharedOverlayBitmapCache = LruCache<Bitmap, ImageBitmap>(48)

/** Shared GPU-warm Bitmap -> ImageBitmap cache across both Compact Pill and Expanded Card. */
@Composable
fun rememberNotchImageBitmap(bmp: Bitmap): ImageBitmap {
    return remember(bmp) {
        sharedOverlayBitmapCache.get(bmp) ?: bmp.asImageBitmap().also {
            sharedOverlayBitmapCache.put(bmp, it)
        }
    }
}

private val DarkGlassTextShadow = Shadow(
    color = Color(0xC8000000),
    offset = Offset(0f, 1f),
    blurRadius = 3.6f
)

private val LightGlassTextShadow = Shadow(
    color = Color(0x99FFFFFF),
    offset = Offset(0f, 0.5f),
    blurRadius = 2.4f
)

/**
 * Tiny 96x96 procedural satin frosted-glass micro-grain tiled on GPU (36KB RAM, 0ms per-frame cost).
 * Gives translucent glass the tactile matte frosted-glass texture instead of flat tinted cellophane.
 */
private val FrostedGlassGrainBrush: ShaderBrush by lazy {
    val size = 96
    val pixels = IntArray(size * size)
    var seed = 0x5EED1234
    for (i in pixels.indices) {
        // Fast deterministic xorshift32 PRNG — smooth uniform fine satin frost grain
        seed = seed xor (seed shl 13)
        seed = seed xor (seed ushr 17)
        seed = seed xor (seed shl 5)
        val v = seed and 0xFF
        val isBrightSpeck = (seed and 0x100) != 0
        val alpha = if (v > 136) ((v - 136) * 20) / 119 else 0
        val rgb = if (isBrightSpeck) 0x00FFFFFF else 0x00CBD5E1
        pixels[i] = (alpha shl 24) or rgb
    }
    val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/** Crisp optical text shadow so text over translucent glass pops over BOTH bright & dark apps. */
fun glassTextShadowFor(textColor: Color): Shadow =
    if (textColor.luminance() > 0.42f) DarkGlassTextShadow else LightGlassTextShadow

/** Returns crisp high-contrast foreground color for ANY user-chosen notch color! */
fun notchForegroundColor(baseColorArgb: Long): Color {
    val c = Color(baseColorArgb)
    return if (c.luminance() > 0.52f) Color(0xFF070B14) else Color.White
}

/** Adaptive primary text/icon color for the expanded card background. */
fun cardForegroundColor(baseColorArgb: Long): Color {
    val c = Color(baseColorArgb)
    return if (c.luminance() > 0.52f) Color(0xFF070B14) else Color.White
}

/** Adaptive muted secondary text color tuned for high legibility over translucent frosted glass. */
fun cardMutedForegroundColor(baseColorArgb: Long): Color {
    val c = Color(baseColorArgb)
    return if (c.luminance() > 0.52f) Color(0xFF334155) else Color(0xFFE2E8F0)
}

/** Returns crisp high-contrast icon/text tint on top of any accent button background. */
fun contrastContentColor(background: Color): Color {
    return if (background.luminance() > 0.48f) Color(0xFF060B16) else Color.White
}

private class MorphBrushCache {
    var left = Float.NaN
    var top = Float.NaN
    var width = Float.NaN
    var height = Float.NaN
    var innerBevelGlow = Float.NaN
    var bodyStopsRef: Array<Pair<Float, Color>>? = null
    var sheenStopsRef: Array<Pair<Float, Color>>? = null
    var borderColorsRef: List<Color>? = null
    var bodyBrush: Brush? = null
    var sheenBrush: Brush? = null
    var borderBrush: Brush? = null
    var innerBevelBrush: Brush? = null
}

/**
 * Static Frosted Satin Liquid Glass pill/card container (used for Home Hero preview and Split bubble).
 */
@Composable
fun LiquidGlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    accentColor: Color = Color(0xFF38BDF8),
    glassStyle: GlassStyle = GlassStyle.DYNAMIC_AUTO,
    cardStyle: ExpandedCardStyle? = null,
    customNotchColorArgb: Long = 0xFF151B28L,
    customRimColorArgb: Long = 0L,
    glassOpacity: Float = 0.65f,
    rimGlowIntensity: Float = 0.82f,
    elevation: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val targetRimAccent = if (customRimColorArgb != 0L) Color(customRimColorArgb) else accentColor
    val animatedAccent by animateColorAsState(
        targetValue = targetRimAccent,
        animationSpec = tween(durationMillis = 100),
        label = "accentAnim"
    )

    val baseUserColor = remember(customNotchColorArgb) {
        Color(customNotchColorArgb)
    }
    val clampedAlpha = glassOpacity.coerceIn(0.05f, 1.0f)
    val glow = rimGlowIntensity.coerceIn(0.0f, 1.0f)
    val isFlatOpaque = (cardStyle == ExpandedCardStyle.EDITORIAL_MONO || cardStyle == ExpandedCardStyle.MINIMAL_FLAT) && clampedAlpha >= 0.96f
    val grainAlpha = (clampedAlpha / 0.55f).coerceIn(0.18f, 1.0f) * 0.88f

    val glassFillBrush = remember(baseUserColor, glassStyle, cardStyle, clampedAlpha) {
        val (topTint, midCore, bottomCore) = computeGlassStops(baseUserColor, glassStyle, clampedAlpha, cardStyle)
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to topTint,
                0.45f to midCore,
                1.0f to bottomCore
            )
        )
    }

    val specularSheenBrush = remember(glassStyle, cardStyle, glow, animatedAccent, baseUserColor) {
        computeSpecularBrush(glassStyle, glow, animatedAccent, baseUserColor, cardStyle)
    }

    val borderBrush = remember(glassStyle, cardStyle, glow, animatedAccent, customRimColorArgb) {
        computeBorderBrush(glassStyle, glow, animatedAccent, customRimColorArgb, cardStyle)
    }

    val strokeWidth = when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> 1.15.dp
        ExpandedCardStyle.MINIMAL_FLAT -> 0.85.dp
        ExpandedCardStyle.NEON_STUDIO -> 1.4.dp
        else -> 1.15.dp
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(glassFillBrush)
            .then(
                if (!isFlatOpaque) {
                    Modifier
                        .background(specularSheenBrush)
                        .background(FrostedGlassGrainBrush, shape = shape, alpha = grainAlpha)
                } else {
                    Modifier
                }
            )
            .then(
                if (glow > 0.01f) {
                    Modifier.border(width = strokeWidth, brush = borderBrush, shape = shape)
                } else {
                    Modifier
                }
            ),
        content = content
    )
}

/**
 * 120fps Pure-GPU True Undistorted Silky Frosted Satin Glass Morph Container:
 * - Morphs width, height, and corner radius cleanly on GPU with ZERO border squashing and ZERO recomposition!
 * - Uses direct hardware drawRoundRect + tiled satin micro-grain + steady-state Brush caching (0 allocations/frame when open)!
 * - Anchors emergence/retraction horizontally to RIGHT, CENTER, or LEFT camera position!
 */
@Composable
fun LiquidMorphContainer(
    progressProvider: () -> Float,
    shimmerProvider: () -> Float,
    startWidthDp: Dp,
    startHeightDp: Dp,
    startCornerDp: Dp,
    endCornerDp: Dp,
    anchorTop: Boolean,
    cameraPosition: CameraPosition = CameraPosition.RIGHT,
    cameraGapWidthDp: Dp = 34.dp,
    startOffsetXDp: Dp = 0.dp,
    accentColor: Color = Color(0xFF38BDF8),
    glassStyle: GlassStyle = GlassStyle.DYNAMIC_AUTO,
    cardStyle: ExpandedCardStyle? = null,
    customNotchColorArgb: Long = 0xFF151B28L,
    customRimColorArgb: Long = 0L,
    glassOpacity: Float = 0.65f,
    rimGlowIntensity: Float = 0.82f,
    fadeShellAtZero: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val targetRimAccent = if (customRimColorArgb != 0L) Color(customRimColorArgb) else accentColor
    val animatedAccent by animateColorAsState(
        targetValue = targetRimAccent,
        animationSpec = tween(durationMillis = 100),
        label = "morphAccent"
    )
    val baseUserColor = remember(customNotchColorArgb) {
        Color(customNotchColorArgb)
    }
    val clampedAlpha = glassOpacity.coerceIn(0.05f, 1.0f)
    val glow = rimGlowIntensity.coerceIn(0.0f, 1.0f)

    val (topTint, midCore, bottomCore) = remember(baseUserColor, glassStyle, cardStyle, clampedAlpha) {
        computeGlassStops(baseUserColor, glassStyle, clampedAlpha, cardStyle)
    }
    val borderColors = remember(glassStyle, cardStyle, glow, animatedAccent, customRimColorArgb) {
        computeBorderColors(glassStyle, glow, animatedAccent, customRimColorArgb, cardStyle)
    }
    val isLightBase = remember(baseUserColor) { baseUserColor.luminance() > 0.55f }
    val isFlatOpaque = (cardStyle == ExpandedCardStyle.EDITORIAL_MONO || cardStyle == ExpandedCardStyle.MINIMAL_FLAT) && clampedAlpha >= 0.96f
    val topSheenAlpha = remember(glassStyle, cardStyle, isLightBase, isFlatOpaque) {
        when {
            isFlatOpaque -> 0f
            cardStyle == ExpandedCardStyle.MINIMAL_FLAT -> 0.08f
            cardStyle == ExpandedCardStyle.EDITORIAL_MONO -> 0.12f
            glassStyle == GlassStyle.CRYSTAL_FROST -> 0.30f
            glassStyle == GlassStyle.OBSIDIAN_DARK -> if (isLightBase) 0.26f else 0.19f
            else -> if (isLightBase) 0.28f else 0.20f
        }
    }
    val bottomSheenBase = remember(glassStyle, cardStyle, glow, animatedAccent, isFlatOpaque) {
        when {
            isFlatOpaque -> Color.Transparent
            cardStyle == ExpandedCardStyle.MINIMAL_FLAT -> Color.White.copy(alpha = 0.03f * glow)
            cardStyle == ExpandedCardStyle.EDITORIAL_MONO -> Color.White.copy(alpha = 0.05f * glow)
            glassStyle == GlassStyle.OBSIDIAN_DARK -> Color(0xFFE2E8F0).copy(alpha = 0.095f * glow)
            glassStyle == GlassStyle.CRYSTAL_FROST -> Color(0xFFBAE6FD).copy(alpha = 0.18f * glow)
            glassStyle == GlassStyle.AURORA_NEON -> Color(0xFFA855F7).copy(alpha = 0.20f * glow)
            animatedAccent == Color.White -> Color(0xFFE2E8F0).copy(alpha = 0.095f * glow)
            else -> animatedAccent.copy(alpha = 0.11f * glow)
        }
    }
    val steadyBodyStops = remember(topTint, midCore, bottomCore) {
        arrayOf(0.0f to topTint, 0.45f to midCore, 1.0f to bottomCore)
    }
    val steadySheenStops = remember(topSheenAlpha, glow, bottomSheenBase) {
        val g = glow.coerceAtLeast(0.35f)
        val upperMidAlpha = if (topSheenAlpha <= 0.001f) 0f else 0.07f * g
        val lowerMidAlpha = if (topSheenAlpha <= 0.001f) 0f else 0.025f * g
        arrayOf(
            0.0f to Color.White.copy(alpha = topSheenAlpha * g),
            0.26f to Color.White.copy(alpha = upperMidAlpha),
            0.60f to Color(0xFFCBD5E1).copy(alpha = lowerMidAlpha),
            1.0f to bottomSheenBase
        )
    }
    val auraColor = remember(glassStyle, cardStyle, animatedAccent, customRimColorArgb) {
        when {
            customRimColorArgb != 0L -> animatedAccent
            cardStyle == ExpandedCardStyle.EDITORIAL_MONO -> Color(0xFFE8E5DE)
            cardStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA)
            cardStyle == ExpandedCardStyle.MINIMAL_FLAT -> Color.Transparent
            glassStyle == GlassStyle.AURORA_NEON -> Color(0xFFA855F7)
            glassStyle == GlassStyle.CRYSTAL_FROST -> Color(0xFFBAE6FD)
            glassStyle == GlassStyle.OBSIDIAN_DARK -> Color(0xFFE2E8F0)
            else -> animatedAccent
        }
    }

    val clipPathObj = remember { Path() }
    val brushCache = remember { MorphBrushCache() }

    Box(
        modifier = modifier.drawWithContent {
            val rawP = progressProvider().coerceIn(0f, 1f)
            if (fadeShellAtZero && rawP <= 0.004f) return@drawWithContent

            val padX = if (anchorTop) 8.dp.toPx() else 6.dp.toPx()
            val padY = if (anchorTop) 6.dp.toPx() else 3.dp.toPx()
            val endW = (size.width - padX * 2f).coerceAtLeast(16f)
            val endH = (size.height - padY * 2f).coerceAtLeast(16f)

            val startW = startWidthDp.toPx().coerceIn(minOf(14f, endW), endW)
            val startH = startHeightDp.toPx().coerceIn(minOf(14f, endH), endH)

            val curW = startW + (endW - startW) * rawP
            val curH = startH + (endH - startH) * rawP

            val startR = startCornerDp.toPx().coerceAtMost(minOf(startW, startH) * 0.5f)
            val endR = endCornerDp.toPx().coerceAtMost(minOf(endW, endH) * 0.5f)
            val curR = (startR + (endR - startR) * rawP).coerceAtMost(minOf(curW, curH) * 0.5f)

            val left = if (anchorTop) {
                val curCenterX = size.width * 0.5f + startOffsetXDp.toPx() * (1f - rawP)
                (curCenterX - curW * 0.5f).coerceIn(padX, (size.width - padX - curW).coerceAtLeast(padX))
            } else {
                val camGapPx = cameraGapWidthDp.toPx()
                val innerEdgePadPx = 5.dp.toPx()
                val camCenterX = when (cameraPosition) {
                    CameraPosition.RIGHT -> size.width - padX - innerEdgePadPx - camGapPx * 0.5f
                    CameraPosition.LEFT -> padX + innerEdgePadPx + camGapPx * 0.5f
                    CameraPosition.CENTER -> size.width * 0.5f
                }
                val startLeft = (camCenterX - startW * 0.5f).coerceIn(padX, (size.width - padX - startW).coerceAtLeast(padX))
                startLeft + (padX - startLeft) * rawP
            }
            val top = if (anchorTop) padY else (size.height - curH) * 0.5f

            val shellAlpha = if (fadeShellAtZero) (rawP * 9f).coerceIn(0f, 1f) else 1f
            val corner = CornerRadius(curR, curR)
            val topLeft = Offset(left, top)
            val bottomRight = Offset(left + curW, top + curH)
            val rectSize = Size(curW, curH)

            // 0. Subtle dark outer separation hairline (scales down smoothly in ultra-sheer Ghost Mode!)
            val ghostEdgeScale = (clampedAlpha / 0.50f).coerceIn(0.18f, 1.0f)
            val outerEdgePx = 0.7.dp.toPx()
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.34f * ghostEdgeScale * shellAlpha),
                topLeft = Offset(left - outerEdgePx * 0.5f, top - outerEdgePx * 0.5f),
                size = Size(curW + outerEdgePx, curH + outerEdgePx),
                cornerRadius = CornerRadius(curR + outerEdgePx * 0.5f, curR + outerEdgePx * 0.5f),
                style = Stroke(width = outerEdgePx)
            )

            // Luminous optical shockwave halo on glass open/close/pulse
            val shimmer = shimmerProvider()
            val shimmerActive = shimmer > -0.36f && shimmer < 1.46f
            val shimmerPeak = if (shimmerActive) {
                (1f - kotlin.math.abs(shimmer - 0.52f).coerceIn(0f, 0.92f) / 0.92f)
            } else {
                0f
            }
            val auraAlpha = if (glow <= 0.01f) {
                0f
            } else if (shimmerActive) {
                (0.36f * glow * shimmerPeak * shellAlpha).coerceIn(0f, 0.40f)
            } else {
                val baseAura = if (glassStyle == GlassStyle.AURORA_NEON) 0.14f else 0.045f
                (baseAura * glow * shellAlpha).coerceIn(0f, 0.16f)
            }
            if (auraAlpha > 0.01f) {
                val expandSpread = if (shimmerActive) (1.2f + 1.6f * shimmerPeak) else 1.4f
                val haloPadX = expandSpread.dp.toPx()
                val haloPadY = (expandSpread * 0.82f).dp.toPx()
                drawRoundRect(
                    color = auraColor.copy(alpha = auraAlpha),
                    topLeft = Offset(left - haloPadX, top - haloPadY),
                    size = Size(curW + haloPadX * 2f, curH + haloPadY * 2f),
                    cornerRadius = CornerRadius(curR + haloPadX, curR + haloPadX),
                    style = Stroke(width = (if (shimmerActive) 2.8.dp else 2.0.dp).toPx())
                )
            }

            val isSteadyAlpha = shellAlpha >= 0.995f
            val bodyBrush: Brush
            val sheenBrush: Brush
            val rimBrush: Brush
            val innerBevelBrush: Brush?
            val bevelGlow = glow.coerceAtLeast(0.35f)
            if (isSteadyAlpha) {
                val geomSame = brushCache.left == left &&
                    brushCache.top == top &&
                    brushCache.width == curW &&
                    brushCache.height == curH
                if (!geomSame || brushCache.bodyStopsRef !== steadyBodyStops || brushCache.bodyBrush == null) {
                    brushCache.bodyBrush = Brush.linearGradient(
                        colorStops = steadyBodyStops,
                        start = topLeft,
                        end = bottomRight
                    )
                    brushCache.bodyStopsRef = steadyBodyStops
                }
                if (!geomSame || brushCache.sheenStopsRef !== steadySheenStops || brushCache.sheenBrush == null) {
                    brushCache.sheenBrush = Brush.linearGradient(
                        colorStops = steadySheenStops,
                        start = topLeft,
                        end = bottomRight
                    )
                    brushCache.sheenStopsRef = steadySheenStops
                }
                if (!geomSame || brushCache.borderColorsRef !== borderColors || brushCache.borderBrush == null) {
                    brushCache.borderBrush = Brush.linearGradient(
                        colors = borderColors,
                        start = topLeft,
                        end = bottomRight
                    )
                    brushCache.borderColorsRef = borderColors
                }
                if (!geomSame || brushCache.innerBevelGlow != bevelGlow || brushCache.innerBevelBrush == null) {
                    brushCache.innerBevelBrush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = 0.16f * bevelGlow),
                            0.42f to Color.Transparent,
                            0.74f to Color.Transparent,
                            1.0f to Color(0xFFE2E8F0).copy(alpha = 0.08f * bevelGlow)
                        ),
                        start = topLeft,
                        end = bottomRight
                    )
                    brushCache.innerBevelGlow = bevelGlow
                }
                brushCache.left = left
                brushCache.top = top
                brushCache.width = curW
                brushCache.height = curH
                bodyBrush = brushCache.bodyBrush!!
                sheenBrush = brushCache.sheenBrush!!
                rimBrush = brushCache.borderBrush!!
                innerBevelBrush = brushCache.innerBevelBrush
            } else {
                bodyBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to topTint.copy(alpha = topTint.alpha * shellAlpha),
                        0.45f to midCore.copy(alpha = midCore.alpha * shellAlpha),
                        1.0f to bottomCore.copy(alpha = bottomCore.alpha * shellAlpha)
                    ),
                    start = topLeft,
                    end = bottomRight
                )
                val upperMidAlpha = if (topSheenAlpha <= 0.001f) 0f else 0.07f * bevelGlow * shellAlpha
                val lowerMidAlpha = if (topSheenAlpha <= 0.001f) 0f else 0.025f * bevelGlow * shellAlpha
                sheenBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White.copy(alpha = topSheenAlpha * bevelGlow * shellAlpha),
                        0.26f to Color.White.copy(alpha = upperMidAlpha),
                        0.60f to Color(0xFFCBD5E1).copy(alpha = lowerMidAlpha),
                        1.0f to bottomSheenBase.copy(alpha = bottomSheenBase.alpha * shellAlpha)
                    ),
                    start = topLeft,
                    end = bottomRight
                )
                rimBrush = Brush.linearGradient(
                    colors = borderColors.map { it.copy(alpha = it.alpha * shellAlpha) },
                    start = topLeft,
                    end = bottomRight
                )
                innerBevelBrush = null
            }

            // 1. Hardware-AA frosted satin translucent glass body (zero path-clip overhead!)
            drawRoundRect(
                brush = bodyBrush,
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = corner
            )

            // 2. Diagonal silky frosted mist sheen + tactile GPU micro-frosted satin grain + inner 3D glass bevel
            if (!isFlatOpaque) {
                drawRoundRect(
                    brush = sheenBrush,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = corner
                )
                drawRoundRect(
                    brush = FrostedGlassGrainBrush,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = corner,
                    alpha = 0.88f * ghostEdgeScale * shellAlpha
                )
                val insetPx = 1.1.dp.toPx()
                if (innerBevelBrush != null && glow > 0.05f && curW > insetPx * 4f && curH > insetPx * 4f) {
                    val innerR = (curR - insetPx).coerceAtLeast(0f)
                    drawRoundRect(
                        brush = innerBevelBrush,
                        topLeft = Offset(left + insetPx, top + insetPx),
                        size = Size(curW - insetPx * 2f, curH - insetPx * 2f),
                        cornerRadius = CornerRadius(innerR, innerR),
                        style = Stroke(width = 1.35.dp.toPx())
                    )
                }
            }

            // 3. Draw inner UI cleanly clipped inside the morphing Frosted Satin Glass boundary
            clipPathObj.reset()
            clipPathObj.addRoundRect(RoundRect(Rect(left, top, left + curW, top + curH), corner))
            clipPath(clipPathObj) {
                this@drawWithContent.drawContent()

                // 4. Prismatic diagonal liquid-crystal light-wave sweep on open/close/activity pulse
                if (cardStyle != ExpandedCardStyle.EDITORIAL_MONO &&
                    cardStyle != ExpandedCardStyle.MINIMAL_FLAT &&
                    shimmerActive
                ) {
                    val sweepW = (curW * 0.56f).coerceAtLeast(28f)
                    val sweepStart = left + curW * shimmer - sweepW * 0.5f
                    val effGlow = glow.coerceAtLeast(0.35f)
                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.36f to Color.White.copy(alpha = 0.28f * effGlow * shellAlpha),
                                0.58f to auraColor.copy(alpha = 0.22f * effGlow * shellAlpha),
                                1.0f to Color.Transparent
                            ),
                            start = Offset(sweepStart, top - curH * 0.15f),
                            end = Offset(sweepStart + sweepW, top + curH * 1.15f)
                        ),
                        topLeft = topLeft,
                        size = rectSize
                    )
                }
            }

            // 5. Razor-crisp 4-stop diagonal platinum optical glass catchlight rim bevel (+ flash boost on open/close!)
            if (glow > 0.01f) {
                val strokeDp = when (cardStyle) {
                    ExpandedCardStyle.MINIMAL_FLAT -> 0.85.dp
                    ExpandedCardStyle.NEON_STUDIO -> 1.4.dp
                    else -> 1.15.dp
                }
                drawRoundRect(
                    brush = rimBrush,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = corner,
                    style = Stroke(width = strokeDp.toPx())
                )
                if (shimmerPeak > 0.03f && !isFlatOpaque) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.34f * shimmerPeak * glow * shellAlpha),
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = corner,
                        style = Stroke(width = (strokeDp + 0.35.dp).toPx())
                    )
                }
            }
        },
        contentAlignment = if (anchorTop) Alignment.TopCenter else Alignment.Center,
        content = content
    )
}

private fun computeGlassStops(
    baseUserColor: Color,
    glassStyle: GlassStyle,
    clampedAlpha: Float,
    cardStyle: ExpandedCardStyle? = null
): Triple<Color, Color, Color> {
    val isLight = baseUserColor.luminance() > 0.55f
    if (cardStyle == ExpandedCardStyle.EDITORIAL_MONO || cardStyle == ExpandedCardStyle.MINIMAL_FLAT) {
        val topTint = if (isLight) {
            lerp(baseUserColor, Color.White, 0.16f).copy(alpha = (clampedAlpha * 0.96f).coerceIn(0.05f, 1.0f))
        } else {
            lerp(baseUserColor, Color(0xFF1F2735), 0.12f).copy(alpha = (clampedAlpha * 0.95f).coerceIn(0.05f, 1.0f))
        }
        val midCore = baseUserColor.copy(alpha = clampedAlpha)
        val bottomCore = baseUserColor.copy(alpha = (clampedAlpha * 1.03f).coerceAtMost(1.0f))
        return Triple(topTint, midCore, bottomCore)
    }
    return when (glassStyle) {
        GlassStyle.CRYSTAL_FROST -> {
            val frostAlpha = (clampedAlpha * 0.82f).coerceIn(0.05f, 0.88f)
            val topTint = lerp(baseUserColor, Color(0xFFE0F2FE), 0.30f).copy(alpha = (frostAlpha * 1.06f).coerceAtMost(0.92f))
            val midCore = lerp(baseUserColor, Color(0xFFBAE6FD), 0.18f).copy(alpha = frostAlpha)
            val bottomCore = lerp(baseUserColor, Color(0xFF0F172A), 0.18f).copy(alpha = (frostAlpha * 1.08f).coerceAtMost(0.92f))
            Triple(topTint, midCore, bottomCore)
        }
        GlassStyle.AURORA_NEON -> {
            val topTint = lerp(baseUserColor, Color(0xFF312E81), 0.34f).copy(alpha = (clampedAlpha * 0.95f).coerceIn(0.05f, 0.96f))
            val midCore = lerp(baseUserColor, Color(0xFF1E1B4B), 0.24f).copy(alpha = clampedAlpha)
            val bottomCore = lerp(baseUserColor, Color(0xFF3B0764), 0.26f).copy(alpha = (clampedAlpha * 1.04f).coerceAtMost(0.98f))
            Triple(topTint, midCore, bottomCore)
        }
        GlassStyle.OBSIDIAN_DARK,
        GlassStyle.DYNAMIC_AUTO -> {
            // Silky Frosted Satin Glassmorphism: matte slate-silver mist top-left -> deep satin twilight core
            if (isLight) {
                val topTint = lerp(baseUserColor, Color.White, 0.28f).copy(alpha = (clampedAlpha * 0.93f).coerceIn(0.05f, 0.98f))
                val midCore = baseUserColor.copy(alpha = clampedAlpha)
                val bottomCore = lerp(baseUserColor, Color(0xFFE2E8F0), 0.14f).copy(alpha = (clampedAlpha * 1.04f).coerceAtMost(0.98f))
                Triple(topTint, midCore, bottomCore)
            } else {
                val topTint = lerp(baseUserColor, Color(0xFF475569), 0.36f).copy(alpha = (clampedAlpha * 0.92f).coerceIn(0.05f, 0.96f))
                val midCore = lerp(baseUserColor, Color(0xFF1E2534), 0.24f).copy(alpha = clampedAlpha)
                val bottomCore = lerp(baseUserColor, Color(0xFF0E1320), 0.18f).copy(alpha = (clampedAlpha * 1.05f).coerceAtMost(0.98f))
                Triple(topTint, midCore, bottomCore)
            }
        }
    }
}

private fun computeSpecularBrush(
    glassStyle: GlassStyle,
    glow: Float,
    animatedAccent: Color,
    baseUserColor: Color,
    cardStyle: ExpandedCardStyle? = null
): Brush {
    val isLightBg = baseUserColor.luminance() > 0.55f
    val isNeutralGlass = animatedAccent == Color.White
    val g = glow.coerceAtLeast(0.35f)
    val topHighlight = when {
        cardStyle == ExpandedCardStyle.MINIMAL_FLAT -> Color.White.copy(alpha = 0.08f * g)
        cardStyle == ExpandedCardStyle.EDITORIAL_MONO -> Color.White.copy(alpha = 0.12f * g)
        glassStyle == GlassStyle.CRYSTAL_FROST -> Color.White.copy(alpha = 0.30f * g)
        glassStyle == GlassStyle.OBSIDIAN_DARK -> Color.White.copy(alpha = (if (isLightBg) 0.26f else 0.19f) * g)
        else -> Color.White.copy(alpha = (if (isLightBg) 0.28f else 0.20f) * g)
    }
    val bottomTint = when {
        cardStyle == ExpandedCardStyle.MINIMAL_FLAT -> Color.White.copy(alpha = 0.03f * glow)
        cardStyle == ExpandedCardStyle.EDITORIAL_MONO -> Color.White.copy(alpha = 0.05f * glow)
        cardStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.20f * glow.coerceAtLeast(0.5f))
        glassStyle == GlassStyle.OBSIDIAN_DARK -> Color(0xFFE2E8F0).copy(alpha = 0.095f * glow)
        glassStyle == GlassStyle.CRYSTAL_FROST -> Color(0xFFBAE6FD).copy(alpha = 0.18f * glow)
        glassStyle == GlassStyle.AURORA_NEON -> Color(0xFFA855F7).copy(alpha = 0.20f * glow)
        isNeutralGlass -> Color(0xFFE2E8F0).copy(alpha = 0.095f * glow)
        else -> animatedAccent.copy(alpha = 0.11f * glow)
    }
    return Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to topHighlight,
            0.26f to Color.White.copy(alpha = 0.07f * g),
            0.60f to Color(0xFFCBD5E1).copy(alpha = 0.025f * g),
            1.0f to bottomTint
        )
    )
}

private fun computeBorderColors(
    glassStyle: GlassStyle,
    glow: Float,
    animatedAccent: Color,
    customRimColorArgb: Long,
    cardStyle: ExpandedCardStyle? = null
): List<Color> {
    if (customRimColorArgb != 0L) {
        val uniformRim = animatedAccent.copy(alpha = (0.96f * glow).coerceIn(0f, 1f))
        return listOf(uniformRim, uniformRim, uniformRim)
    }
    when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> {
            val baseRim = when (glassStyle) {
                GlassStyle.CRYSTAL_FROST -> Color(0xFFBAE6FD)
                GlassStyle.AURORA_NEON -> Color(0xFFA855F7)
                else -> Color(0xFFE8E5DE)
            }
            return listOf(
                baseRim.copy(alpha = 0.85f * glow),
                baseRim.copy(alpha = 0.42f * glow),
                baseRim.copy(alpha = 0.72f * glow)
            )
        }
        ExpandedCardStyle.MINIMAL_FLAT -> {
            return listOf(
                Color.White.copy(alpha = 0.28f * glow),
                Color.White.copy(alpha = 0.14f * glow),
                Color.White.copy(alpha = 0.24f * glow)
            )
        }
        ExpandedCardStyle.NEON_STUDIO -> {
            return listOf(
                Color(0xFF60A5FA).copy(alpha = 0.96f * glow),
                Color(0xFF818CF8).copy(alpha = 0.84f * glow),
                Color(0xFF38BDF8).copy(alpha = 0.92f * glow)
            )
        }
        else -> Unit
    }
    return when (glassStyle) {
        GlassStyle.AURORA_NEON -> listOf(
            Color(0xFF38BDF8).copy(alpha = 0.94f * glow),
            Color(0xFFA855F7).copy(alpha = 0.80f * glow),
            Color(0xFFEC4899).copy(alpha = 0.86f * glow)
        )
        GlassStyle.CRYSTAL_FROST -> listOf(
            Color.White.copy(alpha = 0.92f * glow),
            Color(0xFFBAE6FD).copy(alpha = 0.54f * glow),
            Color.White.copy(alpha = 0.78f * glow)
        )
        GlassStyle.OBSIDIAN_DARK -> listOf(
            Color.White.copy(alpha = 0.68f * glow),
            Color.White.copy(alpha = 0.20f * glow),
            Color(0xFFCBD5E1).copy(alpha = 0.15f * glow),
            Color(0xFFE2E8F0).copy(alpha = 0.44f * glow)
        )
        GlassStyle.DYNAMIC_AUTO -> if (animatedAccent == Color.White) {
            listOf(
                Color.White.copy(alpha = 0.68f * glow),
                Color.White.copy(alpha = 0.20f * glow),
                Color(0xFFCBD5E1).copy(alpha = 0.15f * glow),
                Color(0xFFE2E8F0).copy(alpha = 0.44f * glow)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.64f * glow),
                animatedAccent.copy(alpha = 0.55f * glow),
                Color(0xFFCBD5E1).copy(alpha = 0.24f * glow),
                animatedAccent.copy(alpha = 0.66f * glow)
            )
        }
    }
}

private fun computeBorderBrush(
    glassStyle: GlassStyle,
    glow: Float,
    animatedAccent: Color,
    customRimColorArgb: Long,
    cardStyle: ExpandedCardStyle? = null
): Brush = Brush.linearGradient(computeBorderColors(glassStyle, glow, animatedAccent, customRimColorArgb, cardStyle))

/**
 * GPU draw-only multi-style audio visualizer using a single Canvas (ZERO Compose measure/layout passes per frame).
 */
@Composable
fun AudioVisualizerBars(
    isPlaying: Boolean,
    color: Color,
    barHeightMax: Dp = 15.dp,
    waveStyle: MusicWaveStyle = MusicWaveStyle.CLASSIC_BARS,
    modifier: Modifier = Modifier
) {
    val totalWidth = when (waveStyle) {
        MusicWaveStyle.SLENDER_EQ, MusicWaveStyle.FLUID_WAVE -> 22.dp
        MusicWaveStyle.RING_PULSE -> 18.dp
        else -> 18.dp
    }
    if (!isPlaying) {
        Canvas(
            modifier = modifier
                .width(totalWidth)
                .height(barHeightMax)
        ) {
            when (waveStyle) {
                MusicWaveStyle.CLASSIC_BARS -> {
                    val barW = 2.6.dp.toPx()
                    val gap = 2.5.dp.toPx()
                    val radius = CornerRadius(barW * 0.5f, barW * 0.5f)
                    val heights = floatArrayOf(0.28f, 0.44f, 0.34f, 0.24f)
                    heights.forEachIndexed { idx, frac ->
                        val h = size.height * frac
                        drawRoundRect(color, Offset((barW + gap) * idx, (size.height - h) * 0.5f), Size(barW, h), radius)
                    }
                }
                MusicWaveStyle.SLENDER_EQ -> {
                    val barW = 1.5.dp.toPx()
                    val gap = 2.6.dp.toPx()
                    val radius = CornerRadius(barW * 0.5f, barW * 0.5f)
                    val heights = floatArrayOf(0.32f, 0.52f, 0.38f, 0.56f, 0.28f)
                    heights.forEachIndexed { idx, frac ->
                        val h = size.height * frac
                        drawRoundRect(color, Offset((barW + gap) * idx, (size.height - h) * 0.5f), Size(barW, h), radius)
                    }
                }
                MusicWaveStyle.FLUID_WAVE -> {
                    val midY = size.height * 0.5f
                    drawLine(
                        color = color.copy(alpha = 0.85f),
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 1.9.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                MusicWaveStyle.FLOATING_DOTS -> {
                    val r = 1.6.dp.toPx()
                    val step = size.width / 4f
                    val midY = size.height * 0.5f
                    for (i in 0..3) {
                        drawCircle(color, radius = r, center = Offset(step * i + step * 0.5f, midY))
                    }
                }
                MusicWaveStyle.RING_PULSE -> {
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val baseR = minOf(size.width, size.height) * 0.28f
                    drawCircle(color = color, radius = baseR * 0.45f, center = center)
                    drawCircle(
                        color = color.copy(alpha = 0.55f),
                        radius = baseR,
                        center = center,
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                }
            }
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "wave")
    val usesPhase = waveStyle == MusicWaveStyle.FLUID_WAVE || waveStyle == MusicWaveStyle.RING_PULSE
    val phase = if (usesPhase) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(920, easing = LinearEasing), RepeatMode.Restart),
            label = "wavePhase"
        )
    } else null
    val p1 = if (!usesPhase) {
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(460, easing = LinearEasing), RepeatMode.Reverse),
            label = "b1"
        )
    } else null
    val p2 = if (!usesPhase) {
        transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.2f,
            animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
            label = "b2"
        )
    } else null
    val p3 = if (!usesPhase) {
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
            label = "b3"
        )
    } else null
    val p4 = if (!usesPhase) {
        transition.animateFloat(
            initialValue = 0.8f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "b4"
        )
    } else null
    val reusableWavePath = remember { Path() }

    // Reading animated states INSIDE Canvas draw lambda skips Composition & Layout phases completely!
    Canvas(
        modifier = modifier
            .width(totalWidth)
            .height(barHeightMax)
    ) {
        when (waveStyle) {
            MusicWaveStyle.CLASSIC_BARS -> {
                val barW = 2.6.dp.toPx()
                val gap = 2.5.dp.toPx()
                val radius = CornerRadius(barW * 0.5f, barW * 0.5f)
                val vals = floatArrayOf(p1!!.value, p2!!.value, p3!!.value, p4!!.value)
                vals.forEachIndexed { idx, v ->
                    val h = size.height * v.coerceIn(0.2f, 1f)
                    drawRoundRect(color, Offset((barW + gap) * idx, (size.height - h) * 0.5f), Size(barW, h), radius)
                }
            }
            MusicWaveStyle.SLENDER_EQ -> {
                val barW = 1.5.dp.toPx()
                val gap = 2.6.dp.toPx()
                val radius = CornerRadius(barW * 0.5f, barW * 0.5f)
                val mid = (p1!!.value + p3!!.value) * 0.5f
                val vals = floatArrayOf(p1.value, p2!!.value, p3.value, p4!!.value, mid)
                vals.forEachIndexed { idx, v ->
                    val h = size.height * v.coerceIn(0.18f, 1f)
                    drawRoundRect(color, Offset((barW + gap) * idx, (size.height - h) * 0.5f), Size(barW, h), radius)
                }
            }
            MusicWaveStyle.FLUID_WAVE -> {
                val midY = size.height * 0.5f
                val amp = size.height * 0.36f
                val steps = 16
                val dx = size.width / steps
                val ph = phase!!.value
                reusableWavePath.reset()
                for (i in 0..steps) {
                    val x = dx * i
                    val t = i.toFloat() / steps
                    val env = sin(t * PI).toFloat()
                    val y = midY - sin(ph + t * 2.2f * PI.toFloat()) * amp * env
                    if (i == 0) reusableWavePath.moveTo(x, y) else reusableWavePath.lineTo(x, y)
                }
                drawPath(
                    path = reusableWavePath,
                    color = color,
                    style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            MusicWaveStyle.FLOATING_DOTS -> {
                val r = 1.7.dp.toPx()
                val step = size.width / 4f
                val midY = size.height * 0.5f
                val maxSwing = (size.height * 0.34f).coerceAtLeast(1f)
                val vals = floatArrayOf(p1!!.value, p2!!.value, p3!!.value, p4!!.value)
                vals.forEachIndexed { idx, v ->
                    val offsetY = (v - 0.55f) * maxSwing * 1.8f
                    drawCircle(
                        color = color,
                        radius = r,
                        center = Offset(step * idx + step * 0.5f, midY + offsetY)
                    )
                }
            }
            MusicWaveStyle.RING_PULSE -> {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val maxR = minOf(size.width, size.height) * 0.46f
                val t = (phase!!.value / (2.0 * PI).toFloat()).coerceIn(0f, 1f)
                drawCircle(color = color, radius = 2.0.dp.toPx(), center = center)
                drawCircle(
                    color = color.copy(alpha = (1f - t) * 0.9f),
                    radius = maxR * (0.28f + 0.72f * t),
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx())
                )
                val t2 = (t + 0.5f) % 1f
                drawCircle(
                    color = color.copy(alpha = (1f - t2) * 0.7f),
                    radius = maxR * (0.28f + 0.72f * t2),
                    center = center,
                    style = Stroke(width = 1.1.dp.toPx())
                )
            }
        }
    }
}

/** Shared icon container that respects IconFrameStyle, including completely FRAMELESS borderless icons. */
@Composable
fun NotchIconContainer(
    frameStyle: IconFrameStyle,
    size: Dp,
    accentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val frameShape: Shape? = when (frameStyle) {
        IconFrameStyle.FRAMELESS -> null
        IconFrameStyle.CIRCLE, IconFrameStyle.OUTLINE_GLOW -> CircleShape
        IconFrameStyle.SQUIRCLE -> RoundedCornerShape(percent = 28)
        IconFrameStyle.CAPSULE -> RoundedCornerShape(percent = 50)
    }
    val framedMod = when (frameStyle) {
        IconFrameStyle.FRAMELESS -> modifier.size(size)
        IconFrameStyle.OUTLINE_GLOW -> modifier
            .size(size)
            .clip(frameShape!!)
            .border(1.25.dp, accentColor.copy(alpha = 0.88f), frameShape)
        else -> modifier
            .size(size)
            .clip(frameShape!!)
            .background(accentColor.copy(alpha = 0.18f))
            .border(0.75.dp, accentColor.copy(alpha = 0.36f), frameShape)
    }
    Box(
        modifier = framedMod,
        contentAlignment = Alignment.Center,
        content = content
    )
}

fun resolveAlertIconVector(style: AlertIconStyle): ImageVector = when (style) {
    AlertIconStyle.BELL_FILLED -> Icons.Rounded.NotificationsActive
    AlertIconStyle.BELL_OUTLINE -> Icons.Outlined.NotificationsActive
    AlertIconStyle.CHAT_BUBBLE -> Icons.Rounded.ChatBubble
    AlertIconStyle.SPARK_BOLT -> Icons.Rounded.Bolt
    AlertIconStyle.MINIMAL_DOT -> Icons.Rounded.Circle
}

fun resolveMusicIconVector(style: MusicIconStyle): ImageVector = when (style) {
    MusicIconStyle.NOTE_FILLED -> Icons.Rounded.MusicNote
    MusicIconStyle.NOTE_OUTLINE -> Icons.Outlined.MusicNote
    MusicIconStyle.HEADPHONES -> Icons.Rounded.Headphones
    MusicIconStyle.VINYL_DISC -> Icons.Rounded.Album
}

@Composable
fun IdleIndicatorMark(
    style: IdleIndicatorStyle,
    color: Color,
    sizeDp: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(sizeDp)) {
        when (style) {
            IdleIndicatorStyle.DOT -> {
                drawCircle(color = color, radius = this.size.minDimension * 0.44f)
            }
            IdleIndicatorStyle.RING_HOLLOW -> {
                drawCircle(
                    color = color,
                    radius = this.size.minDimension * 0.42f,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            IdleIndicatorStyle.SPARK_LINE -> {
                val w = (this.size.width * 0.36f).coerceAtLeast(2.dp.toPx())
                val h = this.size.height * 0.92f
                drawRoundRect(
                    color = color,
                    topLeft = Offset((this.size.width - w) * 0.5f, (this.size.height - h) * 0.5f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(w * 0.5f, w * 0.5f)
                )
            }
            IdleIndicatorStyle.STAR_SPARK -> {
                val cx = this.size.width * 0.5f
                val cy = this.size.height * 0.5f
                val r = this.size.minDimension * 0.48f
                val inner = r * 0.30f
                val path = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + inner, cy - inner)
                    lineTo(cx + r, cy)
                    lineTo(cx + inner, cy + inner)
                    lineTo(cx, cy + r)
                    lineTo(cx - inner, cy + inner)
                    lineTo(cx - r, cy)
                    lineTo(cx - inner, cy - inner)
                    close()
                }
                drawPath(path = path, color = color)
            }
        }
    }
}

fun resolveCompactPillRimColor(
    settings: com.falcon.notch.data.NotchSettings,
    activeForDisplay: com.falcon.notch.state.IslandActivity?,
    isCalibrationPreview: Boolean,
    calibrationPreviewMode: com.falcon.notch.data.CalibrationPreviewMode
): Long {
    val isMusicMode = (isCalibrationPreview && calibrationPreviewMode == com.falcon.notch.data.CalibrationPreviewMode.MUSIC_PILL) ||
        (!isCalibrationPreview && activeForDisplay is com.falcon.notch.state.IslandActivity.MusicSession)
    val isNotifMode = (isCalibrationPreview && calibrationPreviewMode == com.falcon.notch.data.CalibrationPreviewMode.NOTIFICATION_PILL) ||
        (!isCalibrationPreview && activeForDisplay is com.falcon.notch.state.IslandActivity.IncomingNotification)
    return when {
        isMusicMode && settings.musicRimColor != 0L -> settings.musicRimColor
        isNotifMode && settings.notifRimColor != 0L -> settings.notifRimColor
        else -> settings.customRimColor
    }
}

fun resolveCompactContentTransform(
    settings: com.falcon.notch.data.NotchSettings,
    activeForDisplay: com.falcon.notch.state.IslandActivity?,
    isCalibrationPreview: Boolean,
    calibrationPreviewMode: com.falcon.notch.data.CalibrationPreviewMode
): Triple<Float, Float, Float> {
    val isMusicMode = (isCalibrationPreview && calibrationPreviewMode == com.falcon.notch.data.CalibrationPreviewMode.MUSIC_PILL) ||
        (!isCalibrationPreview && activeForDisplay is com.falcon.notch.state.IslandActivity.MusicSession)
    val isNotifMode = (isCalibrationPreview && calibrationPreviewMode == com.falcon.notch.data.CalibrationPreviewMode.NOTIFICATION_PILL) ||
        (!isCalibrationPreview && activeForDisplay is com.falcon.notch.state.IslandActivity.IncomingNotification)
    return when {
        isMusicMode -> Triple(settings.musicContentScale, settings.musicContentOffsetX, settings.musicContentOffsetY)
        isNotifMode -> Triple(settings.notifContentScale, settings.notifContentOffsetX, settings.notifContentOffsetY)
        else -> Triple(settings.idleContentScale, settings.idleContentOffsetX, settings.idleContentOffsetY)
    }
}

/** High-contrast vibrant red accent for music spectrum waves. */
val MusicWaveRed = Color(0xFFFF3B30)

fun resolveExpandedCardBgColor(settings: com.falcon.notch.data.NotchSettings): Long =
    if (settings.expandedCardBgColor != 0L) settings.expandedCardBgColor else settings.customNotchColor

fun resolveExpandedCardRimColor(settings: com.falcon.notch.data.NotchSettings): Long =
    if (settings.expandedCardRimColor != 0L) settings.expandedCardRimColor else settings.customRimColor

fun resolveExpandedCardOpacity(settings: com.falcon.notch.data.NotchSettings): Float =
    if (settings.expandedCardOpacity >= 0f) settings.expandedCardOpacity.coerceIn(0.08f, 1.0f) else settings.glassOpacity

fun resolveMusicWaveColor(settings: com.falcon.notch.data.NotchSettings): Color =
    Color(if (settings.musicWaveColor != 0L) settings.musicWaveColor else 0xFFFF3B30L)
        .copy(alpha = settings.musicWaveOpacity.coerceIn(0.20f, 1.0f))

fun resolveCompactPillBgColor(
    settings: com.falcon.notch.data.NotchSettings,
    activeForDisplay: com.falcon.notch.state.IslandActivity?,
    isCalibrationPreview: Boolean,
    calibrationPreviewMode: com.falcon.notch.data.CalibrationPreviewMode
): Long {
    val isMusicMode = (isCalibrationPreview && calibrationPreviewMode == com.falcon.notch.data.CalibrationPreviewMode.MUSIC_PILL) ||
        (!isCalibrationPreview && activeForDisplay is com.falcon.notch.state.IslandActivity.MusicSession)
    val isNotifMode = (isCalibrationPreview && calibrationPreviewMode == com.falcon.notch.data.CalibrationPreviewMode.NOTIFICATION_PILL) ||
        (!isCalibrationPreview && activeForDisplay is com.falcon.notch.state.IslandActivity.IncomingNotification)
    return when {
        isMusicMode && settings.musicPillBgColor != 0L -> settings.musicPillBgColor
        isNotifMode && settings.notifPillBgColor != 0L -> settings.notifPillBgColor
        else -> settings.customNotchColor
    }
}

fun resolveCompactPillOpacity(
    settings: com.falcon.notch.data.NotchSettings,
    activeForDisplay: com.falcon.notch.state.IslandActivity?,
    isCalibrationPreview: Boolean,
    calibrationPreviewMode: com.falcon.notch.data.CalibrationPreviewMode
): Float {
    val isMusicMode = (isCalibrationPreview && calibrationPreviewMode == com.falcon.notch.data.CalibrationPreviewMode.MUSIC_PILL) ||
        (!isCalibrationPreview && activeForDisplay is com.falcon.notch.state.IslandActivity.MusicSession)
    val isNotifMode = (isCalibrationPreview && calibrationPreviewMode == com.falcon.notch.data.CalibrationPreviewMode.NOTIFICATION_PILL) ||
        (!isCalibrationPreview && activeForDisplay is com.falcon.notch.state.IslandActivity.IncomingNotification)
    val isIdleMode = (isCalibrationPreview && calibrationPreviewMode == com.falcon.notch.data.CalibrationPreviewMode.PILL_RING) ||
        (!isCalibrationPreview && activeForDisplay == null)
    return when {
        isMusicMode && settings.musicOpacity >= 0f -> settings.musicOpacity.coerceIn(0.08f, 1.0f)
        isNotifMode && settings.notifOpacity >= 0f -> settings.notifOpacity.coerceIn(0.08f, 1.0f)
        isIdleMode && settings.idleOpacity >= 0f -> settings.idleOpacity.coerceIn(0.08f, 1.0f)
        else -> settings.glassOpacity
    }
}

internal fun isRtlDirectionText(text: String, fallbackIsRtl: Boolean): Boolean {
    for (ch in text) {
        when (Character.getDirectionality(ch)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
        }
    }
    return fallbackIsRtl
}

val LocalNotchMarqueeEnabled = compositionLocalOf { true }

/**
 * Single-line notch label that automatically scrolls horizontally when text exceeds
 * the container width and repeats seamlessly from the beginning.
 */
@Composable
fun NotchMarqueeText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Normal,
    style: TextStyle = TextStyle.Default,
    textAlign: TextAlign? = null,
    initialDelayMillis: Int = 550,
    repeatDelayMillis: Int = 750,
    velocity: Dp = 36.dp,
    spacingDp: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val fallbackRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dir = if (isRtlDirectionText(text, fallbackRtl)) LayoutDirection.Rtl else LayoutDirection.Ltr
    val marqueeEnabled = LocalNotchMarqueeEnabled.current
    val readableStyle = if (style.shadow == null) {
        style.copy(shadow = glassTextShadowFor(color))
    } else {
        style
    }
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            style = readableStyle,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
            overflow = if (marqueeEnabled) TextOverflow.Clip else TextOverflow.Ellipsis,
            modifier = modifier
                .clipToBounds()
                .then(
                    if (marqueeEnabled) {
                        Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            animationMode = MarqueeAnimationMode.Immediately,
                            repeatDelayMillis = repeatDelayMillis,
                            initialDelayMillis = initialDelayMillis,
                            spacing = MarqueeSpacing(spacingDp),
                            velocity = velocity
                        )
                    } else {
                        Modifier
                    }
                )
        )
    }
}
