package com.falcon.notch.overlay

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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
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

/** Returns crisp high-contrast foreground color for ANY user-chosen notch color! */
fun notchForegroundColor(baseColorArgb: Long): Color {
    val c = Color(baseColorArgb)
    return if (c.luminance() > 0.52f) Color(0xFF0B1120) else Color.White
}

/** Adaptive primary text/icon color for the expanded card background. */
fun cardForegroundColor(baseColorArgb: Long): Color {
    val c = Color(baseColorArgb)
    return if (c.luminance() > 0.52f) Color(0xFF0B1120) else Color(0xFFF5F3EE)
}

/** Adaptive muted secondary text color for the expanded card background. */
fun cardMutedForegroundColor(baseColorArgb: Long): Color {
    val c = Color(baseColorArgb)
    return if (c.luminance() > 0.52f) Color(0xFF475569) else Color(0xFF9A9892)
}

/** Returns crisp high-contrast icon/text tint on top of any accent button background. */
fun contrastContentColor(background: Color): Color {
    return if (background.luminance() > 0.48f) Color(0xFF060B16) else Color.White
}

/**
 * Static Liquid Glass pill/card container (used for Home Hero preview and Split bubble).
 */
@Composable
fun LiquidGlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    accentColor: Color = Color(0xFF38BDF8),
    glassStyle: GlassStyle = GlassStyle.DYNAMIC_AUTO,
    cardStyle: ExpandedCardStyle? = null,
    customNotchColorArgb: Long = 0xFF000000L,
    customRimColorArgb: Long = 0L,
    glassOpacity: Float = 0.94f,
    rimGlowIntensity: Float = 0.85f,
    elevation: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val targetRimAccent = if (customRimColorArgb != 0L) Color(customRimColorArgb) else accentColor
    val animatedAccent by animateColorAsState(
        targetValue = targetRimAccent,
        animationSpec = tween(durationMillis = 260),
        label = "accentAnim"
    )

    val baseUserColor = remember(customNotchColorArgb) {
        Color(customNotchColorArgb)
    }
    val clampedAlpha = glassOpacity.coerceIn(0.32f, 1.0f)
    val glow = rimGlowIntensity.coerceIn(0.0f, 1.0f)

    val glassFillBrush = remember(baseUserColor, glassStyle, cardStyle, clampedAlpha) {
        val (topTint, midCore, bottomCore) = computeGlassStops(baseUserColor, glassStyle, clampedAlpha, cardStyle)
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to topTint,
                0.38f to midCore,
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
        ExpandedCardStyle.EDITORIAL_MONO -> 1.25.dp
        ExpandedCardStyle.MINIMAL_FLAT -> 0.85.dp
        ExpandedCardStyle.NEON_STUDIO -> 1.5.dp
        else -> 1.25.dp
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(glassFillBrush)
            .background(specularSheenBrush)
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
 * 120fps Pure-GPU True Undistorted Liquid Glass Morph Container:
 * - Morphs width, height, and corner radius cleanly on GPU with ZERO border squashing and ZERO recomposition!
 * - Anchors emergence/retraction horizontally to RIGHT, CENTER, or LEFT camera position!
 * - Renders a silky dual-band prismatic liquid shimmer wave on open & close!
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
    customNotchColorArgb: Long = 0xFF000000L,
    customRimColorArgb: Long = 0L,
    glassOpacity: Float = 0.94f,
    rimGlowIntensity: Float = 0.85f,
    fadeShellAtZero: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val targetRimAccent = if (customRimColorArgb != 0L) Color(customRimColorArgb) else accentColor
    val animatedAccent by animateColorAsState(
        targetValue = targetRimAccent,
        animationSpec = tween(durationMillis = 260),
        label = "morphAccent"
    )
    val baseUserColor = remember(customNotchColorArgb) {
        Color(customNotchColorArgb)
    }
    val clampedAlpha = glassOpacity.coerceIn(0.32f, 1.0f)
    val glow = rimGlowIntensity.coerceIn(0.0f, 1.0f)

    val (topTint, midCore, bottomCore) = remember(baseUserColor, glassStyle, cardStyle, clampedAlpha) {
        computeGlassStops(baseUserColor, glassStyle, clampedAlpha, cardStyle)
    }
    val borderColors = remember(glassStyle, cardStyle, glow, animatedAccent, customRimColorArgb) {
        computeBorderColors(glassStyle, glow, animatedAccent, customRimColorArgb, cardStyle)
    }
    val isLightBase = remember(baseUserColor) { baseUserColor.luminance() > 0.55f }
    val isPitchBlack = baseUserColor == Color.Black &&
        (cardStyle == ExpandedCardStyle.EDITORIAL_MONO ||
            cardStyle == ExpandedCardStyle.MINIMAL_FLAT ||
            glassStyle == GlassStyle.OBSIDIAN_DARK ||
            glassStyle == GlassStyle.DYNAMIC_AUTO)
    val topSheenAlpha = remember(glassStyle, cardStyle, isLightBase, isPitchBlack) {
        when {
            isPitchBlack || cardStyle == ExpandedCardStyle.EDITORIAL_MONO || cardStyle == ExpandedCardStyle.MINIMAL_FLAT -> 0f
            glassStyle == GlassStyle.CRYSTAL_FROST -> 0.36f
            glassStyle == GlassStyle.OBSIDIAN_DARK -> 0f
            else -> if (isLightBase) 0.34f else 0.14f
        }
    }
    val bottomSheenBase = remember(glassStyle, cardStyle, glow, animatedAccent, isPitchBlack) {
        when {
            isPitchBlack || cardStyle == ExpandedCardStyle.EDITORIAL_MONO || cardStyle == ExpandedCardStyle.MINIMAL_FLAT -> Color.Transparent
            glassStyle == GlassStyle.OBSIDIAN_DARK -> Color.Transparent
            glassStyle == GlassStyle.CRYSTAL_FROST -> Color(0xFFBAE6FD).copy(alpha = 0.22f * glow)
            glassStyle == GlassStyle.AURORA_NEON -> Color(0xFFA855F7).copy(alpha = 0.24f * glow)
            animatedAccent == Color.White -> Color.White.copy(alpha = 0.05f * glow)
            else -> animatedAccent.copy(alpha = 0.13f * glow)
        }
    }
    val steadyBodyStops = remember(topTint, midCore, bottomCore) {
        arrayOf(0.0f to topTint, 0.38f to midCore, 1.0f to bottomCore)
    }
    val steadySheenStops = remember(topSheenAlpha, glow, bottomSheenBase) {
        val g = glow.coerceAtLeast(0.25f)
        val midAlpha = if (topSheenAlpha <= 0.001f) 0f else 0.04f * g
        arrayOf(
            0.0f to Color.White.copy(alpha = topSheenAlpha * g),
            0.24f to Color.White.copy(alpha = midAlpha),
            0.58f to Color.Transparent,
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
            glassStyle == GlassStyle.OBSIDIAN_DARK -> Color.White
            else -> animatedAccent
        }
    }

    val clipPathObj = remember { Path() }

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

            // Precision horizontal origin:
            // - Compact pill emerges/retracts directly out of & back into the physical camera lens!
            // - Expanded card glides cleanly from the compact pill's exact position to centered card & back!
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

            // Keep shell crisp quickly while still anchored at camera circle so steady-state stops hit by Frame 2!
            val shellAlpha = if (fadeShellAtZero) (rawP * 9f).coerceIn(0f, 1f) else 1f
            val rect = Rect(left, top, left + curW, top + curH)
            val rr = RoundRect(rect, CornerRadius(curR, curR))

            clipPathObj.reset()
            clipPathObj.addRoundRect(rr)

            // Subtle luminous outer aura halo when glass opens/closes (respects glow == 0 -> completely off!)
            val shimmer = shimmerProvider()
            val auraAlpha = if (glow <= 0.01f) {
                0f
            } else if (shimmer > -0.35f && shimmer < 1.45f) {
                val peak = 1f - kotlin.math.abs(shimmer - 0.55f).coerceIn(0f, 0.9f) / 0.9f
                (0.28f * glow * peak * shellAlpha).coerceIn(0f, 0.32f)
            } else {
                val baseAura = if (glassStyle == GlassStyle.AURORA_NEON) 0.18f else 0.08f
                (baseAura * glow * shellAlpha).coerceIn(0f, 0.22f)
            }
            if (auraAlpha > 0.01f) {
                drawRoundRect(
                    color = auraColor.copy(alpha = auraAlpha),
                    topLeft = Offset(left - 2.dp.toPx(), top - 1.5.dp.toPx()),
                    size = Size(curW + 4.dp.toPx(), curH + 3.dp.toPx()),
                    cornerRadius = CornerRadius(curR + 2.dp.toPx(), curR + 2.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            val isSteadyAlpha = shellAlpha >= 0.995f
            clipPath(clipPathObj) {
                // 1. Deep custom-colored glass body (zero stop-array allocation in steady state!)
                val bodyStops = if (isSteadyAlpha) {
                    steadyBodyStops
                } else {
                    arrayOf(
                        0.0f to topTint.copy(alpha = topTint.alpha * shellAlpha),
                        0.38f to midCore.copy(alpha = midCore.alpha * shellAlpha),
                        1.0f to bottomCore.copy(alpha = bottomCore.alpha * shellAlpha)
                    )
                }
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = bodyStops,
                        startY = top,
                        endY = top + curH
                    ),
                    topLeft = Offset(left, top),
                    size = Size(curW, curH)
                )

                // 2. Top curved specular liquid glass sheen + style-accurate bottom bounce
                val sheenStops = if (isSteadyAlpha) {
                    steadySheenStops
                } else {
                    val g = glow.coerceAtLeast(0.25f)
                    val midAlpha = if (topSheenAlpha <= 0.001f) 0f else 0.04f * g * shellAlpha
                    arrayOf(
                        0.0f to Color.White.copy(alpha = topSheenAlpha * g * shellAlpha),
                        0.24f to Color.White.copy(alpha = midAlpha),
                        0.58f to Color.Transparent,
                        1.0f to bottomSheenBase.copy(alpha = bottomSheenBase.alpha * shellAlpha)
                    )
                }
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = sheenStops,
                        startY = top,
                        endY = top + curH
                    ),
                    topLeft = Offset(left, top),
                    size = Size(curW, curH)
                )

                // 3. Draw inner UI cleanly clipped inside the morphing Liquid Glass boundary
                this@drawWithContent.drawContent()

                // 4. Prismatic diagonal liquid glass light-wave sweep on glass styles (skip on crisp Editorial/Minimal!)
                if (cardStyle != ExpandedCardStyle.EDITORIAL_MONO &&
                    cardStyle != ExpandedCardStyle.MINIMAL_FLAT &&
                    shimmer > -0.38f &&
                    shimmer < 1.48f
                ) {
                    val sweepW = curW * 0.46f
                    val sweepStart = left + curW * shimmer - sweepW * 0.5f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.22f * glow.coerceAtLeast(0.25f) * shellAlpha),
                                auraColor.copy(alpha = 0.20f * glow * shellAlpha),
                                Color.Transparent
                            ),
                            start = Offset(sweepStart, top),
                            end = Offset(sweepStart + sweepW, top + curH)
                        ),
                        topLeft = Offset(left, top),
                        size = Size(curW, curH)
                    )
                }
            }

            // 5. Razor-crisp undistorted Liquid Glass / Editorial rim border (respects glow == 0% in every style!)
            if (glow > 0.01f) {
                val strokeDp = when (cardStyle) {
                    ExpandedCardStyle.MINIMAL_FLAT -> 0.85.dp
                    ExpandedCardStyle.NEON_STUDIO -> 1.5.dp
                    else -> 1.25.dp
                }
                val effBorderColors = if (isSteadyAlpha) {
                    borderColors
                } else {
                    borderColors.map { it.copy(alpha = it.alpha * shellAlpha) }
                }
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = effBorderColors,
                        start = Offset(left, top),
                        end = Offset(left + curW, top + curH)
                    ),
                    topLeft = Offset(left, top),
                    size = Size(curW, curH),
                    cornerRadius = CornerRadius(curR, curR),
                    style = Stroke(width = strokeDp.toPx())
                )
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
    if (cardStyle == ExpandedCardStyle.EDITORIAL_MONO) {
        val solidAlpha = if (clampedAlpha >= 0.90f) 1.0f else clampedAlpha
        val c = baseUserColor.copy(alpha = solidAlpha)
        return Triple(c, c, c)
    }
    if (cardStyle == ExpandedCardStyle.MINIMAL_FLAT) {
        val solidAlpha = if (clampedAlpha >= 0.90f) 1.0f else clampedAlpha
        val c = baseUserColor.copy(alpha = solidAlpha)
        return Triple(c, c, c)
    }
    return when (glassStyle) {
        GlassStyle.CRYSTAL_FROST -> {
            val frostAlpha = (clampedAlpha * 0.74f).coerceIn(0.30f, 0.84f)
            val topTint = lerp(baseUserColor, Color(0xFFE0F2FE), 0.34f).copy(alpha = (frostAlpha + 0.08f).coerceAtMost(0.92f))
            val midCore = lerp(baseUserColor, Color(0xFFBAE6FD), 0.22f).copy(alpha = frostAlpha)
            val bottomCore = lerp(baseUserColor, Color(0xFF0F172A), 0.16f).copy(alpha = (frostAlpha + 0.06f).coerceAtMost(0.90f))
            Triple(topTint, midCore, bottomCore)
        }
        GlassStyle.AURORA_NEON -> {
            val topTint = lerp(baseUserColor, Color(0xFF312E81), 0.36f).copy(alpha = clampedAlpha)
            val midCore = lerp(baseUserColor, Color(0xFF1E1B4B), 0.24f).copy(alpha = (clampedAlpha + 0.04f).coerceAtMost(0.99f))
            val bottomCore = lerp(baseUserColor, Color(0xFF4C1D95), 0.28f).copy(alpha = clampedAlpha)
            Triple(topTint, midCore, bottomCore)
        }
        GlassStyle.OBSIDIAN_DARK -> {
            val solidAlpha = if (clampedAlpha >= 0.90f) 1.0f else clampedAlpha
            val c = baseUserColor.copy(alpha = solidAlpha)
            Triple(c, c, c)
        }
        GlassStyle.DYNAMIC_AUTO -> {
            val solidAlpha = if (clampedAlpha >= 0.90f) 1.0f else clampedAlpha
            val c = baseUserColor.copy(alpha = solidAlpha)
            Triple(c, c, c)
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
    if (cardStyle == ExpandedCardStyle.EDITORIAL_MONO ||
        cardStyle == ExpandedCardStyle.MINIMAL_FLAT ||
        glassStyle == GlassStyle.OBSIDIAN_DARK ||
        (baseUserColor == Color.Black && glassStyle == GlassStyle.DYNAMIC_AUTO)
    ) {
        return Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                1.0f to Color.Transparent
            )
        )
    }
    val isLightBg = baseUserColor.luminance() > 0.55f
    val isNeutralGlass = animatedAccent == Color.White
    val topHighlight = when (glassStyle) {
        GlassStyle.CRYSTAL_FROST -> Color.White.copy(alpha = 0.38f * glow.coerceAtLeast(0.30f))
        GlassStyle.OBSIDIAN_DARK -> Color.White.copy(alpha = (if (isLightBg) 0.30f else 0.14f) * glow.coerceAtLeast(0.25f))
        else -> Color.White.copy(alpha = (if (isLightBg) 0.35f else 0.18f) * glow.coerceAtLeast(0.25f))
    }
    val bottomTint = when {
        cardStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.22f * glow.coerceAtLeast(0.5f))
        glassStyle == GlassStyle.OBSIDIAN_DARK -> Color.White.copy(alpha = 0.04f * glow)
        glassStyle == GlassStyle.CRYSTAL_FROST -> Color(0xFFBAE6FD).copy(alpha = 0.22f * glow)
        glassStyle == GlassStyle.AURORA_NEON -> Color(0xFFA855F7).copy(alpha = 0.24f * glow)
        isNeutralGlass -> Color.White.copy(alpha = 0.04f * glow)
        else -> animatedAccent.copy(alpha = 0.14f * glow)
    }
    return Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to topHighlight,
            0.22f to Color.White.copy(alpha = 0.03f * glow.coerceAtLeast(0.25f)),
            0.55f to Color.Transparent,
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
        // Uniform full-perimeter coloring without any washed-out middle stop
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
                baseRim.copy(alpha = 0.92f * glow),
                baseRim.copy(alpha = 0.68f * glow),
                baseRim.copy(alpha = 0.88f * glow)
            )
        }
        ExpandedCardStyle.MINIMAL_FLAT -> {
            return listOf(
                Color.White.copy(alpha = 0.24f * glow),
                Color.White.copy(alpha = 0.14f * glow),
                Color.White.copy(alpha = 0.24f * glow)
            )
        }
        ExpandedCardStyle.NEON_STUDIO -> {
            return listOf(
                Color(0xFF60A5FA).copy(alpha = 0.98f * glow),
                Color(0xFF818CF8).copy(alpha = 0.88f * glow),
                Color(0xFF38BDF8).copy(alpha = 0.94f * glow)
            )
        }
        else -> Unit
    }
    return when (glassStyle) {
        GlassStyle.AURORA_NEON -> listOf(
            Color(0xFF38BDF8).copy(alpha = 0.94f * glow),
            Color(0xFFA855F7).copy(alpha = 0.82f * glow),
            Color(0xFFEC4899).copy(alpha = 0.86f * glow)
        )
        GlassStyle.CRYSTAL_FROST -> listOf(
            Color.White.copy(alpha = 0.92f * glow),
            Color(0xFFBAE6FD).copy(alpha = 0.58f * glow),
            Color.White.copy(alpha = 0.78f * glow)
        )
        GlassStyle.OBSIDIAN_DARK -> listOf(
            Color.White.copy(alpha = 0.42f * glow),
            Color.White.copy(alpha = 0.12f * glow),
            Color.White.copy(alpha = 0.26f * glow)
        )
        GlassStyle.DYNAMIC_AUTO -> if (animatedAccent == Color.White) {
            listOf(
                Color.White.copy(alpha = 0.48f * glow),
                Color.White.copy(alpha = 0.15f * glow),
                Color.White.copy(alpha = 0.30f * glow)
            )
        } else {
            listOf(
                animatedAccent.copy(alpha = 0.86f * glow),
                Color.White.copy(alpha = 0.44f * glow),
                animatedAccent.copy(alpha = 0.78f * glow)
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
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(920, easing = LinearEasing), RepeatMode.Restart),
        label = "wavePhase"
    )
    val p1 = transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(460, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val p2 = transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val p3 = transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3"
    )
    val p4 = transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b4"
    )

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
                val vals = floatArrayOf(p1.value, p2.value, p3.value, p4.value)
                vals.forEachIndexed { idx, v ->
                    val h = size.height * v.coerceIn(0.2f, 1f)
                    drawRoundRect(color, Offset((barW + gap) * idx, (size.height - h) * 0.5f), Size(barW, h), radius)
                }
            }
            MusicWaveStyle.SLENDER_EQ -> {
                val barW = 1.5.dp.toPx()
                val gap = 2.6.dp.toPx()
                val radius = CornerRadius(barW * 0.5f, barW * 0.5f)
                val mid = (p1.value + p3.value) * 0.5f
                val vals = floatArrayOf(p1.value, p2.value, p3.value, p4.value, mid)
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
                val topPath = Path()
                for (i in 0..steps) {
                    val x = dx * i
                    val t = i.toFloat() / steps
                    val env = sin(t * PI).toFloat()
                    val y = midY - sin(phase.value + t * 2.2f * PI.toFloat()) * amp * env
                    if (i == 0) topPath.moveTo(x, y) else topPath.lineTo(x, y)
                }
                drawPath(
                    path = topPath,
                    color = color,
                    style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            MusicWaveStyle.FLOATING_DOTS -> {
                val r = 1.7.dp.toPx()
                val step = size.width / 4f
                val midY = size.height * 0.5f
                val maxSwing = (size.height * 0.34f).coerceAtLeast(1f)
                val vals = floatArrayOf(p1.value, p2.value, p3.value, p4.value)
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
                val t = (phase.value / (2.0 * PI).toFloat()).coerceIn(0f, 1f)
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
    if (settings.expandedCardOpacity >= 0f) settings.expandedCardOpacity.coerceIn(0.35f, 1.0f) else settings.glassOpacity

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
        isMusicMode && settings.musicOpacity >= 0f -> settings.musicOpacity.coerceIn(0.35f, 1.0f)
        isNotifMode && settings.notifOpacity >= 0f -> settings.notifOpacity.coerceIn(0.35f, 1.0f)
        isIdleMode && settings.idleOpacity >= 0f -> settings.idleOpacity.coerceIn(0.35f, 1.0f)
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
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            style = style,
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
