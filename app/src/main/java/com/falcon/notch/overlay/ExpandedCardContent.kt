package com.falcon.notch.overlay

import android.graphics.Bitmap
import android.media.AudioManager
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.falcon.notch.data.CalibrationPreviewMode
import com.falcon.notch.data.ExpandedCardStyle
import com.falcon.notch.data.IconFrameStyle
import com.falcon.notch.data.NotchSettings
import com.falcon.notch.data.PocketItem
import com.falcon.notch.data.PocketRepository
import com.falcon.notch.state.ExpandedPanel
import com.falcon.notch.state.IslandActivity
import com.falcon.notch.state.IslandSnapshot
import com.falcon.notch.state.IslandStateEngine
import com.falcon.notch.state.SystemPopupKind
import com.falcon.notch.ui.i18n.LocalStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private val LocalCardPrimaryFg = compositionLocalOf { Color.White }
private val LocalCardMutedFg = compositionLocalOf { Color(0xFFD2D8E2) }

@Composable
fun ExpandedCardContent(
    snapshot: IslandSnapshot,
    settings: NotchSettings,
    pocketItems: List<PocketItem>,
    engine: IslandStateEngine,
    pocketRepository: PocketRepository,
    isCardVisible: Boolean = true
) {
    val strings = LocalStrings.current
    val style = settings.expandedCardStyle
    val scale = settings.expandedHeightScale.coerceIn(0.75f, 1.45f)
    val isEditorial = style == ExpandedCardStyle.EDITORIAL_MONO
    val isMinimal = style == ExpandedCardStyle.MINIMAL_FLAT
    val isNeon = style == ExpandedCardStyle.NEON_STUDIO
    val cardBgArgb = resolveExpandedCardBgColor(settings)
    val primaryFg = if (settings.expandedCardTextColor != 0L) {
        Color(settings.expandedCardTextColor)
    } else {
        cardForegroundColor(cardBgArgb)
    }
    val mutedFg = if (settings.expandedCardTextColor != 0L) {
        Color(settings.expandedCardTextColor).copy(alpha = 0.72f)
    } else {
        cardMutedForegroundColor(cardBgArgb)
    }
    val isLightCard = Color(cardBgArgb).luminance() > 0.52f
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Compute exact top clearance (FalconExpandedOverlayRoot already applies padX=8dp, padY=6dp inside the rim)
    val baseTopClearance = (snapshot.cutoutBottomDp - settings.offsetY).coerceIn(8f, 38f)
    val topClearanceDp = (baseTopClearance + (scale - 1f) * 14f).coerceIn(6f, 48f).dp
    val sidePaddingDp = (14f * scale.coerceIn(0.90f, 1.18f)).coerceIn(13f, 18f).dp
    val cornerSafeBottom = (settings.expandedCornerRadius.coerceIn(10, 36) * 0.44f).coerceIn(9f, 16f)
    val bottomPaddingDp = if (settings.expandedShowBottomHandle) {
        (8f * scale).coerceIn(6f, 14f).dp
    } else {
        maxOf(12f * scale, cornerSafeBottom).coerceIn(11f, 18f).dp
    }
    val showHeaderRow = settings.expandedShowTopBar || settings.expandedShowQuickActions

    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val expandedTopOffsetDp = maxOf(settings.offsetY, snapshot.cutoutBottomDp + 4f)
    val shellMaxHeightDp = (screenHeightDp - expandedTopOffsetDp - 36f - settings.expandedContentOffsetY.coerceAtLeast(0f))
        .coerceAtLeast(248f)
    val fixedChromeDp =
        topClearanceDp.value +
        bottomPaddingDp.value +
        (if (showHeaderRow) 50f * scale.coerceIn(0.9f, 1.15f) else 0f) +
        (if (settings.expandedShowBottomHandle) 34f else 0f)
    val availablePanelMaxDp = (shellMaxHeightDp - fixedChromeDp).coerceIn(160f, 740f)

    CompositionLocalProvider(
        LocalCardPrimaryFg provides primaryFg,
        LocalCardMutedFg provides mutedFg
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .offset(
                x = settings.expandedContentOffsetX.dp,
                y = settings.expandedContentOffsetY.dp
            )
            .padding(
                start = sidePaddingDp,
                end = sidePaddingDp,
                top = topClearanceDp,
                bottom = bottomPaddingDp
            ),
        verticalArrangement = Arrangement.spacedBy((10f * scale).coerceIn(6f, 16f).dp)
    ) {
        // Top mini tab bar + flashlight & close actions + top-right ringer status badge!
        if (showHeaderRow) {
            val ringerSize = (32f * scale.coerceIn(0.95f, 1.15f)).dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isRtl) {
                    RingerStatusBadge(
                        ringerMode = snapshot.ringerMode,
                        cardStyle = style,
                        isLightCard = isLightCard,
                        size = ringerSize,
                        frameStyle = settings.expandedIconFrameStyle
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (settings.expandedShowTopBar) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .padding(end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        MiniGlassChip(
                            label = strings.tabActivity,
                            selected = snapshot.expandedPanel == ExpandedPanel.ACTIVE_CONTENT,
                            cardStyle = style,
                            onClick = { engine.switchExpandedPanel(ExpandedPanel.ACTIVE_CONTENT) }
                        )
                        if (snapshot.recentNotifications.isNotEmpty()) {
                            MiniGlassChip(
                                label = "${strings.tabAlerts} (${snapshot.recentNotifications.size})",
                                selected = snapshot.expandedPanel == ExpandedPanel.NOTIFICATIONS,
                                cardStyle = style,
                                badgeDotColor = Color(0xFFEF4444),
                                onClick = { engine.switchExpandedPanel(ExpandedPanel.NOTIFICATIONS) }
                            )
                        }
                        if (settings.enablePocket) {
                            MiniGlassChip(
                                label = strings.tabPocket,
                                selected = snapshot.expandedPanel == ExpandedPanel.POCKET,
                                cardStyle = style,
                                onClick = { engine.switchExpandedPanel(ExpandedPanel.POCKET) }
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                if (settings.expandedShowQuickActions) {
                    val actionSize = (36f * scale.coerceIn(0.95f, 1.15f)).dp
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val isFramelessBtn = settings.expandedIconFrameStyle == IconFrameStyle.FRAMELESS
                        val actionShape = expandedFrameShape(settings.expandedIconFrameStyle, fallbackCircle = true)
                        val flashBg = when {
                            isFramelessBtn -> Color.Transparent
                            snapshot.isFlashlightOn -> Color(0xFFF59E0B).copy(alpha = if (isEditorial) 0.16f else 0.28f)
                            isEditorial || isMinimal -> Color.Transparent
                            isNeon -> Color(0xFF60A5FA).copy(alpha = 0.14f)
                            else -> primaryFg.copy(alpha = 0.11f)
                        }
                        val flashBorder = when {
                            isFramelessBtn -> Color.Transparent
                            snapshot.isFlashlightOn -> Color(0xFFF59E0B)
                            settings.expandedIconFrameStyle == IconFrameStyle.OUTLINE_GLOW -> Color(0xFF60A5FA)
                            isEditorial -> primaryFg.copy(alpha = 0.30f)
                            isNeon -> Color(0xFF60A5FA).copy(alpha = 0.65f)
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .size(actionSize)
                                .clip(actionShape)
                                .background(flashBg)
                                .then(
                                    if (flashBorder != Color.Transparent) {
                                        Modifier.border(1.dp, flashBorder, actionShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { engine.systemBridge?.toggleFlashlight() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (snapshot.isFlashlightOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                contentDescription = strings.flashlightBtn,
                                tint = if (snapshot.isFlashlightOn) Color(0xFFFBBF24) else primaryFg,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        val closeBg = when {
                            isFramelessBtn -> Color.Transparent
                            isEditorial || isMinimal -> Color.Transparent
                            isNeon -> Color(0xFF60A5FA).copy(alpha = 0.14f)
                            else -> primaryFg.copy(alpha = 0.11f)
                        }
                        val closeBorder = when {
                            isFramelessBtn -> Color.Transparent
                            settings.expandedIconFrameStyle == IconFrameStyle.OUTLINE_GLOW -> primaryFg.copy(alpha = 0.65f)
                            isEditorial -> primaryFg.copy(alpha = 0.30f)
                            isNeon -> Color(0xFF60A5FA).copy(alpha = 0.65f)
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .size(actionSize)
                                .clip(actionShape)
                                .background(closeBg)
                                .then(
                                    if (closeBorder != Color.Transparent) {
                                        Modifier.border(1.dp, closeBorder, actionShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        engine.systemBridge?.triggerHaptic(false)
                                        engine.collapse()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.closeBtn,
                                tint = primaryFg,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (!isRtl) {
                    Spacer(Modifier.width(6.dp))
                    RingerStatusBadge(
                        ringerMode = snapshot.ringerMode,
                        cardStyle = style,
                        isLightCard = isLightCard,
                        size = ringerSize,
                        frameStyle = settings.expandedIconFrameStyle
                    )
                }
            }

            if (isEditorial || isMinimal) {
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = primaryFg.copy(alpha = 0.14f)
                )
            }
        }

        // Main Expanded Body
        when (snapshot.expandedPanel) {
            ExpandedPanel.NOTIFICATIONS -> NotificationsHistoryBody(
                notifications = snapshot.recentNotifications,
                settings = settings,
                engine = engine,
                availablePanelMaxDp = availablePanelMaxDp
            )
            ExpandedPanel.POCKET -> PocketExpandedBody(
                items = pocketItems,
                cardStyle = style,
                settings = settings,
                engine = engine,
                pocketRepository = pocketRepository,
                availablePanelMaxDp = availablePanelMaxDp
            )
            ExpandedPanel.TIMER_LAUNCHER,
            ExpandedPanel.ACTIVE_CONTENT -> {
                if (snapshot.isCalibrationPreview) {
                    ExpandedCardPreviewContent(
                        settings = settings,
                        isAr = isRtl,
                        previewKind = snapshot.calibrationCardSampleKind,
                        embeddedInOverlay = true,
                        livePlayingOverride = isCardVisible
                    )
                } else when (val act = snapshot.primaryActivity) {
                    is IslandActivity.IncomingNotification -> {
                        if (snapshot.recentNotifications.size > 1) {
                            NotificationsHistoryBody(
                                notifications = snapshot.recentNotifications,
                                settings = settings,
                                engine = engine,
                                availablePanelMaxDp = availablePanelMaxDp
                            )
                        } else {
                            NotificationExpandedBody(
                                notif = act,
                                settings = settings,
                                engine = engine,
                                showDismissBtn = true,
                                maxMsgScrollH = (availablePanelMaxDp - 120f).coerceIn(160f, 400f).dp
                            )
                        }
                    }
                    is IslandActivity.MusicSession -> MusicExpandedBody(
                        music = act,
                        settings = settings,
                        recentNotifications = snapshot.recentNotifications,
                        engine = engine,
                        isCardVisible = isCardVisible
                    )
                    is IslandActivity.ActiveCall -> CallExpandedBody(act, style, settings, engine, showArtwork = settings.expandedShowArtwork, isCardVisible = isCardVisible)
                    is IslandActivity.TimerActivity -> TimerExpandedBody(act, style, settings, engine)
                    is IslandActivity.DownloadActivity -> DownloadExpandedBody(act, style, settings, engine, showArtwork = settings.expandedShowArtwork)
                    is IslandActivity.NavigationActivity -> NavigationExpandedBody(act, style, settings, engine, showArtwork = settings.expandedShowArtwork)
                    is IslandActivity.SystemPopup -> SystemPopupExpandedBody(act, style, settings)
                    is IslandActivity.NetSpeedActivity -> NetSpeedExpandedBody(act, style)
                    null -> {
                        val bgMusic = snapshot.backgroundMusic
                        when {
                            bgMusic != null && settings.enableMusic -> MusicExpandedBody(
                                music = bgMusic,
                                settings = settings,
                                recentNotifications = snapshot.recentNotifications,
                                engine = engine,
                                isCardVisible = isCardVisible
                            )
                            snapshot.recentNotifications.isNotEmpty() -> NotificationsHistoryBody(
                                notifications = snapshot.recentNotifications,
                                settings = settings,
                                engine = engine,
                                availablePanelMaxDp = availablePanelMaxDp
                            )
                            else -> NotificationsHistoryBody(
                                notifications = emptyList(),
                                settings = settings,
                                engine = engine,
                                availablePanelMaxDp = availablePanelMaxDp
                            )
                        }
                    }
                }
            }
        }

        // Dedicated bottom swipe-up handle with comfortable ~24dp hit height so collapsing is effortless
        if (settings.expandedShowBottomHandle) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var dragY = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dragY += dragAmount
                                if (dragY < -20f) {
                                    engine.collapse()
                                }
                            }
                        )
                    }
                    .clickable { engine.collapse() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isNeon) Color(0xFF60A5FA).copy(alpha = 0.50f)
                            else primaryFg.copy(alpha = 0.30f)
                        )
                )
            }
        }
    }
    }
}

@Composable
private fun MiniGlassChip(
    label: String,
    selected: Boolean,
    cardStyle: ExpandedCardStyle = ExpandedCardStyle.EDITORIAL_MONO,
    badgeDotColor: Color? = null,
    onClick: () -> Unit
) {
    val primaryFg = LocalCardPrimaryFg.current
    val mutedFg = LocalCardMutedFg.current
    val isLightCard = primaryFg.red < 0.4f && primaryFg.green < 0.4f && primaryFg.blue < 0.4f
    val headerShape = RoundedCornerShape(8.dp)
    val bgColor = when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> if (selected) primaryFg.copy(alpha = 0.18f) else primaryFg.copy(alpha = 0.08f)
        ExpandedCardStyle.MINIMAL_FLAT -> if (selected) primaryFg.copy(alpha = 0.17f) else primaryFg.copy(alpha = 0.08f)
        ExpandedCardStyle.NEON_STUDIO -> if (selected) Color(0xFF60A5FA).copy(alpha = 0.28f) else primaryFg.copy(alpha = 0.09f)
        ExpandedCardStyle.LIQUID_GLASS -> if (selected) Color(0xFF38BDF8).copy(alpha = 0.28f) else (if (isLightCard) Color.White.copy(alpha = 0.38f) else Color(0xFF0A0F1A).copy(alpha = 0.26f))
    }
    val borderColor = when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> if (selected) primaryFg.copy(alpha = 0.85f) else primaryFg.copy(alpha = 0.28f)
        ExpandedCardStyle.MINIMAL_FLAT -> if (selected) Color(0xFF38BDF8).copy(alpha = 0.78f) else primaryFg.copy(alpha = 0.20f)
        ExpandedCardStyle.NEON_STUDIO -> if (selected) Color(0xFF60A5FA) else Color(0xFF60A5FA).copy(alpha = 0.34f)
        ExpandedCardStyle.LIQUID_GLASS -> if (selected) Color(0xFF38BDF8).copy(alpha = 0.86f) else primaryFg.copy(alpha = 0.20f)
    }
    val borderW = if (selected) 1.15.dp else 0.8.dp
    val textColor = when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> if (selected) primaryFg else mutedFg
        ExpandedCardStyle.MINIMAL_FLAT -> if (selected) primaryFg else mutedFg
        ExpandedCardStyle.NEON_STUDIO -> if (selected) (if (isLightCard) Color(0xFF1D4ED8) else Color(0xFFF0F9FF)) else mutedFg
        ExpandedCardStyle.LIQUID_GLASS -> if (selected) (if (isLightCard) Color(0xFF0369A1) else Color.White) else primaryFg.copy(alpha = 0.88f)
    }
    val underlineColor = when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> if (isLightCard) Color(0xFF2563EB) else Color(0xFF60A5FA)
        ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA)
        else -> Color(0xFF38BDF8)
    }

    Box(
        modifier = Modifier
            .clip(headerShape)
            .background(bgColor)
            .border(width = borderW, color = borderColor, shape = headerShape)
            .drawBehind {
                if (selected) {
                    val inset = 6.dp.toPx()
                    val barW = (size.width - inset * 2f).coerceAtLeast(8.dp.toPx())
                    val barH = 2.dp.toPx()
                    drawRoundRect(
                        color = underlineColor,
                        topLeft = Offset((size.width - barW) * 0.5f, size.height - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f)
                    )
                }
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (badgeDotColor != null && !selected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(badgeDotColor)
                )
            }
            Text(
                text = label,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                style = TextStyle(shadow = glassTextShadowFor(textColor)),
                maxLines = 1
            )
        }
    }
}

