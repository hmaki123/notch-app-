package com.falcon.notch.overlay

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.falcon.notch.data.AppLanguage
import com.falcon.notch.data.CalibrationPreviewMode
import com.falcon.notch.data.CameraPosition
import com.falcon.notch.data.IconFrameStyle
import com.falcon.notch.data.NotchSettings
import com.falcon.notch.state.IslandActivity
import com.falcon.notch.state.NavDirection
import com.falcon.notch.state.SystemPopupKind
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Aligns compact notch content cleanly around the physical camera punch-hole
 * in RIGHT (default), CENTER, or LEFT position — nothing ever overlaps the camera lens!
 */
@Composable
fun CameraSplitRow(
    cameraGapWidth: Dp = 34.dp,
    cameraPosition: CameraPosition = CameraPosition.RIGHT,
    showCameraAlignmentGuide: Boolean = false,
    guideColor: Color = Color(0xFF38BDF8),
    contentScale: Float = 1.0f,
    contentOffsetX: Float = 0f,
    contentOffsetY: Float = 0f,
    leftContent: @Composable BoxScope.() -> Unit,
    rightContent: @Composable BoxScope.() -> Unit
) {
    val userLayoutDir = LocalLayoutDirection.current
    val wingTransformMod = Modifier.graphicsLayer {
        val s = contentScale.coerceIn(0.65f, 1.35f)
        scaleX = s
        scaleY = s
        translationX = contentOffsetX * density
        translationY = contentOffsetY * density
    }

    val cameraDeadZone: @Composable () -> Unit = {
        Box(
            modifier = Modifier.width(cameraGapWidth),
            contentAlignment = Alignment.Center
        ) {
            if (showCameraAlignmentGuide) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .border(1.4.dp, guideColor, CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                )
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (cameraPosition) {
                CameraPosition.RIGHT -> {
                    // Main content cleanly fills the left area; camera dead-zone sits on the RIGHT!
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .then(wingTransformMod),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier.weight(1f, fill = false),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides userLayoutDir) {
                                leftContent()
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(contentAlignment = Alignment.CenterEnd) {
                            CompositionLocalProvider(LocalLayoutDirection provides userLayoutDir) {
                                rightContent()
                            }
                        }
                    }
                    cameraDeadZone()
                }

                CameraPosition.LEFT -> {
                    // Camera dead-zone sits on the LEFT; main content cleanly fills the right area!
                    cameraDeadZone()
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .then(wingTransformMod),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier.weight(1f, fill = false),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides userLayoutDir) {
                                leftContent()
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(contentAlignment = Alignment.CenterEnd) {
                            CompositionLocalProvider(LocalLayoutDirection provides userLayoutDir) {
                                rightContent()
                            }
                        }
                    }
                }

                CameraPosition.CENTER -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                            .then(wingTransformMod),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides userLayoutDir) {
                            leftContent()
                        }
                    }
                    cameraDeadZone()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                            .then(wingTransformMod),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides userLayoutDir) {
                            rightContent()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompactPillContent(
    activity: IslandActivity?,
    settings: NotchSettings,
    isGamingMode: Boolean,
    isCalibrationPreview: Boolean,
    calibrationPreviewMode: CalibrationPreviewMode = CalibrationPreviewMode.PILL_RING,
    unreadNotifCount: Int = 0
) {
    val gap = settings.cameraGapWidth.dp
    val camPos = settings.cameraPosition
    val effBgArgb = resolveCompactPillBgColor(
        settings = settings,
        activeForDisplay = activity,
        isCalibrationPreview = isCalibrationPreview,
        calibrationPreviewMode = calibrationPreviewMode
    )
    val effRimArgb = resolveCompactPillRimColor(
        settings = settings,
        activeForDisplay = activity,
        isCalibrationPreview = isCalibrationPreview,
        calibrationPreviewMode = calibrationPreviewMode
    )
    val (contentScale, contentOffsetX, contentOffsetY) = resolveCompactContentTransform(
        settings = settings,
        activeForDisplay = activity,
        isCalibrationPreview = isCalibrationPreview,
        calibrationPreviewMode = calibrationPreviewMode
    )
    val fgColor = notchForegroundColor(effBgArgb)
    val badgeBorderColor = if (effBgArgb != 0L) Color(effBgArgb) else Color(0xFF060A13)
    val idleAccent = Color(if (settings.idleAccentColor != 0L) settings.idleAccentColor else 0xFF38BDF8L)
    val guideAccent = if (effRimArgb != 0L) Color(effRimArgb) else idleAccent
    val idleTextFg = if (settings.idleTextColor != 0L) Color(settings.idleTextColor) else fgColor
    val notifCustomAccent = if (settings.notifAccentColor != 0L) Color(settings.notifAccentColor) else null
    val notifTextFg = if (settings.notifTextColor != 0L) Color(settings.notifTextColor) else fgColor
    val musicCustomAccent = if (settings.musicAccentColor != 0L) Color(settings.musicAccentColor) else null
    val musicWaveClr = resolveMusicWaveColor(settings)
    val musicTextFg = if (settings.musicTextColor != 0L) Color(settings.musicTextColor) else fgColor
    val showWideMusicTitle = if (camPos == CameraPosition.CENTER) {
        settings.compactWidth >= 176f
    } else {
        settings.compactWidth >= 146f
    }
    val alertVector = resolveAlertIconVector(settings.alertIconStyle)
    val musicVector = resolveMusicIconVector(settings.musicIconStyle)
    val callCustomAccent = if (settings.callAccentColor != 0L) Color(settings.callAccentColor) else Color(0xFF22C55E)
    val callCustomText = if (settings.callTextColor != 0L) Color(settings.callTextColor) else fgColor
    val timerCustomAccent = if (settings.timerAccentColor != 0L) Color(settings.timerAccentColor) else Color(0xFFF59E0B)
    val navCustomAccent = if (settings.navAccentColor != 0L) Color(settings.navAccentColor) else Color(0xFF60A5FA)
    val downloadCustomAccent = if (settings.downloadAccentColor != 0L) Color(settings.downloadAccentColor) else Color(0xFF22D3EE)
    val sysCustomAccent = if (settings.systemPopupAccentColor != 0L) Color(settings.systemPopupAccentColor) else null

    // Calibration preview: live cyan punch-hole ring + non-destructive mode samples for EVERY feature!
    if (isCalibrationPreview) {
        when (calibrationPreviewMode) {
            CalibrationPreviewMode.NOTIFICATION_PILL -> {
                val accent = notifCustomAccent ?: Color(0xFF60A5FA)
                val sampleTitle = if (settings.language == AppLanguage.ARABIC) "أحمد مصطفى" else "Ahmed Mostafa"
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    showCameraAlignmentGuide = true,
                    guideColor = guideAccent,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                NotchIconContainer(
                                    frameStyle = settings.notifIconFrameStyle,
                                    size = 22.dp,
                                    accentColor = accent
                                ) {
                                    Icon(
                                        imageVector = alertVector,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                if (camPos != CameraPosition.CENTER) {
                                    NotchMarqueeText(
                                        text = sampleTitle,
                                        color = notifTextFg,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }
                        }
                    },
                    rightContent = {
                        if (camPos == CameraPosition.CENTER) {
                            NotchMarqueeText(
                                text = sampleTitle,
                                color = notifTextFg,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            IdleIndicatorMark(
                                style = settings.idleIndicatorStyle,
                                color = accent,
                                sizeDp = 7.dp
                            )
                        }
                    }
                )
            }
            CalibrationPreviewMode.MUSIC_PILL -> {
                val musicNoteTint = musicCustomAccent ?: musicWaveClr
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    showCameraAlignmentGuide = true,
                    guideColor = guideAccent,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                NotchIconContainer(
                                    frameStyle = settings.musicIconFrameStyle,
                                    size = 21.dp,
                                    accentColor = musicNoteTint
                                ) {
                                    Icon(
                                        imageVector = musicVector,
                                        contentDescription = null,
                                        tint = musicNoteTint,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                if (showWideMusicTitle) {
                                    NotchMarqueeText(
                                        text = "Midnight Glass",
                                        color = musicTextFg,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }
                        }
                    },
                    rightContent = {
                        AudioVisualizerBars(
                            isPlaying = settings.enableMusicVisualizer,
                            color = musicWaveClr,
                            barHeightMax = 14.dp,
                            waveStyle = settings.musicWaveStyle
                        )
                    }
                )
            }
            CalibrationPreviewMode.CALL_PILL -> {
                val sampleCaller = if (settings.language == AppLanguage.ARABIC) "أحمد مصطفى" else "Ahmed"
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    showCameraAlignmentGuide = true,
                    guideColor = guideAccent,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                NotchIconContainer(
                                    frameStyle = settings.expandedIconFrameStyle,
                                    size = 22.dp,
                                    accentColor = callCustomAccent
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = null,
                                        tint = callCustomAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                if (camPos != CameraPosition.CENTER) {
                                    NotchMarqueeText(
                                        text = sampleCaller,
                                        color = callCustomText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }
                        }
                    },
                    rightContent = {
                        if (camPos == CameraPosition.CENTER) {
                            Text(
                                text = "02:45",
                                color = callCustomAccent,
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum",
                                    shadow = glassTextShadowFor(callCustomAccent)
                                ),
                                maxLines = 1
                            )
                        } else {
                            AudioVisualizerBars(
                                isPlaying = true,
                                color = callCustomAccent,
                                barHeightMax = 13.dp
                            )
                        }
                    }
                )
            }
            CalibrationPreviewMode.TIMER_PILL -> {
                val sampleTimerLabel = if (settings.language == AppLanguage.ARABIC) "تركيز" else "Focus"
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    showCameraAlignmentGuide = true,
                    guideColor = guideAccent,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = timerCustomAccent, modifier = Modifier.size(15.dp))
                                if (camPos != CameraPosition.CENTER && settings.compactWidth >= 132f) {
                                    NotchMarqueeText(
                                        text = sampleTimerLabel,
                                        color = fgColor.copy(alpha = 0.88f),
                                        fontSize = 10.sp,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }
                        }
                    },
                    rightContent = {
                        Text(
                            text = "14:52",
                            color = timerCustomAccent,
                            style = TextStyle(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                                shadow = glassTextShadowFor(timerCustomAccent)
                            ),
                            maxLines = 1
                        )
                    }
                )
            }
            CalibrationPreviewMode.NAV_PILL -> {
                val sampleDist = if (settings.language == AppLanguage.ARABIC) "250 م" else "250 m"
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    showCameraAlignmentGuide = true,
                    guideColor = guideAccent,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = navCustomAccent, modifier = Modifier.size(17.dp))
                    },
                    rightContent = {
                        NotchMarqueeText(
                            text = sampleDist,
                            color = fgColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }
            CalibrationPreviewMode.DOWNLOAD_PILL -> {
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    showCameraAlignmentGuide = true,
                    guideColor = guideAccent,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = downloadCustomAccent, modifier = Modifier.size(16.dp))
                    },
                    rightContent = {
                        Text(
                            text = "72%",
                            color = downloadCustomAccent,
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                                shadow = glassTextShadowFor(downloadCustomAccent)
                            ),
                            maxLines = 1
                        )
                    }
                )
            }
            CalibrationPreviewMode.SYSTEM_PILL -> {
                val chargeTint = sysCustomAccent ?: Color(0xFF22C55E)
                val chargeLabel = if (settings.language == AppLanguage.ARABIC) "شحن" else "Charge"
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    showCameraAlignmentGuide = true,
                    guideColor = guideAccent,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = chargeTint, modifier = Modifier.size(16.dp))
                                if (camPos != CameraPosition.CENTER) {
                                    NotchMarqueeText(
                                        text = chargeLabel,
                                        color = fgColor,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }
                        }
                    },
                    rightContent = {
                        Text(
                            text = "84%",
                            color = chargeTint,
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                                shadow = glassTextShadowFor(chargeTint)
                            ),
                            maxLines = 1
                        )
                    }
                )
            }
            CalibrationPreviewMode.PILL_RING -> {
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    showCameraAlignmentGuide = true,
                    guideColor = guideAccent,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            IdleIndicatorMark(
                                style = settings.idleIndicatorStyle,
                                color = idleAccent,
                                sizeDp = 7.dp
                            )
                            if (settings.compactWidth >= 132f) {
                                Text(
                                    text = "${settings.compactWidth.toInt()}×${settings.compactHeight.toInt()}",
                                    color = idleAccent,
                                    style = TextStyle(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    rightContent = {
                        if (settings.compactWidth >= 132f) {
                            Text(
                                text = "${settings.cameraGapWidth.toInt()}g",
                                color = idleTextFg.copy(alpha = 0.78f),
                                style = TextStyle(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1
                            )
                        } else {
                            IdleIndicatorMark(
                                style = settings.idleIndicatorStyle,
                                color = idleTextFg.copy(alpha = 0.72f),
                                sizeDp = 6.dp
                            )
                        }
                    }
                )
            }
        }
        return
    }

    // Idle Always-On pill: indicator + crisp live clock
    if (activity == null) {
        var clockText by remember { mutableStateOf(formatShortClock()) }
        LaunchedEffect(Unit) {
            while (true) {
                clockText = formatShortClock()
                delay(15_000L)
            }
        }
        CameraSplitRow(
            cameraGapWidth = gap,
            cameraPosition = camPos,
            contentScale = contentScale,
            contentOffsetX = contentOffsetX,
            contentOffsetY = contentOffsetY,
            leftContent = {
                IdleIndicatorMark(
                    style = settings.idleIndicatorStyle,
                    color = idleAccent.copy(alpha = 0.92f),
                    sizeDp = 7.dp
                )
            },
            rightContent = {
                Text(
                    text = clockText,
                    color = idleTextFg.copy(alpha = 0.96f),
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        shadow = glassTextShadowFor(idleTextFg)
                    ),
                    maxLines = 1
                )
            }
        )
        return
    }

    when (activity) {
        is IslandActivity.MusicSession -> {
            val accent = musicCustomAccent ?: Color(activity.accentColor)
            val waveTint = musicWaveClr
            CameraSplitRow(
                cameraGapWidth = gap,
                cameraPosition = camPos,
                contentScale = contentScale,
                contentOffsetX = contentOffsetX,
                contentOffsetY = contentOffsetY,
                leftContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.size(23.dp)) {
                                if (activity.albumArt != null) {
                                    val img = rememberNotchImageBitmap(activity.albumArt)
                                    val artShape = when (settings.musicIconFrameStyle) {
                                        IconFrameStyle.FRAMELESS -> RoundedCornerShape(4.dp)
                                        IconFrameStyle.CIRCLE, IconFrameStyle.OUTLINE_GLOW, IconFrameStyle.CAPSULE -> CircleShape
                                        IconFrameStyle.SQUIRCLE -> RoundedCornerShape(6.dp)
                                    }
                                    Image(
                                        bitmap = img,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(artShape)
                                            .then(
                                                if (settings.musicIconFrameStyle == IconFrameStyle.OUTLINE_GLOW) {
                                                    Modifier.border(1.2.dp, accent, artShape)
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                        contentScale = ContentScale.Crop,
                                        filterQuality = FilterQuality.High
                                    )
                                } else {
                                    NotchIconContainer(
                                        frameStyle = settings.musicIconFrameStyle,
                                        size = 22.dp,
                                        accentColor = accent
                                    ) {
                                        Icon(
                                            imageVector = musicVector,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                // Real running app icon mini-badge on bottom-right corner of album art!
                                if (activity.appIcon != null && activity.appIcon != activity.albumArt) {
                                    val badgeImg = rememberNotchImageBitmap(activity.appIcon)
                                    Image(
                                        bitmap = badgeImg,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, badgeBorderColor, CircleShape),
                                        contentScale = ContentScale.Crop,
                                        filterQuality = FilterQuality.High
                                    )
                                }
                                if (unreadNotifCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEF4444))
                                            .border(1.dp, badgeBorderColor, CircleShape)
                                    )
                                }
                            }
                            if (showWideMusicTitle) {
                                NotchMarqueeText(
                                    text = activity.title,
                                    color = musicTextFg,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                    }
                },
                rightContent = {
                    if (settings.enableMusicVisualizer) {
                        AudioVisualizerBars(
                            isPlaying = activity.isPlaying,
                            color = waveTint,
                            barHeightMax = 14.dp,
                            waveStyle = settings.musicWaveStyle
                        )
                    } else {
                        Icon(
                            imageVector = musicVector,
                            contentDescription = null,
                            tint = waveTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            )
        }

        // Ultra-clean Notification pill: Sender Avatar + App Icon (NO app name text!) + Scrolling Sender Name!
        is IslandActivity.IncomingNotification -> {
            val accent = notifCustomAccent ?: Color(activity.accentColor)
            val primaryLeftIconBlock: @Composable () -> Unit = {
                val mainBmp = activity.icon ?: activity.appIcon
                if (mainBmp != null) {
                    val img = rememberNotchImageBitmap(mainBmp)
                    val notifShape = when (settings.notifIconFrameStyle) {
                        IconFrameStyle.FRAMELESS -> RoundedCornerShape(4.dp)
                        IconFrameStyle.SQUIRCLE -> RoundedCornerShape(7.dp)
                        else -> CircleShape
                    }
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        modifier = Modifier
                            .size(23.dp)
                            .clip(notifShape)
                            .then(
                                if (settings.notifIconFrameStyle == IconFrameStyle.OUTLINE_GLOW) {
                                    Modifier.border(1.2.dp, accent, notifShape)
                                } else {
                                    Modifier
                                }
                            ),
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High
                    )
                } else {
                    NotchIconContainer(
                        frameStyle = settings.notifIconFrameStyle,
                        size = 22.dp,
                        accentColor = accent
                    ) {
                        Icon(
                            imageVector = alertVector,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (camPos == CameraPosition.CENTER) {
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                primaryLeftIconBlock()
                                if (activity.hasContactAvatar && activity.appIcon != null) {
                                    val badgeImg = rememberNotchImageBitmap(activity.appIcon)
                                    Image(
                                        bitmap = badgeImg,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop,
                                        filterQuality = FilterQuality.High
                                    )
                                }
                            }
                        }
                    },
                    rightContent = {
                        NotchMarqueeText(
                            text = activity.title,
                            color = notifTextFg,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            } else {
                // RIGHT or LEFT camera: Avatar/Icon FLUSH on FAR LEFT + Scrolling Sender Name + Real App Icon!
                CameraSplitRow(
                    cameraGapWidth = gap,
                    cameraPosition = camPos,
                    contentScale = contentScale,
                    contentOffsetX = contentOffsetX,
                    contentOffsetY = contentOffsetY,
                    leftContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                primaryLeftIconBlock()
                                NotchMarqueeText(
                                    text = activity.title,
                                    color = notifTextFg,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                    },
                    rightContent = {
                        if (activity.hasContactAvatar && activity.appIcon != null) {
                            val appImg = rememberNotchImageBitmap(activity.appIcon)
                            Image(
                                bitmap = appImg,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.High
                            )
                        }
                    }
                )
            }
        }

        is IslandActivity.ActiveCall -> {
            val callAccent = if (settings.callAccentColor != 0L) Color(settings.callAccentColor) else Color(0xFF7DD3FC)
            val callText = if (settings.callTextColor != 0L) Color(settings.callTextColor) else fgColor
            CameraSplitRow(
                cameraGapWidth = gap,
                cameraPosition = camPos,
                contentScale = contentScale,
                contentOffsetX = contentOffsetX,
                contentOffsetY = contentOffsetY,
                leftContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.size(23.dp)) {
                                if (activity.icon != null) {
                                    val img = rememberNotchImageBitmap(activity.icon)
                                    Image(
                                        bitmap = img,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop,
                                        filterQuality = FilterQuality.High
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(callAccent.copy(alpha = 0.28f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Call,
                                            contentDescription = null,
                                            tint = callAccent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                if (activity.appIcon != null && activity.appIcon != activity.icon) {
                                    val appImg = rememberNotchImageBitmap(activity.appIcon)
                                    Image(
                                        bitmap = appImg,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, badgeBorderColor, CircleShape),
                                        contentScale = ContentScale.Crop,
                                        filterQuality = FilterQuality.High
                                    )
                                }
                            }
                            NotchMarqueeText(
                                text = activity.callerName,
                                color = callText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                },
                rightContent = {
                    AudioVisualizerBars(
                        isPlaying = true,
                        color = callAccent,
                        barHeightMax = 13.dp
                    )
                }
            )
        }

        is IslandActivity.SystemPopup -> {
            val icon = when (activity.kind) {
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
            val accent = sysCustomAccent ?: Color(activity.accentColor)

            CameraSplitRow(
                cameraGapWidth = gap,
                cameraPosition = camPos,
                contentScale = contentScale,
                contentOffsetX = contentOffsetX,
                contentOffsetY = contentOffsetY,
                leftContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            NotchMarqueeText(
                                text = activity.title,
                                color = fgColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                },
                rightContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (activity.progress != null && settings.compactWidth >= 122f) {
                            LinearProgressIndicator(
                                progress = { activity.progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = accent,
                                trackColor = fgColor.copy(alpha = 0.22f)
                            )
                        }
                        if (activity.subtitle.isNotBlank()) {
                            NotchMarqueeText(
                                text = activity.subtitle,
                                color = accent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }
            )
        }

        is IslandActivity.TimerActivity -> {
            val mm = activity.remainingSeconds / 60
            val ss = activity.remainingSeconds % 60
            val accent = if (settings.timerAccentColor != 0L) Color(settings.timerAccentColor) else Color(activity.accentColor)
            CameraSplitRow(
                cameraGapWidth = gap,
                cameraPosition = camPos,
                contentScale = contentScale,
                contentOffsetX = contentOffsetX,
                contentOffsetY = contentOffsetY,
                leftContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                            if (settings.compactWidth >= 132f) {
                                NotchMarqueeText(
                                    text = activity.label,
                                    color = fgColor.copy(alpha = 0.88f),
                                    fontSize = 10.sp,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                    }
                },
                rightContent = {
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", mm, ss),
                        color = accent,
                        style = TextStyle(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                            shadow = glassTextShadowFor(accent)
                        ),
                        maxLines = 1
                    )
                }
            )
        }

        is IslandActivity.DownloadActivity -> {
            val pct = if (activity.max > 0) ((activity.progress * 100) / activity.max).coerceIn(0, 100) else 0
            val accent = if (settings.downloadAccentColor != 0L) Color(settings.downloadAccentColor) else Color(activity.accentColor)
            CameraSplitRow(
                cameraGapWidth = gap,
                cameraPosition = camPos,
                contentScale = contentScale,
                contentOffsetX = contentOffsetX,
                contentOffsetY = contentOffsetY,
                leftContent = {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                },
                rightContent = {
                    Text(
                        text = "$pct%",
                        color = accent,
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            shadow = glassTextShadowFor(accent)
                        ),
                        maxLines = 1
                    )
                }
            )
        }

        is IslandActivity.NavigationActivity -> {
            val navIcon = navDirectionIcon(activity.direction)
            val accent = if (settings.navAccentColor != 0L) Color(settings.navAccentColor) else Color(activity.accentColor)
            CameraSplitRow(
                cameraGapWidth = gap,
                cameraPosition = camPos,
                contentScale = contentScale,
                contentOffsetX = contentOffsetX,
                contentOffsetY = contentOffsetY,
                leftContent = {
                    Icon(navIcon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                },
                rightContent = {
                    NotchMarqueeText(
                        text = activity.distanceText.ifBlank { activity.instruction },
                        color = fgColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }

        is IslandActivity.NetSpeedActivity -> {
            CameraSplitRow(
                cameraGapWidth = gap,
                cameraPosition = camPos,
                contentScale = contentScale,
                contentOffsetX = contentOffsetX,
                contentOffsetY = contentOffsetY,
                leftContent = {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(15.dp))
                },
                rightContent = {
                    Text(
                        text = activity.downloadText,
                        color = fgColor,
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            shadow = glassTextShadowFor(fgColor)
                        ),
                        maxLines = 1
                    )
                }
            )
        }
    }
}

fun navDirectionIcon(direction: NavDirection) = when (direction) {
    NavDirection.LEFT -> Icons.AutoMirrored.Rounded.ArrowBack
    NavDirection.RIGHT -> Icons.AutoMirrored.Rounded.ArrowForward
    NavDirection.U_TURN -> Icons.Rounded.UTurnLeft
    NavDirection.DESTINATION -> Icons.Rounded.Place
    NavDirection.STRAIGHT -> Icons.Rounded.ArrowUpward
}

@Composable
fun SplitSecondaryBubbleContent(
    activity: IslandActivity,
    settings: NotchSettings = NotchSettings()
) {
    val icon = when (activity) {
        is IslandActivity.MusicSession -> resolveMusicIconVector(settings.musicIconStyle)
        is IslandActivity.TimerActivity -> Icons.Rounded.Timer
        is IslandActivity.ActiveCall -> Icons.Rounded.Call
        is IslandActivity.DownloadActivity -> Icons.Rounded.Download
        is IslandActivity.NavigationActivity -> Icons.Rounded.Place
        is IslandActivity.NetSpeedActivity -> Icons.Rounded.Speed
        else -> resolveAlertIconVector(settings.alertIconStyle)
    }

    Box(contentAlignment = Alignment.Center) {
        if (activity is IslandActivity.MusicSession && activity.albumArt != null) {
            val img = rememberNotchImageBitmap(activity.albumArt)
            Image(
                bitmap = img,
                contentDescription = null,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High
            )
        } else if (activity is IslandActivity.TimerActivity) {
            val label = if (activity.remainingSeconds < 60) {
                "${activity.remainingSeconds}s"
            } else {
                "${activity.remainingSeconds / 60}m"
            }
            Text(
                text = label,
                color = Color(activity.accentColor),
                style = TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(activity.accentColor),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun formatShortClock(): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date())