/**
 * Icon-only top-right phone ringer mode indicator with distinct per-state color
 * (Green = Normal Sound, Amber = Vibrate, Red = Silent).
 */
private fun expandedFrameShape(style: IconFrameStyle, fallbackCircle: Boolean = false) = when (style) {
    IconFrameStyle.FRAMELESS -> RoundedCornerShape(0.dp)
    IconFrameStyle.CIRCLE, IconFrameStyle.OUTLINE_GLOW -> CircleShape
    IconFrameStyle.SQUIRCLE -> RoundedCornerShape(28)
    IconFrameStyle.CAPSULE -> if (fallbackCircle) CircleShape else RoundedCornerShape(50)
}

@Composable
private fun RingerStatusBadge(
    ringerMode: Int,
    cardStyle: ExpandedCardStyle,
    isLightCard: Boolean,
    size: Dp,
    frameStyle: IconFrameStyle = IconFrameStyle.CIRCLE
) {
    val blueTint = if (isLightCard) Color(0xFF2563EB) else Color(0xFF60A5FA)
    val (icon, tint) = when (ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.NotificationsOff to blueTint
        AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration to blueTint
        else -> Icons.Rounded.NotificationsActive to blueTint
    }
    val isMinimalOrEditorial = cardStyle == ExpandedCardStyle.EDITORIAL_MONO ||
        cardStyle == ExpandedCardStyle.MINIMAL_FLAT
    val shape = expandedFrameShape(frameStyle, fallbackCircle = true)
    Box(
        modifier = when (frameStyle) {
            IconFrameStyle.FRAMELESS -> Modifier.size(size)
            IconFrameStyle.OUTLINE_GLOW -> Modifier
                .size(size)
                .clip(shape)
                .border(1.25.dp, tint.copy(alpha = 0.85f), shape)
            else -> Modifier
                .size(size)
                .clip(shape)
                .background(tint.copy(alpha = if (isMinimalOrEditorial) 0.14f else 0.18f))
                .border(1.dp, tint.copy(alpha = 0.62f), shape)
        },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size((size.value * 0.50f).coerceIn(14f, 19f).dp)
        )
    }
}

/**
 * Sleek always-LTR custom seekbar for Expanded Card (replaces chunky Material3 vertical-stick Slider!).
 */
@Composable
private fun CardSeekBar(
    fraction: Float,
    activeColor: Color,
    trackColor: Color,
    thumbColor: Color,
    thinTrack: Boolean = false,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val clamped = fraction.coerceIn(0f, 1f)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(Unit) {
                    val thumbR = 6.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val usable = (size.width.toFloat() - thumbR * 2f).coerceAtLeast(1f)
                        latestOnChange(((down.position.x - thumbR) / usable).coerceIn(0f, 1f))
                        drag(down.id) { change ->
                            change.consume()
                            latestOnChange(((change.position.x - thumbR) / usable).coerceIn(0f, 1f))
                        }
                        latestOnFinished()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val thumbR = (if (thinTrack) 5.dp else 6.dp).toPx()
                val trackH = (if (thinTrack) 2.5.dp else 3.8.dp).toPx()
                val cy = size.height * 0.5f
                val startX = thumbR
                val endX = (size.width - thumbR).coerceAtLeast(startX + 1f)
                val w = endX - startX
                val curX = startX + w * clamped

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(startX, cy - trackH * 0.5f),
                    size = Size(w, trackH),
                    cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                )
                if (curX > startX) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(startX, cy - trackH * 0.5f),
                        size = Size(curX - startX, trackH),
                        cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                    )
                }
                drawCircle(
                    color = thumbColor,
                    radius = thumbR,
                    center = Offset(curX, cy)
                )
            }
        }
    }
}

/**
 * Live interactive in-app preview of the Expanded Notch Card (honors EVERY size, style & visibility setting!).
 */
@Composable
fun ExpandedCardPreviewContent(
    settings: NotchSettings,
    isAr: Boolean,
    previewKind: Int = 0,
    embeddedInOverlay: Boolean = false,
    livePlayingOverride: Boolean = false
) {
    val style = settings.expandedCardStyle
    val scale = settings.expandedHeightScale.coerceIn(0.75f, 1.45f)
    val isEditorial = style == ExpandedCardStyle.EDITORIAL_MONO
    val isMinimal = style == ExpandedCardStyle.MINIMAL_FLAT
    val isNeon = style == ExpandedCardStyle.NEON_STUDIO
    val cardBgArgb = resolveExpandedCardBgColor(settings)
    val primaryFg = if (settings.expandedCardTextColor != 0L) {
        Color(settings.expandedCardTextColor)
    } else {
        cardForegroundColor(cardBgArgb)
    }
    val mutedFg = if (settings.expandedCardTextColor != 0L) {
        Color(settings.expandedCardTextColor).copy(alpha = 0.72f)
    } else {
        cardMutedForegroundColor(cardBgArgb)
    }
    val isLightCard = Color(cardBgArgb).luminance() > 0.52f
    val accent = when {
        isEditorial -> primaryFg
        isNeon -> if (isLightCard) Color(0xFF2563EB) else Color(0xFF60A5FA)
        else -> if (isLightCard) Color(0xFF0284C7) else Color(0xFF38BDF8)
    }
    val previewNotifAccent = if (settings.notifAccentColor != 0L) Color(settings.notifAccentColor) else accent
    val previewMusicAccent = if (settings.musicAccentColor != 0L) Color(settings.musicAccentColor) else accent
    val previewMusicText = if (settings.musicTextColor != 0L) Color(settings.musicTextColor) else primaryFg
    val previewMusicWave = resolveMusicWaveColor(settings)
    var previewPlaying by remember(livePlayingOverride) { mutableStateOf(livePlayingOverride) }
    var previewFrac by remember { mutableFloatStateOf(0.36f) }

    val showHeaderRow = !embeddedInOverlay && (settings.expandedShowTopBar || settings.expandedShowQuickActions)
    val artSize = (48f * scale).coerceIn(34f, 64f).dp
    val playSize = (42f * scale).coerceIn(34f, 54f).dp
    val rootMod = if (embeddedInOverlay) {
        Modifier.fillMaxWidth()
    } else {
        Modifier
            .fillMaxWidth()
            .offset(x = settings.expandedContentOffsetX.dp, y = settings.expandedContentOffsetY.dp)
            .heightIn(min = (114f * scale).coerceIn(88f, 220f).dp)
            .padding(
                horizontal = (14f * scale.coerceIn(0.85f, 1.15f)).dp,
                vertical = (11f * scale).coerceIn(7f, 18f).dp
            )
    }

    CompositionLocalProvider(
        LocalCardPrimaryFg provides primaryFg,
        LocalCardMutedFg provides mutedFg
    ) {
        Column(
            modifier = rootMod,
            verticalArrangement = Arrangement.spacedBy((9f * scale).coerceIn(5f, 15f).dp)
        ) {
            if (showHeaderRow) {
                val isPreviewRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                val ringerPreviewSize = (28f * scale.coerceIn(0.85f, 1.12f)).dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (isPreviewRtl) {
                        RingerStatusBadge(
                            ringerMode = AudioManager.RINGER_MODE_NORMAL,
                            cardStyle = style,
                            isLightCard = isLightCard,
                            size = ringerPreviewSize,
                            frameStyle = settings.expandedIconFrameStyle
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    if (settings.expandedShowTopBar) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            MiniGlassChip(label = if (isAr) "الحدث" else "Live", selected = previewKind != 4, cardStyle = style) {}
                            if (settings.enablePocket) {
                                MiniGlassChip(label = if (isAr) "الجيب" else "Pocket", selected = previewKind == 4, cardStyle = style) {}
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (settings.expandedShowQuickActions) {
                        val actionSize = (28f * scale.coerceIn(0.85f, 1.12f)).dp
                        val isFramelessBtn = settings.expandedIconFrameStyle == IconFrameStyle.FRAMELESS
                        val btnShape = expandedFrameShape(settings.expandedIconFrameStyle, fallbackCircle = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val bg = when {
                                isFramelessBtn -> Color.Transparent
                                isEditorial || isMinimal -> Color.Transparent
                                isNeon -> Color(0xFF60A5FA).copy(alpha = 0.14f)
                                else -> primaryFg.copy(alpha = 0.11f)
                            }
                            val stroke = when {
                                isFramelessBtn -> Color.Transparent
                                settings.expandedIconFrameStyle == IconFrameStyle.OUTLINE_GLOW -> Color(0xFF60A5FA)
                                isEditorial -> primaryFg.copy(alpha = 0.30f)
                                isNeon -> Color(0xFF60A5FA).copy(alpha = 0.65f)
                                else -> Color.Transparent
                            }
                            listOf(Icons.Rounded.FlashlightOff, Icons.Rounded.Close).forEach { ic ->
                                Box(
                                    modifier = Modifier
                                        .size(actionSize)
                                        .clip(btnShape)
                                        .background(bg)
                                        .then(if (stroke != Color.Transparent) Modifier.border(1.dp, stroke, btnShape) else Modifier),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(ic, contentDescription = null, tint = primaryFg, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                    if (!isPreviewRtl) {
                        Spacer(Modifier.width(6.dp))
                        RingerStatusBadge(
                            ringerMode = AudioManager.RINGER_MODE_NORMAL,
                            cardStyle = style,
                            isLightCard = isLightCard,
                            size = ringerPreviewSize,
                            frameStyle = settings.expandedIconFrameStyle
                        )
                    }
                }
                if (isEditorial || isMinimal) {
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = primaryFg.copy(alpha = 0.14f)
                    )
                }
            }

            when (previewKind) {
                1 -> {
                    // Notification + Quick Reply live preview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (settings.expandedShowArtwork) {
                            NotchIconContainer(
                                frameStyle = settings.notifIconFrameStyle,
                                size = artSize,
                                accentColor = previewNotifAccent
                            ) {
                                Icon(
                                    imageVector = resolveAlertIconVector(settings.alertIconStyle),
                                    contentDescription = null,
                                    tint = previewNotifAccent,
                                    modifier = Modifier.size((22f * scale).coerceIn(16f, 28f).dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAr) "واتساب" else "WhatsApp",
                                color = previewNotifAccent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            NotchMarqueeText(
                                text = if (isAr) "أحمد مصطفى" else "Alex Mercer",
                                color = primaryFg,
                                fontSize = (13.5f * scale.coerceIn(0.88f, 1.15f)).sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isAr) "وصلت؟ أنا قدام البوابة دلوقتي" else "Hey! Just arrived outside the gate.",
                                color = primaryFg.copy(alpha = 0.86f),
                                fontSize = (11.5f * scale.coerceIn(0.88f, 1.12f)).sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (settings.enableQuickReply) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isEditorial) Color.Transparent else primaryFg.copy(alpha = 0.08f))
                                .border(
                                    0.9.dp,
                                    if (isEditorial) primaryFg.copy(alpha = 0.28f) else primaryFg.copy(alpha = 0.18f),
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isAr) "اكتب رداً سريعاً..." else "Type a quick reply...",
                                color = mutedFg,
                                fontSize = 11.5.sp
                            )
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    tint = contrastContentColor(accent),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // Call live preview honoring Call colors!
                    val callTint = if (settings.callAccentColor != 0L) Color(settings.callAccentColor) else Color(0xFF22C55E)
                    val declineTint = if (settings.callDeclineColor != 0L) Color(settings.callDeclineColor) else Color(0xFFEF4444)
                    val callerFg = if (settings.callTextColor != 0L) Color(settings.callTextColor) else primaryFg
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (settings.expandedShowArtwork) {
                                NotchIconContainer(
                                    frameStyle = settings.expandedIconFrameStyle,
                                    size = artSize,
                                    accentColor = callTint
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = null,
                                        tint = callTint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAr) "مكالمة جارية • عينة" else "Active Call • Preview",
                                    color = callTint,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(shadow = glassTextShadowFor(callTint))
                                )
                                Text(
                                    text = if (isAr) "أحمد مصطفى" else "Ahmed Mostafa",
                                    color = callerFg,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(shadow = glassTextShadowFor(callerFg))
                                )
                                Text(
                                    text = "02:45",
                                    color = mutedFg,
                                    style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum", shadow = glassTextShadowFor(mutedFg))
                                )
                            }
                            AudioVisualizerBars(
                                isPlaying = true,
                                color = callTint,
                                barHeightMax = 16.dp,
                                waveStyle = settings.musicWaveStyle
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(declineTint)
                                    .padding(vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.CallEnd, contentDescription = null, tint = contrastContentColor(declineTint), modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (isAr) "إنهاء" else "End", color = contrastContentColor(declineTint), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(callTint)
                                    .padding(vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = null, tint = contrastContentColor(callTint), modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (isAr) "رد" else "Answer", color = contrastContentColor(callTint), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                3 -> {
                    // Timer live preview honoring timerAccentColor!
                    val timerTint = if (settings.timerAccentColor != 0L) Color(settings.timerAccentColor) else Color(0xFFF59E0B)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (settings.expandedShowArtwork) {
                                NotchIconContainer(
                                    frameStyle = settings.expandedIconFrameStyle,
                                    size = artSize,
                                    accentColor = timerTint
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = null,
                                        tint = timerTint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAr) "المؤقت السريع • عينة" else "Focus Timer • Preview",
                                    color = timerTint,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(shadow = glassTextShadowFor(timerTint))
                                )
                                Text(
                                    text = "14:52",
                                    color = primaryFg,
                                    style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum", shadow = glassTextShadowFor(primaryFg))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(timerTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = null, tint = contrastContentColor(timerTint), modifier = Modifier.size(18.dp))
                            }
                        }
                        LinearProgressIndicator(
                            progress = { 0.62f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50)),
                            color = timerTint,
                            trackColor = primaryFg.copy(alpha = 0.16f)
                        )
                    }
                }

                4 -> {
                    // Smart Pocket live preview honoring pocketAccentColor!
                    val pocketTint = if (settings.pocketAccentColor != 0L) Color(settings.pocketAccentColor) else accent
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isEditorial) Color.Transparent else Color(0xFF0A0F1A).copy(alpha = 0.26f))
                            .border(
                                0.9.dp,
                                if (isEditorial) primaryFg.copy(alpha = 0.28f) else primaryFg.copy(alpha = 0.18f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.NoteAlt, contentDescription = null, tint = pocketTint, modifier = Modifier.size(15.dp))
                        Text(
                            text = if (isAr) "أضف ملاحظة سريعة للجيب..." else "Add a quick pocket note...",
                            color = mutedFg,
                            fontSize = 11.5.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(pocketTint)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(if (isAr) "حفظ" else "Save", color = contrastContentColor(pocketTint), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    listOf(
                        true to (if (isAr) "تذكير: مراجعة تصميم النوتش" else "Reminder: Check notch spacing"),
                        false to (if (isAr) "كود التحقق: 482910" else "OTP Code: 482910")
                    ).forEach { (isNote, line) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (isEditorial) Color.Transparent else Color(0xFF0A0F1A).copy(alpha = 0.24f))
                                .border(0.8.dp, primaryFg.copy(alpha = if (isEditorial) 0.22f else 0.14f), RoundedCornerShape(11.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isNote) Icons.Rounded.NoteAlt else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (settings.pocketAccentColor != 0L) pocketTint else if (isNote) Color(0xFFFBBF24) else Color(0xFF60A5FA),
                                modifier = Modifier.size(14.dp)
                            )
                            NotchMarqueeText(
                                text = line,
                                color = primaryFg.copy(alpha = 0.96f),
                                fontSize = 11.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                5 -> {
                    // Navigation / Maps live preview honoring navAccentColor!
                    val navTint = if (settings.navAccentColor != 0L) Color(settings.navAccentColor) else Color(0xFF60A5FA)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (settings.expandedShowArtwork) {
                            NotchIconContainer(
                                frameStyle = settings.expandedIconFrameStyle,
                                size = artSize,
                                accentColor = navTint
                            ) {
                                Icon(
                                    imageVector = navDirectionIcon(com.falcon.notch.state.NavDirection.RIGHT),
                                    contentDescription = null,
                                    tint = navTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAr) "بعد 250 متر" else "In 250 m",
                                color = navTint,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(shadow = glassTextShadowFor(navTint))
                            )
                            Text(
                                text = if (isAr) "اتجه يميناً نحو طريق الكورنيش" else "Turn right onto Corniche Rd",
                                color = primaryFg,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(shadow = glassTextShadowFor(primaryFg))
                            )
                            Text(
                                text = if (isAr) "الوصول خلال 12 دقيقة" else "12 min • 5.4 km",
                                color = mutedFg,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = if (isAr) "فتح" else "Open",
                            color = navTint,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                6 -> {
                    // Download live preview honoring downloadAccentColor!
                    val dlTint = if (settings.downloadAccentColor != 0L) Color(settings.downloadAccentColor) else Color(0xFF22D3EE)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (settings.expandedShowArtwork) {
                                NotchIconContainer(
                                    frameStyle = settings.expandedIconFrameStyle,
                                    size = 36.dp,
                                    accentColor = dlTint
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = dlTint, modifier = Modifier.size(18.dp))
                                }
                            }
                            NotchMarqueeText(
                                text = if (isAr) "تحديث النظام • Falcon.apk" else "FalconUpdate_v2.apk",
                                color = primaryFg,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "72%",
                                color = dlTint,
                                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum", shadow = glassTextShadowFor(dlTint))
                            )
                        }
                        LinearProgressIndicator(
                            progress = { 0.72f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = dlTint,
                            trackColor = primaryFg.copy(alpha = 0.16f)
                        )
                    }
                }

                7 -> {
                    // System / Charging live preview honoring systemPopupAccentColor!
                    val sysTint = if (settings.systemPopupAccentColor != 0L) Color(settings.systemPopupAccentColor) else Color(0xFF22C55E)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (settings.expandedShowArtwork) {
                                NotchIconContainer(
                                    frameStyle = settings.expandedIconFrameStyle,
                                    size = 38.dp,
                                    accentColor = sysTint
                                ) {
                                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = sysTint, modifier = Modifier.size(20.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAr) "الشحن السريع نشط" else "Fast Charging Active",
                                    color = primaryFg,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(shadow = glassTextShadowFor(primaryFg))
                                )
                                Text(
                                    text = "84%",
                                    color = sysTint,
                                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum", shadow = glassTextShadowFor(sysTint))
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { 0.84f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = sysTint,
                            trackColor = primaryFg.copy(alpha = 0.16f)
                        )
                    }
                }

                else -> {
                    // Media preview row
                    val mAccent = if (isEditorial && settings.musicAccentColor == 0L) primaryFg else previewMusicAccent
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (settings.expandedShowArtwork) {
                            NotchIconContainer(
                                frameStyle = settings.musicIconFrameStyle,
                                size = artSize,
                                accentColor = mAccent
                            ) {
                                Icon(
                                    imageVector = resolveMusicIconVector(settings.musicIconStyle),
                                    contentDescription = null,
                                    tint = mAccent,
                                    modifier = Modifier.size((23f * scale).coerceIn(17f, 29f).dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            NotchMarqueeText(
                                text = if (isAr) "سورة الإنسان كاملة" else "Midnight Glass",
                                color = previewMusicText,
                                fontSize = (13.5f * scale.coerceIn(0.88f, 1.15f)).sp,
                                fontWeight = FontWeight.Bold
                            )
                            NotchMarqueeText(
                                text = if (isAr) "معاينة الكارت الحية" else "Falcon Studio Audio",
                                color = if (settings.musicTextColor != 0L) previewMusicText.copy(alpha = 0.72f) else mutedFg,
                                fontSize = (11.5f * scale.coerceIn(0.88f, 1.12f)).sp
                            )
                        }
                        if (settings.enableMusicVisualizer) {
                            AudioVisualizerBars(
                                isPlaying = previewPlaying,
                                color = previewMusicWave,
                                barHeightMax = (18f * scale).coerceIn(14f, 24f).dp,
                                waveStyle = settings.musicWaveStyle
                            )
                        }
                    }

                    if (settings.expandedShowSeekBar) {
                        Column {
                            CardSeekBar(
                                fraction = previewFrac,
                                activeColor = mAccent,
                                trackColor = primaryFg.copy(alpha = 0.20f),
                                thumbColor = primaryFg,
                                thinTrack = isMinimal,
                                onValueChange = { previewFrac = it },
                                onValueChangeFinished = {}
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatMs((previewFrac * 277_000L).toLong()),
                                    color = if (isEditorial && settings.musicAccentColor == 0L) (if (isLightCard) Color(0xFF2563EB) else Color(0xFF60A5FA)) else mAccent,
                                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                                )
                                Text(
                                    text = "4:37",
                                    color = mutedFg,
                                    style = TextStyle(fontSize = 10.sp, fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }

                    if (settings.expandedShowMediaButtons) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = primaryFg, modifier = Modifier.size((24f * scale.coerceIn(0.85f, 1.15f)).dp))
                            val playBg = when {
                                settings.musicAccentColor != 0L -> mAccent
                                style == ExpandedCardStyle.EDITORIAL_MONO -> Color.Transparent
                                style == ExpandedCardStyle.MINIMAL_FLAT -> primaryFg.copy(alpha = 0.10f)
                                style == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.22f)
                                else -> mAccent
                            }
                            val playBorder = when {
                                settings.musicAccentColor != 0L -> Color.Transparent
                                style == ExpandedCardStyle.EDITORIAL_MONO -> primaryFg
                                style == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA)
                                else -> Color.Transparent
                            }
                            val playIconTint = when {
                                settings.musicAccentColor != 0L -> contrastContentColor(mAccent)
                                style == ExpandedCardStyle.LIQUID_GLASS -> contrastContentColor(mAccent)
                                style == ExpandedCardStyle.NEON_STUDIO -> if (isLightCard) Color(0xFF1D4ED8) else Color(0xFFE0F2FE)
                                else -> primaryFg
                            }
                            Box(
                                modifier = Modifier
                                    .size(playSize)
                                    .clip(CircleShape)
                                    .background(playBg)
                                    .then(if (playBorder != Color.Transparent) Modifier.border(1.4.dp, playBorder, CircleShape) else Modifier)
                                    .clickable { previewPlaying = !previewPlaying },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (previewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = playIconTint,
                                    modifier = Modifier.size((22f * scale.coerceIn(0.85f, 1.15f)).dp)
                                )
                            }
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = primaryFg, modifier = Modifier.size((24f * scale.coerceIn(0.85f, 1.15f)).dp))
                        }
                    }
                }
            }

            if (!embeddedInOverlay && settings.expandedShowBottomHandle) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(primaryFg.copy(alpha = 0.30f))
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberCachedImageBitmap(bmp: Bitmap): ImageBitmap = rememberNotchImageBitmap(bmp)

@Composable
private fun BoxScope.VerticalScrollIndicatorBar(
    scrollState: ScrollState,
    accent: Color,
    trackColor: Color
) {
    if (scrollState.maxValue <= 0) return
    val maxScroll = scrollState.maxValue.toFloat()
    val fraction = (scrollState.value / maxScroll).coerceIn(0f, 1f)
    ScrollThumbBar(fraction = fraction, accent = accent, trackColor = trackColor)
}

@Composable
private fun BoxScope.LazyListScrollIndicatorBar(
    listState: LazyListState,
    accent: Color,
    trackColor: Color
) {
    if (!listState.canScrollForward && !listState.canScrollBackward) return
    val layoutInfo = listState.layoutInfo
    val totalCount = layoutInfo.totalItemsCount
    val visibleCount = layoutInfo.visibleItemsInfo.size
    val maxFirst = (totalCount - visibleCount).coerceAtLeast(1)
    val fraction = (listState.firstVisibleItemIndex.toFloat() / maxFirst.toFloat()).coerceIn(0f, 1f)
    ScrollThumbBar(fraction = fraction, accent = accent, trackColor = trackColor)
}

@Composable
private fun BoxScope.ScrollThumbBar(
    fraction: Float,
    accent: Color,
    trackColor: Color
) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .padding(vertical = 8.dp, horizontal = 3.dp)
    ) {
        Canvas(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(3.dp)
        ) {
            val trackH = size.height
            if (trackH <= 4f) return@Canvas
            val maxThumbH = (trackH * 0.55f).coerceAtLeast(1f)
            val minThumbH = minOf(18f, maxThumbH)
            val thumbH = (trackH * 0.28f).coerceIn(minThumbH, maxThumbH)
            val thumbY = (trackH - thumbH).coerceAtLeast(0f) * fraction
            val r = CornerRadius(size.width * 0.5f, size.width * 0.5f)
            drawRoundRect(color = trackColor, cornerRadius = r)
            drawRoundRect(
                color = accent,
                topLeft = Offset(0f, thumbY),
                size = Size(size.width, thumbH),
                cornerRadius = r
            )
        }
    }
}

@Composable
private fun NotificationsHistoryBody(
    notifications: List<IslandActivity.IncomingNotification>,
    settings: NotchSettings,
    engine: IslandStateEngine,
    availablePanelMaxDp: Float = 440f
) {
    val strings = LocalStrings.current
    val primaryFg = LocalCardPrimaryFg.current
    val mutedFg = LocalCardMutedFg.current
    val isEditorial = settings.expandedCardStyle == ExpandedCardStyle.EDITORIAL_MONO
    if (notifications.isEmpty()) {
        Text(
            text = strings.noRecentAlerts,
            color = mutedFg,
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 10.dp)
        )
        return
    }

    var selectedId by remember { mutableStateOf(notifications.first().id) }
    var lastNewestId by remember { mutableStateOf(notifications.first().id) }
    LaunchedEffect(notifications.firstOrNull()?.id) {
        val newest = notifications.firstOrNull()?.id ?: return@LaunchedEffect
        if (newest != lastNewestId) {
            lastNewestId = newest
            selectedId = newest
        }
    }
    val activeNotif = notifications.firstOrNull { it.id == selectedId } ?: notifications.first()
    val otherNotifications = remember(notifications, activeNotif.id) {
        notifications.filter { it.id != activeNotif.id }
    }

    val hasReply = settings.enableQuickReply && activeNotif.replyAction != null
    val hasOtp = remember(activeNotif.message) { extractOtpCode(activeNotif.message) != null }
    val activeCardChromeDp = 120f + (if (hasReply) 64f else 0f) + (if (hasOtp) 34f else 0f)
    val multiHeaderReserveDp = if (otherNotifications.isNotEmpty()) 66f else 0f
    val remainingForScrollDp = (availablePanelMaxDp - activeCardChromeDp - multiHeaderReserveDp).coerceIn(140f, 520f)
    val activeMsgMaxH = if (otherNotifications.isEmpty()) {
        remainingForScrollDp.coerceIn(165f, 430f).dp
    } else {
        (remainingForScrollDp * 0.54f).coerceIn(128f, 270f).dp
    }
    val otherTrayMaxH = (remainingForScrollDp * 0.44f).coerceIn(108f, 215f).dp

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (notifications.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isEditorial) Color.Transparent else Color(0xFF60A5FA).copy(alpha = 0.16f))
                        .border(
                            0.8.dp,
                            if (isEditorial) primaryFg.copy(alpha = 0.28f) else Color(0xFF60A5FA).copy(alpha = 0.45f),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${strings.allAlertsHeader} (${notifications.size})",
                        color = primaryFg,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = strings.clearAllBtn,
                    color = mutedFg,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { engine.clearAllRecentNotifications() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        // Pinned active reader card: NEVER wrapped in an outer verticalScroll so sender header and quick reply stay fixed!
        if (otherNotifications.isEmpty()) {
            NotificationExpandedBody(
                notif = activeNotif,
                settings = settings,
                engine = engine,
                showDismissBtn = true,
                maxMsgScrollH = activeMsgMaxH
            )
        } else {
            val activeAccent = if (settings.notifAccentColor != 0L) Color(settings.notifAccentColor) else Color(activeNotif.accentColor)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isEditorial) Color.Transparent
                        else activeAccent.copy(alpha = 0.10f)
                    )
                    .border(
                        0.9.dp,
                        if (isEditorial) primaryFg.copy(alpha = 0.26f)
                        else activeAccent.copy(alpha = 0.35f),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 11.dp, vertical = 10.dp)
            ) {
                NotificationExpandedBody(
                    notif = activeNotif,
                    settings = settings,
                    engine = engine,
                    showDismissBtn = true,
                    maxMsgScrollH = activeMsgMaxH
                )
            }

            // Dedicated independent tray for remaining senders so users can browse/tap them without losing active header
            Text(
                text = "${strings.otherMessagesHeader} (${otherNotifications.size})",
                color = mutedFg,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 2.dp)
            )

            val otherTrayListState = rememberLazyListState()
            LaunchedEffect(otherTrayListState.firstVisibleItemIndex, otherTrayListState.isScrollInProgress) {
                if (otherTrayListState.firstVisibleItemIndex > 0 || otherTrayListState.isScrollInProgress) {
                    engine.noteExpandedCardInteraction()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = otherTrayMaxH)
            ) {
                val showScrollbar = otherTrayListState.canScrollForward || otherTrayListState.canScrollBackward
                LazyColumn(
                    state = otherTrayListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (showScrollbar) 6.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(otherNotifications, key = { it.id }) { n ->
                        NotificationTrayRow(
                            n = n,
                            settings = settings,
                            engine = engine,
                            isEditorial = isEditorial,
                            primaryFg = primaryFg,
                            mutedFg = mutedFg,
                            strings = strings,
                            onSelect = { selectedId = n.id }
                        )
                    }
                }
                LazyListScrollIndicatorBar(
                    listState = otherTrayListState,
                    accent = if (isEditorial) primaryFg.copy(alpha = 0.75f) else Color(0xFF60A5FA).copy(alpha = 0.78f),
                    trackColor = primaryFg.copy(alpha = 0.12f)
                )
            }
        }
    }
}

@Composable
private fun Modifier.horizontalSwipeToDismiss(
    key: Any,
    dismissThresholdPx: Float,
    flingOffPx: Float,
    onDismiss: () -> Unit
): Modifier {
    val dragOffsetX = remember(key) { Animatable(0f) }
    var liveDragOffsetX by remember(key) { mutableFloatStateOf(0f) }
    var isDragging by remember(key) { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    return this
        .graphicsLayer {
            val cur = if (isDragging) liveDragOffsetX else dragOffsetX.value
            translationX = cur
            val p = (abs(cur) / dismissThresholdPx).coerceIn(0f, 1.25f)
            alpha = (1f - p * 0.72f).coerceIn(0.14f, 1f)
        }
        .pointerInput(key, dismissThresholdPx) {
            val touchSlop = viewConfiguration.touchSlop.coerceAtLeast(10f)
            while (true) {
                var lockedHorizontal = false
                var completed = false
                var endedOffset = 0f
                awaitPointerEventScope {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalX = 0f
                    var totalY = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (change.isConsumed) break
                        val dx = change.position.x - change.previousPosition.x
                        val dy = change.position.y - change.previousPosition.y
                        totalX += dx
                        totalY += dy
                        if (abs(totalY) > touchSlop && abs(totalY) >= abs(totalX)) {
                            // Yield immediately to parent/child verticalScroll without consuming events
                            break
                        }
                        if (abs(totalX) > touchSlop && abs(totalX) > abs(totalY) * 1.4f) {
                            lockedHorizontal = true
                            change.consume()
                            break
                        }
                    }
                    if (lockedHorizontal) {
                        liveDragOffsetX = dragOffsetX.value + totalX
                        isDragging = true
                        completed = horizontalDrag(down.id) { change ->
                            val delta = change.position.x - change.previousPosition.x
                            change.consume()
                            liveDragOffsetX += delta
                        }
                        endedOffset = liveDragOffsetX
                    } else {
                        while (currentEvent.changes.any { it.pressed }) {
                            awaitPointerEvent()
                        }
                    }
                }
                if (lockedHorizontal) {
                    dragOffsetX.snapTo(endedOffset)
                    isDragging = false
                    if (completed && abs(endedOffset) >= dismissThresholdPx) {
                        val target = if (endedOffset >= 0f) flingOffPx else -flingOffPx
                        dragOffsetX.animateTo(target, tween(145, easing = FastOutSlowInEasing))
                        latestOnDismiss()
                    } else {
                        dragOffsetX.animateTo(0f, tween(160, easing = FastOutSlowInEasing))
                    }
                }
            }
        }
}

@Composable
private fun NotificationTrayRow(
    n: IslandActivity.IncomingNotification,
    settings: NotchSettings,
    engine: IslandStateEngine,
    isEditorial: Boolean,
    primaryFg: Color,
    mutedFg: Color,
    strings: com.falcon.notch.ui.i18n.FalconStrings,
    onSelect: () -> Unit
) {
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 80.dp.toPx() }
    val flingOffPx = with(density) { 340.dp.toPx() }
    val otpCode = remember(n.id, n.message) { extractOtpCode(n.message) }
    var copiedOtp by remember(n.id) { mutableStateOf(false) }
    val nAccent = if (settings.notifAccentColor != 0L) Color(settings.notifAccentColor) else Color(n.accentColor)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalSwipeToDismiss(
                key = n.id,
                dismissThresholdPx = dismissThresholdPx,
                flingOffPx = flingOffPx,
                onDismiss = {
                    engine.systemBridge?.triggerHaptic(false)
                    engine.dismissRecentNotification(n.id)
                }
            )
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (isEditorial) Color(0xFF0A0F1A).copy(alpha = 0.24f)
                else if (primaryFg.luminance() > 0.45f) Color(0xFF0A0F1A).copy(alpha = 0.26f)
                else Color.White.copy(alpha = 0.46f)
            )
            .border(
                0.8.dp,
                if (isEditorial) primaryFg.copy(alpha = 0.24f) else primaryFg.copy(alpha = 0.18f),
                RoundedCornerShape(13.dp)
            )
            .clickable(onClick = onSelect)
            .padding(start = 9.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (settings.expandedShowArtwork) {
            val bmp = n.icon ?: n.appIcon
            if (bmp != null) {
                val img = rememberCachedImageBitmap(bmp)
                Image(
                    bitmap = img,
                    contentDescription = null,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    resolveAlertIconVector(settings.alertIconStyle),
                    contentDescription = null,
                    tint = if (isEditorial) primaryFg else nAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${n.appName} · ${n.title}",
                    color = primaryFg,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(shadow = glassTextShadowFor(primaryFg)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatRelativeTime(n.timestampMs, strings),
                    color = mutedFg,
                    fontSize = 9.5.sp,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
            if (n.message.isNotBlank()) {
                Text(
                    text = n.message,
                    color = primaryFg.copy(alpha = 0.94f),
                    fontSize = 11.5.sp,
                    lineHeight = 15.5.sp,
                    style = TextStyle(shadow = glassTextShadowFor(primaryFg)),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (otpCode != null) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(50))
                        .background(nAccent.copy(alpha = 0.22f))
                        .clickable {
                            engine.systemBridge?.copyTextToClipboard(otpCode)
                            copiedOtp = true
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (copiedOtp) strings.copiedToast else "${strings.copyCodePrefix}: $otpCode",
                        color = if (isEditorial) primaryFg else nAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable { engine.dismissRecentNotification(n.id) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = strings.dismissBtn,
                tint = mutedFg,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun NotificationExpandedBody(
    notif: IslandActivity.IncomingNotification,
    settings: NotchSettings,
    engine: IslandStateEngine,
    showDismissBtn: Boolean = false,
    maxMsgScrollH: Dp = 280.dp
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    var replyText by remember(notif.id) { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val accent = if (settings.notifAccentColor != 0L) Color(settings.notifAccentColor) else Color(notif.accentColor)
    val primaryFg = LocalCardPrimaryFg.current
    val mutedFg = LocalCardMutedFg.current
    val isLightCard = primaryFg.red < 0.4f && primaryFg.green < 0.4f && primaryFg.blue < 0.4f

    val submitReply = {
        val action = notif.replyAction
        if (action != null && replyText.isNotBlank()) {
            engine.recordQuickReplySent(notif.notificationKey, notif.packageName, replyText)
            val sent = engine.systemBridge?.sendQuickReply(action, replyText) == true
            if (sent) {
                replyText = ""
                engine.dismissRecentNotification(notif.id)
                engine.collapse()
            }
        }
    }

    val openNotification = {
        engine.systemBridge?.openPendingIntent(notif.contentIntent, notif.packageName)
        engine.dismissRecentNotification(notif.id)
        engine.collapse()
    }

    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 80.dp.toPx() }
    val flingOffPx = with(density) { 340.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalSwipeToDismiss(
                key = notif.id,
                dismissThresholdPx = dismissThresholdPx,
                flingOffPx = flingOffPx,
                onDismiss = {
                    engine.systemBridge?.triggerHaptic(false)
                    engine.dismissRecentNotification(notif.id)
                }
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { openNotification() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (settings.expandedShowArtwork) {
                    Box(modifier = Modifier.size((42f * settings.expandedHeightScale.coerceIn(0.8f, 1.3f)).dp)) {
                        val mainBmp = notif.icon ?: notif.appIcon
                        val imgSize = (40f * settings.expandedHeightScale.coerceIn(0.8f, 1.3f)).dp
                        if (mainBmp != null) {
                            val img = rememberCachedImageBitmap(mainBmp)
                            Image(
                                bitmap = img,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(imgSize)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            NotchIconContainer(
                                frameStyle = settings.notifIconFrameStyle,
                                size = imgSize,
                                accentColor = accent
                            ) {
                                Icon(
                                    imageVector = resolveAlertIconVector(settings.alertIconStyle),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (notif.hasContactAvatar && notif.appIcon != null) {
                            val appImg = rememberCachedImageBitmap(notif.appIcon)
                            Image(
                                bitmap = appImg,
                                contentDescription = null,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .border(1.2.dp, Color(0xFF060A13), CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = notif.appName,
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatRelativeTime(notif.timestampMs, strings),
                            color = mutedFg,
                            fontSize = 10.sp
                        )
                        if (showDismissBtn) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .clickable { engine.dismissRecentNotification(notif.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.dismissBtn,
                                    tint = mutedFg,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    NotchMarqueeText(
                        text = notif.title,
                        color = primaryFg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (notif.message.isNotBlank()) {
                val msgScrollState = remember(notif.id) { ScrollState(0) }
                LaunchedEffect(msgScrollState.value, msgScrollState.isScrollInProgress) {
                    if (msgScrollState.value > 0 || msgScrollState.isScrollInProgress) {
                        engine.noteExpandedCardInteraction()
                    }
                }
                val msgSurfaceBg = when {
                    isLightCard -> Color.White.copy(alpha = 0.48f)
                    settings.expandedCardStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF060B18).copy(alpha = 0.38f)
                    else -> Color(0xFF0A0F1A).copy(alpha = 0.28f)
                }
                val msgSurfaceBorder = when (settings.expandedCardStyle) {
                    ExpandedCardStyle.EDITORIAL_MONO -> primaryFg.copy(alpha = 0.20f)
                    ExpandedCardStyle.MINIMAL_FLAT -> primaryFg.copy(alpha = 0.14f)
                    ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.34f)
                    ExpandedCardStyle.LIQUID_GLASS -> primaryFg.copy(alpha = 0.20f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(msgSurfaceBg)
                        .border(0.75.dp, msgSurfaceBorder, RoundedCornerShape(12.dp))
                        .heightIn(max = maxMsgScrollH)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(msgScrollState)
                            .clickable(onClick = openNotification)
                            .padding(
                                start = 11.dp,
                                end = if (msgScrollState.maxValue > 0) 15.dp else 11.dp,
                                top = 9.dp,
                                bottom = 9.dp
                            )
                    ) {
                        Text(
                            text = notif.message,
                            color = primaryFg.copy(alpha = 0.98f),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            style = TextStyle(shadow = glassTextShadowFor(primaryFg))
                        )
                    }
                    VerticalScrollIndicatorBar(
                        scrollState = msgScrollState,
                        accent = accent.copy(alpha = 0.80f),
                        trackColor = primaryFg.copy(alpha = 0.14f)
                    )
                }
            }
        }

        val otpCode = remember(notif.message) { extractOtpCode(notif.message) }
        var copiedOtp by remember(notif.id) { mutableStateOf(false) }
        val isEditorial = settings.expandedCardStyle == ExpandedCardStyle.EDITORIAL_MONO
        if (otpCode != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isEditorial) primaryFg else accent.copy(alpha = 0.24f))
                    .clickable {
                        engine.systemBridge?.copyTextToClipboard(otpCode)
                        copiedOtp = true
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = if (isEditorial) contrastContentColor(primaryFg) else accent,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (copiedOtp) strings.copiedToast else "${strings.copyCodePrefix}: $otpCode",
                    color = if (isEditorial) contrastContentColor(primaryFg) else accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (settings.enableQuickReply && notif.replyAction != null) {
            val replyStyle = settings.expandedCardStyle
            val replyBg = when {
                isLightCard -> Color.White.copy(alpha = 0.50f)
                replyStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF060B18).copy(alpha = 0.38f)
                else -> Color(0xFF0A0F1A).copy(alpha = 0.28f)
            }
            val replyBorder = when (replyStyle) {
                ExpandedCardStyle.EDITORIAL_MONO -> primaryFg.copy(alpha = 0.32f)
                ExpandedCardStyle.MINIMAL_FLAT -> primaryFg.copy(alpha = 0.18f)
                ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.58f)
                ExpandedCardStyle.LIQUID_GLASS -> primaryFg.copy(alpha = 0.26f)
            }
            val sendBg = when (replyStyle) {
                ExpandedCardStyle.EDITORIAL_MONO -> primaryFg
                ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA)
                else -> accent
            }
            var isReplyComposerActive by remember(notif.id) { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(replyBg)
                    .border(0.9.dp, replyBorder, RoundedCornerShape(16.dp))
                    .clickable {
                        // Mount BasicTextField lazily on tap + focus cleanly so idle card opening incurs 0ms IME overhead!
                        isReplyComposerActive = true
                        engine.setKeyboardInputActive(true)
                        scope.launch {
                            delay(90L)
                            runCatching { focusRequester.requestFocus() }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (replyText.isEmpty()) {
                        Text(
                            text = strings.replyHint,
                            color = mutedFg,
                            fontSize = 12.5.sp
                        )
                    }
                    if (isReplyComposerActive || replyText.isNotEmpty()) {
                        BasicTextField(
                            value = replyText,
                            onValueChange = {
                                replyText = it
                                engine.noteExpandedCardInteraction()
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = primaryFg, fontSize = 13.sp),
                            cursorBrush = SolidColor(if (isLightCard) Color(0xFF2563EB) else Color(0xFF60A5FA)),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitReply() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .onFocusChanged { focusState ->
                                    engine.setKeyboardInputActive(focusState.isFocused)
                                }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(sendBg)
                        .clickable { submitReply() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = strings.sendBtn,
                        tint = contrastContentColor(sendBg),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicExpandedBody(
    music: IslandActivity.MusicSession,
    settings: NotchSettings,
    recentNotifications: List<IslandActivity.IncomingNotification>,
    engine: IslandStateEngine,
    isCardVisible: Boolean = true
) {
    val strings = LocalStrings.current
    val accent = if (settings.musicAccentColor != 0L) Color(settings.musicAccentColor) else Color(music.accentColor)
    val musicWave = resolveMusicWaveColor(settings)
    var currentPos by remember(music.title, music.positionMs, music.isPlaying) {
        mutableLongStateOf(music.positionMs)
    }
    var isDraggingSlider by remember(music.title) { mutableStateOf(false) }
    var dragFraction by remember(music.title) { mutableFloatStateOf(0f) }

    LaunchedEffect(isCardVisible, music.isPlaying, music.positionMs, music.lastPositionUpdateMs) {
        if (isCardVisible && music.isPlaying && music.durationMs > 0) {
            while (true) {
                val elapsed = System.currentTimeMillis() - music.lastPositionUpdateMs
                currentPos = (music.positionMs + elapsed).coerceAtMost(music.durationMs)
                delay(1000L)
            }
        }
    }

    val style = settings.expandedCardStyle
    val scale = settings.expandedHeightScale.coerceIn(0.75f, 1.45f)
    val isEditorial = style == ExpandedCardStyle.EDITORIAL_MONO
    val isMinimal = style == ExpandedCardStyle.MINIMAL_FLAT
    val isNeon = style == ExpandedCardStyle.NEON_STUDIO
    val primaryFg = LocalCardPrimaryFg.current
    val mutedFg = LocalCardMutedFg.current
    val musicTitleFg = if (settings.musicTextColor != 0L) Color(settings.musicTextColor) else primaryFg
    val musicArtistFg = if (settings.musicTextColor != 0L) Color(settings.musicTextColor).copy(alpha = 0.72f) else mutedFg
    val isLightCard = primaryFg.red < 0.4f && primaryFg.green < 0.4f && primaryFg.blue < 0.4f
    val styledAccent = when {
        settings.musicAccentColor != 0L -> accent
        isEditorial -> primaryFg
        isNeon -> if (isLightCard) Color(0xFF2563EB) else Color(0xFF60A5FA)
        else -> accent
    }
    val artBoxSize = (54f * scale).coerceIn(38f, 70f).dp
    val artImgSize = (52f * scale).coerceIn(36f, 68f).dp
    val playBtnSize = (46f * scale).coerceIn(36f, 58f).dp

    Column(verticalArrangement = Arrangement.spacedBy((8f * scale).coerceIn(5f, 14f).dp)) {
        // Inline clickable banner for the latest unread notification that auto-hid while Music plays!
        val latestNotif = recentNotifications.firstOrNull()
        if (latestNotif != null) {
            val nAccent = Color(latestNotif.accentColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isEditorial) Color.Transparent else nAccent.copy(alpha = 0.16f))
                    .border(
                        0.9.dp,
                        if (isEditorial) primaryFg.copy(alpha = 0.30f) else nAccent.copy(alpha = 0.45f),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { engine.switchExpandedPanel(ExpandedPanel.NOTIFICATIONS) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (latestNotif.icon != null) {
                    val img = rememberCachedImageBitmap(latestNotif.icon)
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(resolveAlertIconVector(settings.alertIconStyle), contentDescription = null, tint = nAccent, modifier = Modifier.size(16.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    NotchMarqueeText(
                        text = latestNotif.title,
                        color = primaryFg,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (latestNotif.message.isNotBlank()) {
                        NotchMarqueeText(
                            text = latestNotif.message,
                            color = primaryFg.copy(alpha = 0.78f),
                            fontSize = 10.5.sp
                        )
                    }
                }
                if (recentNotifications.size > 1) {
                    Text(
                        text = "+${recentNotifications.size - 1} ${strings.tabAlerts}",
                        color = if (isEditorial) Color(0xFF60A5FA) else nAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { engine.openMediaApp() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (settings.expandedShowArtwork) {
                Box(modifier = Modifier.size(artBoxSize)) {
                    if (music.albumArt != null) {
                        val img = rememberCachedImageBitmap(music.albumArt)
                        Image(
                            bitmap = img,
                            contentDescription = null,
                            modifier = Modifier
                                .size(artImgSize)
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (isEditorial) Modifier.border(1.dp, primaryFg.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                                    else Modifier
                                ),
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.High
                        )
                    } else {
                        NotchIconContainer(
                            frameStyle = settings.musicIconFrameStyle,
                            size = artImgSize,
                            accentColor = styledAccent
                        ) {
                            Icon(
                                imageVector = resolveMusicIconVector(settings.musicIconStyle),
                                contentDescription = null,
                                tint = styledAccent,
                                modifier = Modifier.size((24f * scale).coerceIn(18f, 30f).dp)
                            )
                        }
                    }
                    if (music.appIcon != null && music.appIcon != music.albumArt) {
                        val appImg = rememberCachedImageBitmap(music.appIcon)
                        Image(
                            bitmap = appImg,
                            contentDescription = null,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(18.dp)
                                .clip(CircleShape)
                                .border(1.3.dp, Color(0xFF060A13), CircleShape),
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.High
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                NotchMarqueeText(
                    text = music.title,
                    color = musicTitleFg,
                    fontSize = (14.5f * scale.coerceIn(0.88f, 1.15f)).sp,
                    fontWeight = FontWeight.Bold
                )
                NotchMarqueeText(
                    text = music.artist,
                    color = musicArtistFg,
                    fontSize = (12f * scale.coerceIn(0.88f, 1.12f)).sp
                )
            }

            if (settings.enableMusicVisualizer) {
                AudioVisualizerBars(
                    isPlaying = music.isPlaying && isCardVisible,
                    color = musicWave,
                    barHeightMax = (22f * scale).coerceIn(16f, 28f).dp,
                    waveStyle = settings.musicWaveStyle
                )
            }
        }

        if (settings.expandedShowSeekBar && music.durationMs > 0L) {
            val liveFraction = (currentPos.toFloat() / music.durationMs.toFloat()).coerceIn(0f, 1f)
            val displayedFraction = if (isDraggingSlider) dragFraction else liveFraction
            val displayedPosMs = if (isDraggingSlider) {
                (dragFraction * music.durationMs).toLong()
            } else {
                currentPos
            }

            Column {
                CardSeekBar(
                    fraction = displayedFraction,
                    activeColor = styledAccent,
                    trackColor = primaryFg.copy(alpha = 0.22f),
                    thumbColor = primaryFg,
                    thinTrack = isMinimal,
                    onValueChange = { newVal ->
                        engine.setExpandedInteractionBusy(true)
                        isDraggingSlider = true
                        dragFraction = newVal
                    },
                    onValueChangeFinished = {
                        engine.setExpandedInteractionBusy(false)
                        val targetMs = (dragFraction * music.durationMs).toLong()
                        currentPos = targetMs
                        isDraggingSlider = false
                        engine.seekMediaTo(targetMs)
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatMs(displayedPosMs),
                        color = if (isEditorial) (if (isLightCard) Color(0xFF2563EB) else Color(0xFF60A5FA)) else mutedFg,
                        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = formatMs(music.durationMs),
                        color = mutedFg,
                        style = TextStyle(fontSize = 10.sp, fontFeatureSettings = "tnum")
                    )
                }
            }
        }

        if (settings.expandedShowMediaButtons) {
            val skipSize = (26f * scale.coerceIn(0.85f, 1.15f)).dp
            val playBg = when {
                settings.musicAccentColor != 0L -> styledAccent
                style == ExpandedCardStyle.EDITORIAL_MONO -> Color.Transparent
                style == ExpandedCardStyle.MINIMAL_FLAT -> primaryFg.copy(alpha = 0.10f)
                style == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.22f)
                else -> accent
            }
            val playBorder = when {
                settings.musicAccentColor != 0L -> Color.Transparent
                style == ExpandedCardStyle.EDITORIAL_MONO -> primaryFg
                style == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA)
                else -> Color.Transparent
            }
            val playTint = when {
                settings.musicAccentColor != 0L -> contrastContentColor(styledAccent)
                style == ExpandedCardStyle.LIQUID_GLASS -> contrastContentColor(accent)
                style == ExpandedCardStyle.NEON_STUDIO -> if (isLightCard) Color(0xFF1D4ED8) else Color(0xFFE0F2FE)
                else -> primaryFg
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { engine.skipPreviousMedia() }) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = strings.skipPrevBtn,
                        tint = primaryFg,
                        modifier = Modifier.size(skipSize)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(playBtnSize)
                        .clip(CircleShape)
                        .background(playBg)
                        .then(
                            if (playBorder != Color.Transparent) {
                                Modifier.border(1.4.dp, playBorder, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { engine.toggleDemoOrRealPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = strings.playPauseBtn,
                        tint = playTint,
                        modifier = Modifier.size((24f * scale.coerceIn(0.85f, 1.15f)).dp)
                    )
                }
                IconButton(onClick = { engine.skipNextMedia() }) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = strings.skipNextBtn,
                        tint = primaryFg,
                        modifier = Modifier.size(skipSize)
                    )
                }
            }
        }
    }
}

@Composable
private fun CallExpandedBody(
    call: IslandActivity.ActiveCall,
    cardStyle: ExpandedCardStyle,
    settings: NotchSettings,
    engine: IslandStateEngine,
    showArtwork: Boolean = true,
    isCardVisible: Boolean = true
) {
    val strings = LocalStrings.current
    val isEditorial = cardStyle == ExpandedCardStyle.EDITORIAL_MONO
    val isNeon = cardStyle == ExpandedCardStyle.NEON_STUDIO
    val primaryFg = LocalCardPrimaryFg.current
    val mutedFg = LocalCardMutedFg.current
    val callAccent = if (settings.callAccentColor != 0L) Color(settings.callAccentColor) else Color(0xFF22C55E)
    val callDecline = if (settings.callDeclineColor != 0L) Color(settings.callDeclineColor) else Color(0xFFEF4444)
    val callerFg = if (settings.callTextColor != 0L) Color(settings.callTextColor) else primaryFg
    var elapsedSec by remember(call.id, call.startedAtMs) {
        mutableLongStateOf(((System.currentTimeMillis() - call.startedAtMs) / 1000L).coerceAtLeast(0L))
    }

    LaunchedEffect(isCardVisible, call.id, call.isIncoming) {
        if (isCardVisible && !call.isIncoming) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - call.startedAtMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = call.contentIntent != null) {
                    engine.systemBridge?.openPendingIntent(call.contentIntent)
                    engine.collapse()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showArtwork) {
                if (call.icon != null) {
                    val img = rememberCachedImageBitmap(call.icon)
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .then(if (isEditorial) Modifier.border(1.dp, primaryFg.copy(alpha = 0.30f), CircleShape) else Modifier),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (isEditorial) Color.Transparent else callAccent.copy(alpha = 0.25f))
                            .then(
                                if (isEditorial) Modifier.border(1.dp, primaryFg.copy(alpha = 0.30f), CircleShape)
                                else if (isNeon) Modifier.border(1.dp, callAccent, CircleShape)
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Call,
                            contentDescription = null,
                            tint = if (isEditorial && settings.callAccentColor == 0L) primaryFg else callAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                NotchMarqueeText(
                    text = call.callerName,
                    color = callerFg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (call.subtitle.isNotBlank()) {
                    NotchMarqueeText(
                        text = call.subtitle,
                        color = mutedFg,
                        fontSize = 12.sp
                    )
                }
            }
            if (!call.isIncoming) {
                Text(
                    text = String.format(Locale.US, "%02d:%02d", elapsedSec / 60, elapsedSec % 60),
                    color = callAccent,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        shadow = glassTextShadowFor(callAccent)
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (call.declineIntent != null) {
                Button(
                    onClick = {
                        engine.systemBridge?.openPendingIntent(call.declineIntent)
                        engine.collapse()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = callDecline),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = null, tint = contrastContentColor(callDecline), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.declineBtn, color = contrastContentColor(callDecline), fontWeight = FontWeight.Bold)
                }
            }
            if (call.answerIntent != null) {
                Button(
                    onClick = {
                        engine.systemBridge?.openPendingIntent(call.answerIntent)
                        engine.collapse()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = callAccent),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, tint = contrastContentColor(callAccent), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.answerBtn, color = contrastContentColor(callAccent), fontWeight = FontWeight.Bold)
                }
            } else if (call.contentIntent != null) {
                Button(
                    onClick = {
                        engine.systemBridge?.openPendingIntent(call.contentIntent)
                        engine.collapse()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = callAccent),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.openAppBtn, color = contrastContentColor(callAccent), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DownloadExpandedBody(
    dl: IslandActivity.DownloadActivity,
    cardStyle: ExpandedCardStyle,
    settings: NotchSettings,
    engine: IslandStateEngine,
    showArtwork: Boolean = true
) {
    val isEditorial = cardStyle == ExpandedCardStyle.EDITORIAL_MONO
    val primaryFg = LocalCardPrimaryFg.current
    val dlAccent = when {
        settings.downloadAccentColor != 0L -> Color(settings.downloadAccentColor)
        cardStyle == ExpandedCardStyle.EDITORIAL_MONO -> primaryFg
        cardStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA)
        else -> Color(0xFF22D3EE)
    }
    val pct = if (dl.max > 0) (dl.progress.toFloat() / dl.max.toFloat()).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = dl.contentIntent != null) {
                engine.systemBridge?.openPendingIntent(dl.contentIntent)
                engine.collapse()
            },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showArtwork) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = dlAccent, modifier = Modifier.size(22.dp))
            }
            NotchMarqueeText(
                text = dl.fileName,
                color = primaryFg,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${(pct * 100).toInt()}%",
                color = if (isEditorial && settings.downloadAccentColor == 0L) Color(0xFF60A5FA) else dlAccent,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
        LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = dlAccent,
            trackColor = primaryFg.copy(alpha = 0.16f)
        )
    }
}

@Composable
private fun NavigationExpandedBody(
    nav: IslandActivity.NavigationActivity,
    cardStyle: ExpandedCardStyle,
    settings: NotchSettings,
    engine: IslandStateEngine,
    showArtwork: Boolean = true
) {
    val strings = LocalStrings.current
    val isEditorial = cardStyle == ExpandedCardStyle.EDITORIAL_MONO
    val isNeon = cardStyle == ExpandedCardStyle.NEON_STUDIO
    val primaryFg = LocalCardPrimaryFg.current
    val mutedFg = LocalCardMutedFg.current
    val navAccent = when {
        settings.navAccentColor != 0L -> Color(settings.navAccentColor)
        isEditorial -> primaryFg
        else -> Color(0xFF60A5FA)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                engine.systemBridge?.openPendingIntent(nav.contentIntent, "com.google.android.apps.maps")
                engine.collapse()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showArtwork) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isEditorial) Color.Transparent else navAccent.copy(alpha = 0.24f))
                    .then(
                        if (isEditorial) Modifier.border(1.dp, primaryFg.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                        else if (isNeon) Modifier.border(1.dp, navAccent, RoundedCornerShape(12.dp))
                        else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = navDirectionIcon(nav.direction),
                    contentDescription = null,
                    tint = navAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            NotchMarqueeText(
                text = nav.distanceText.ifBlank { strings.navFallbackLabel },
                color = navAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = nav.instruction,
                color = primaryFg,
                fontSize = 13.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (nav.etaText.isNotBlank()) {
                NotchMarqueeText(text = nav.etaText, color = mutedFg, fontSize = 11.sp)
            }
        }
        Text(strings.openAppBtn, color = navAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SystemPopupExpandedBody(
    popup: IslandActivity.SystemPopup,
    cardStyle: ExpandedCardStyle,
    settings: NotchSettings
) {
    val isEditorial = cardStyle == ExpandedCardStyle.EDITORIAL_MONO
    val isNeon = cardStyle == ExpandedCardStyle.NEON_STUDIO
    val primaryFg = LocalCardPrimaryFg.current
    val accent = when {
        settings.systemPopupAccentColor != 0L -> Color(settings.systemPopupAccentColor)
        isEditorial -> primaryFg
        else -> Color(popup.accentColor)
    }
    val icon = when (popup.kind) {
        SystemPopupKind.CHARGING -> Icons.Rounded.BatteryChargingFull
        SystemPopupKind.LOW_BATTERY -> Icons.Rounded.BatteryAlert
        SystemPopupKind.BLUETOOTH -> Icons.Rounded.BluetoothConnected
        SystemPopupKind.HEADSET -> Icons.Rounded.Headphones
        SystemPopupKind.RINGER_MODE -> Icons.Rounded.NotificationsActive
        SystemPopupKind.VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
        SystemPopupKind.BRIGHTNESS -> Icons.Rounded.Brightness6
        SystemPopupKind.FLASHLIGHT -> Icons.Rounded.FlashlightOn
        SystemPopupKind.INFO -> Icons.Rounded.Notifications
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isEditorial) Color.Transparent else accent.copy(alpha = 0.22f))
                    .then(
                        if (isEditorial) Modifier.border(1.dp, primaryFg.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                        else if (isNeon) Modifier.border(1.dp, Color(0xFF60A5FA).copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                NotchMarqueeText(
                    text = popup.title,
                    color = primaryFg,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
                if (popup.subtitle.isNotBlank()) {
                    Text(
                        text = popup.subtitle,
                        color = if (isEditorial) Color(0xFF60A5FA) else accent,
                        style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }
        }
        if (popup.progress != null) {
            LinearProgressIndicator(
                progress = { popup.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = accent,
                trackColor = primaryFg.copy(alpha = 0.16f)
            )
        }
    }
}

@Composable
private fun NetSpeedExpandedBody(
    net: IslandActivity.NetSpeedActivity,
    cardStyle: ExpandedCardStyle
) {
    val strings = LocalStrings.current
    val isEditorial = cardStyle == ExpandedCardStyle.EDITORIAL_MONO
    val isNeon = cardStyle == ExpandedCardStyle.NEON_STUDIO
    val primaryFg = LocalCardPrimaryFg.current
    val mutedFg = LocalCardMutedFg.current
    val tileBg = when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> Color.Transparent
        ExpandedCardStyle.MINIMAL_FLAT -> primaryFg.copy(alpha = 0.05f)
        ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.10f)
        ExpandedCardStyle.LIQUID_GLASS -> primaryFg.copy(alpha = 0.08f)
    }
    val tileBorder = when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> primaryFg.copy(alpha = 0.28f)
        ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.50f)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(tileBg)
                .then(if (tileBorder != Color.Transparent) Modifier.border(1.dp, tileBorder, RoundedCornerShape(14.dp)) else Modifier)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = if (isEditorial) Color(0xFF60A5FA) else Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                Text(strings.netDownloadLabel, color = mutedFg, fontSize = 11.sp)
            }
            Text(
                text = net.downloadText,
                color = primaryFg,
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(tileBg)
                .then(if (tileBorder != Color.Transparent) Modifier.border(1.dp, tileBorder, RoundedCornerShape(14.dp)) else Modifier)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = if (isNeon) Color(0xFF60A5FA) else Color(0xFF818CF8), modifier = Modifier.size(14.dp))
                Text(strings.netUploadLabel, color = mutedFg, fontSize = 11.sp)
            }
            Text(
                text = net.uploadText,
                color = primaryFg,
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun TimerExpandedBody(
    activeTimer: IslandActivity.TimerActivity,
    cardStyle: ExpandedCardStyle,
    settings: NotchSettings,
    engine: IslandStateEngine
) {
    val strings = LocalStrings.current
    val isEditorial = cardStyle == ExpandedCardStyle.EDITORIAL_MONO
    val primaryFg = LocalCardPrimaryFg.current
    val timerAccent = when {
        settings.timerAccentColor != 0L -> Color(settings.timerAccentColor)
        cardStyle == ExpandedCardStyle.EDITORIAL_MONO -> primaryFg
        cardStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA)
        else -> Color(0xFFF59E0B)
    }
    val mm = activeTimer.remainingSeconds / 60
    val ss = activeTimer.remainingSeconds % 60
    val progress = if (activeTimer.totalSeconds > 0) {
        activeTimer.remainingSeconds.toFloat() / activeTimer.totalSeconds.toFloat()
    } else 0f

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = timerAccent, modifier = Modifier.size(22.dp))
                NotchMarqueeText(
                    text = activeTimer.label,
                    color = primaryFg,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            Text(
                text = String.format(Locale.US, "%02d:%02d", mm, ss),
                color = if (isEditorial) Color(0xFF60A5FA) else timerAccent,
                style = TextStyle(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                )
            )
        }

        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = timerAccent,
            trackColor = primaryFg.copy(alpha = 0.16f)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { engine.toggleTimerPause() },
                colors = ButtonDefaults.buttonColors(containerColor = timerAccent),
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    if (activeTimer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = contrastContentColor(timerAccent),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (activeTimer.isRunning) strings.pauseBtn else strings.resumeBtn,
                    color = contrastContentColor(timerAccent),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            Button(
                onClick = { engine.stopTimer() },
                colors = ButtonDefaults.buttonColors(containerColor = primaryFg.copy(alpha = 0.14f)),
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null, tint = primaryFg, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.stopBtn, color = primaryFg, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PocketExpandedBody(
    items: List<PocketItem>,
    cardStyle: ExpandedCardStyle,
    settings: NotchSettings,
    engine: IslandStateEngine,
    pocketRepository: PocketRepository,
    availablePanelMaxDp: Float = 440f
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val isEditorial = cardStyle == ExpandedCardStyle.EDITORIAL_MONO
    val isNeon = cardStyle == ExpandedCardStyle.NEON_STUDIO
    val primaryFg = LocalCardPrimaryFg.current
    val mutedFg = LocalCardMutedFg.current
    val isLightCard = primaryFg.red < 0.4f && primaryFg.green < 0.4f && primaryFg.blue < 0.4f
    val inputBg = when {
        isLightCard -> Color.White.copy(alpha = 0.50f)
        cardStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF060B18).copy(alpha = 0.38f)
        else -> Color(0xFF0A0F1A).copy(alpha = 0.28f)
    }
    val inputBorder = when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> primaryFg.copy(alpha = 0.32f)
        ExpandedCardStyle.MINIMAL_FLAT -> primaryFg.copy(alpha = 0.18f)
        ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.58f)
        ExpandedCardStyle.LIQUID_GLASS -> primaryFg.copy(alpha = 0.24f)
    }
    val itemBg = when {
        isLightCard -> Color.White.copy(alpha = 0.46f)
        cardStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF060B18).copy(alpha = 0.34f)
        else -> Color(0xFF0A0F1A).copy(alpha = 0.24f)
    }
    val pocketCustomAccent = if (settings.pocketAccentColor != 0L) Color(settings.pocketAccentColor) else null
    val saveBg = pocketCustomAccent ?: if (isEditorial) primaryFg else Color(0xFF38BDF8)
    val accentBlue = pocketCustomAccent ?: if (isLightCard) Color(0xFF0284C7) else Color(0xFF60A5FA)
    val deleteTint = Color(0xFFEF4444)
    var noteInput by remember { mutableStateOf("") }
    var copiedId by remember { mutableStateOf<Long?>(null) }
    var selectedItemId by remember { mutableStateOf<Long?>(null) }
    val selectedItem = selectedItemId?.let { id -> items.firstOrNull { it.id == id } }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(copiedId) {
        if (copiedId != null) {
            delay(1400L)
            copiedId = null
        }
    }

    val saveNote = {
        if (noteInput.isNotBlank()) {
            val textToSave = noteInput
            noteInput = ""
            focusManager.clearFocus()
            engine.setKeyboardInputActive(false)
            pocketRepository.launchAddItem(textToSave, isNote = true)
        }
    }

    val detailMaxMsgH = (availablePanelMaxDp - 140f).coerceIn(130f, 340f).dp
    if (selectedItem != null) {
        PocketItemReaderCard(
            item = selectedItem,
            cardStyle = cardStyle,
            primaryFg = primaryFg,
            mutedFg = mutedFg,
            accentBlue = accentBlue,
            deleteTint = deleteTint,
            isCopied = copiedId == selectedItem.id,
            maxTextHeight = detailMaxMsgH,
            onBack = { selectedItemId = null },
            onCopy = {
                engine.systemBridge?.copyTextToClipboard(selectedItem.text)
                copiedId = selectedItem.id
            },
            onDelete = {
                engine.systemBridge?.triggerHaptic(false)
                pocketRepository.launchDeleteItem(selectedItem.id)
                selectedItemId = null
            },
            onInteraction = { engine.noteExpandedCardInteraction() }
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Multi-line wrapping note composer + Paste Clipboard + Save
        val inputScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(inputBg)
                .border(0.9.dp, inputBorder, RoundedCornerShape(14.dp))
                .clickable {
                    engine.setKeyboardInputActive(true)
                    scope.launch {
                        delay(90L)
                        runCatching { focusRequester.requestFocus() }
                    }
                }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                Icons.Rounded.NoteAlt,
                contentDescription = null,
                tint = pocketCustomAccent ?: if (isEditorial) primaryFg else Color(0xFF38BDF8),
                modifier = Modifier
                    .padding(bottom = 9.dp)
                    .size(16.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 34.dp, max = 92.dp)
                    .verticalScroll(inputScrollState)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (noteInput.isEmpty()) {
                    Text(strings.addNoteHint, color = mutedFg, fontSize = 12.sp, maxLines = 1)
                }
                BasicTextField(
                    value = noteInput,
                    onValueChange = {
                        noteInput = it
                        engine.noteExpandedCardInteraction()
                    },
                    singleLine = false,
                    maxLines = 5,
                    textStyle = TextStyle(color = primaryFg, fontSize = 12.5.sp, lineHeight = 18.sp),
                    cursorBrush = SolidColor(if (isLightCard) Color(0xFF2563EB) else Color(0xFF60A5FA)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { engine.setKeyboardInputActive(it.isFocused) }
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (isEditorial) Color.Transparent else primaryFg.copy(alpha = 0.12f))
                    .then(if (isEditorial) Modifier.border(1.dp, primaryFg.copy(alpha = 0.30f), CircleShape) else Modifier)
                    .clickable {
                        focusManager.clearFocus()
                        engine.setKeyboardInputActive(false)
                        engine.systemBridge?.requestClipboardCapture(force = true)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentPaste,
                    contentDescription = strings.pasteClipboardBtn,
                    tint = if (isEditorial) primaryFg else (if (isLightCard) Color(0xFF0284C7) else Color(0xFF7DD3FC)),
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(saveBg)
                    .clickable { saveNote() }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(strings.saveBtn, color = contrastContentColor(saveBg), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (items.isEmpty()) {
            Text(
                text = strings.emptyPocket,
                color = mutedFg,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            val listMaxH = (availablePanelMaxDp - 125f).coerceIn(135f, 240f).dp
            val listScrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = listMaxH)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(listScrollState)
                        .padding(end = if (listScrollState.maxValue > 0) 6.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items.take(15).forEach { item ->
                        key(item.id) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(itemBg)
                                    .then(
                                        if (isEditorial) Modifier.border(0.8.dp, primaryFg.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                                        else if (isNeon) Modifier.border(0.8.dp, Color(0xFF60A5FA).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                        else Modifier
                                    )
                                    .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                // Tapping item text opens full multi-line reader card cleanly
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            focusManager.clearFocus()
                                            engine.setKeyboardInputActive(false)
                                            selectedItemId = item.id
                                        }
                                        .padding(vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (item.isNote) Icons.Rounded.NoteAlt else Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = if (item.isNote) Color(0xFFFBBF24) else Color(0xFF60A5FA),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = item.text,
                                        color = primaryFg.copy(alpha = 0.96f),
                                        fontSize = 12.sp,
                                        lineHeight = 16.5.sp,
                                        style = TextStyle(shadow = glassTextShadowFor(primaryFg)),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                // Dedicated Copy button (separate from tap-to-open!)
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(primaryFg.copy(alpha = 0.08f))
                                        .clickable {
                                            engine.systemBridge?.copyTextToClipboard(item.text)
                                            copiedId = item.id
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (copiedId == item.id) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        contentDescription = strings.copyBtn,
                                        tint = if (copiedId == item.id) accentBlue else mutedFg,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                // Dedicated Delete button with instant optimistic removal + haptic
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(deleteTint.copy(alpha = 0.14f))
                                        .clickable {
                                            focusManager.clearFocus()
                                            engine.setKeyboardInputActive(false)
                                            engine.systemBridge?.triggerHaptic(false)
                                            pocketRepository.launchDeleteItem(item.id)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = strings.deleteBtn,
                                        tint = deleteTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                VerticalScrollIndicatorBar(
                    scrollState = listScrollState,
                    accent = accentBlue.copy(alpha = 0.78f),
                    trackColor = primaryFg.copy(alpha = 0.12f)
                )
            }
        }
    }
}

@Composable
private fun PocketItemReaderCard(
    item: PocketItem,
    cardStyle: ExpandedCardStyle,
    primaryFg: Color,
    mutedFg: Color,
    accentBlue: Color,
    deleteTint: Color,
    isCopied: Boolean,
    maxTextHeight: Dp,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onInteraction: () -> Unit
) {
    val strings = LocalStrings.current
    val isEditorial = cardStyle == ExpandedCardStyle.EDITORIAL_MONO
    val readerScrollState = remember(item.id) { ScrollState(0) }
    LaunchedEffect(readerScrollState.value, readerScrollState.isScrollInProgress) {
        if (readerScrollState.value > 0 || readerScrollState.isScrollInProgress) {
            onInteraction()
        }
    }
    val itemAccent = if (item.isNote) Color(0xFFFBBF24) else Color(0xFF60A5FA)
    val isLightReader = primaryFg.luminance() < 0.45f
    val readerBg = when {
        isLightReader -> Color.White.copy(alpha = 0.50f)
        cardStyle == ExpandedCardStyle.NEON_STUDIO -> Color(0xFF060B18).copy(alpha = 0.38f)
        else -> Color(0xFF0A0F1A).copy(alpha = 0.28f)
    }
    val readerBorder = when (cardStyle) {
        ExpandedCardStyle.EDITORIAL_MONO -> primaryFg.copy(alpha = 0.20f)
        ExpandedCardStyle.MINIMAL_FLAT -> primaryFg.copy(alpha = 0.16f)
        ExpandedCardStyle.NEON_STUDIO -> Color(0xFF60A5FA).copy(alpha = 0.34f)
        ExpandedCardStyle.LIQUID_GLASS -> primaryFg.copy(alpha = 0.22f)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Pinned header: icon, type label, relative time, Back button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(primaryFg.copy(alpha = 0.10f))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.backBtn,
                    tint = primaryFg,
                    modifier = Modifier.size(16.dp)
                )
            }
            Icon(
                imageVector = if (item.isNote) Icons.Rounded.NoteAlt else Icons.Rounded.ContentCopy,
                contentDescription = null,
                tint = itemAccent,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = if (item.isNote) strings.pocketNoteLabel else strings.pocketClipLabel,
                color = primaryFg,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (item.timestamp > 0L) {
                Text(
                    text = formatRelativeTime(item.timestamp, strings),
                    color = mutedFg,
                    fontSize = 10.sp
                )
            }
        }

        // Scrollable full-text body (matching NotificationExpandedBody style)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(readerBg)
                .border(0.75.dp, readerBorder, RoundedCornerShape(12.dp))
                .heightIn(max = maxTextHeight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(readerScrollState)
                    .padding(
                        start = 11.dp,
                        end = if (readerScrollState.maxValue > 0) 15.dp else 11.dp,
                        top = 10.dp,
                        bottom = 10.dp
                    )
            ) {
                Text(
                    text = item.text,
                    color = primaryFg.copy(alpha = 0.98f),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    style = TextStyle(shadow = glassTextShadowFor(primaryFg))
                )
            }
            VerticalScrollIndicatorBar(
                scrollState = readerScrollState,
                accent = itemAccent.copy(alpha = 0.80f),
                trackColor = primaryFg.copy(alpha = 0.14f)
            )
        }

        // Explicit Copy + Delete actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isEditorial) primaryFg.copy(alpha = 0.12f) else accentBlue.copy(alpha = 0.16f))
                    .border(
                        0.8.dp,
                        if (isEditorial) primaryFg.copy(alpha = 0.28f) else accentBlue.copy(alpha = 0.45f),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable(onClick = onCopy)
                    .padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = if (isEditorial) primaryFg else accentBlue,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isCopied) strings.copiedToast else strings.copyBtn,
                    color = if (isEditorial) primaryFg else accentBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(deleteTint.copy(alpha = 0.15f))
                    .border(0.8.dp, deleteTint.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = deleteTint,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = strings.deleteBtn,
                    color = deleteTint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private val OtpContextRegex = Regex(
    "(?i)(?:code|otp|pin|passcode|verification|verify|كود|رمز|تفعيل|تحقق|سرى|سري)\\D{0,18}(\\d{4,8})\\b|\\b(\\d{4,8})\\D{0,18}(?:is your|verification|code|otp|كود|رمز|تحقق|تفعيل)"
)

private fun extractOtpCode(text: String): String? {
    if (text.length < 4 || text.length > 600) return null
    var run = 0
    for (i in 0 until text.length) {
        if (text[i] in '0'..'9') {
            run++
            if (run >= 4) break
        } else {
            run = 0
        }
    }
    if (run < 4) return null
    val m = OtpContextRegex.find(text) ?: return null
    return m.groups[1]?.value ?: m.groups[2]?.value
}

private fun formatRelativeTime(timestampMs: Long, strings: com.falcon.notch.ui.i18n.FalconStrings): String {
    val diffMin = ((System.currentTimeMillis() - timestampMs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 1L -> strings.justNowLabel
        diffMin < 60L -> "$diffMin${strings.minutesAgoSuffix}"
        else -> "${diffMin / 60}h"
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}
