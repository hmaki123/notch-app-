package com.falcon.notch.ui.screens

import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.falcon.notch.data.AlertIconStyle
import com.falcon.notch.data.AnimationSpeedPreset
import com.falcon.notch.data.AppLanguage
import com.falcon.notch.data.CalibrationPreviewMode
import com.falcon.notch.data.CameraPosition
import com.falcon.notch.data.DesignThemeSpec
import com.falcon.notch.data.ExpandedCardStyle
import com.falcon.notch.data.GlassStyle
import com.falcon.notch.data.IconFrameStyle
import com.falcon.notch.data.IdleIndicatorStyle
import com.falcon.notch.data.MusicIconStyle
import com.falcon.notch.data.MusicWaveStyle
import com.falcon.notch.data.NotchSettings
import com.falcon.notch.overlay.AudioVisualizerBars
import com.falcon.notch.overlay.CompactPillContent
import com.falcon.notch.overlay.ExpandedCardPreviewContent
import com.falcon.notch.overlay.IdleIndicatorMark
import com.falcon.notch.overlay.LiquidGlassContainer
import com.falcon.notch.overlay.NotchIconContainer
import com.falcon.notch.overlay.cardForegroundColor
import com.falcon.notch.overlay.notchForegroundColor
import com.falcon.notch.overlay.resolveAlertIconVector
import com.falcon.notch.overlay.resolveCompactPillBgColor
import com.falcon.notch.overlay.resolveCompactPillOpacity
import com.falcon.notch.overlay.resolveCompactPillRimColor
import com.falcon.notch.overlay.resolveExpandedCardBgColor
import com.falcon.notch.overlay.resolveExpandedCardOpacity
import com.falcon.notch.overlay.resolveExpandedCardRimColor
import com.falcon.notch.overlay.resolveMusicIconVector
import com.falcon.notch.overlay.resolveMusicWaveColor
import com.falcon.notch.state.ExpandedPanel
import com.falcon.notch.state.IslandDisplayState
import com.falcon.notch.state.IslandSnapshot
import com.falcon.notch.state.IslandStateEngine
import com.falcon.notch.ui.i18n.FalconStrings
import com.falcon.notch.ui.i18n.LocalStrings
import com.falcon.notch.ui.theme.EditorialOutlinedButton
import com.falcon.notch.ui.theme.EditorialRowDivider
import com.falcon.notch.ui.theme.EditorialSlider
import com.falcon.notch.ui.theme.LocalFalconPalette
import com.falcon.notch.ui.theme.rememberEditorialBuzz
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private enum class StudioFeature(
    val pillMode: CalibrationPreviewMode,
    val cardSampleKind: Int,
    val icon: ImageVector,
    val supportsCompactPill: Boolean = true,
    val supportsExpandedCard: Boolean = true
) {
    MUSIC(CalibrationPreviewMode.MUSIC_PILL, 0, Icons.Rounded.MusicNote),
    ALERTS(CalibrationPreviewMode.NOTIFICATION_PILL, 1, Icons.Rounded.Notifications),
    CALLS(CalibrationPreviewMode.CALL_PILL, 2, Icons.Rounded.Call),
    IDLE(CalibrationPreviewMode.PILL_RING, 0, Icons.Rounded.RadioButtonChecked, supportsCompactPill = true, supportsExpandedCard = false),
    TIMER(CalibrationPreviewMode.TIMER_PILL, 3, Icons.Rounded.Timer),
    MAPS(CalibrationPreviewMode.NAV_PILL, 5, Icons.Rounded.Place),
    DOWNLOAD(CalibrationPreviewMode.DOWNLOAD_PILL, 6, Icons.Rounded.Download),
    SYSTEM(CalibrationPreviewMode.SYSTEM_PILL, 7, Icons.Rounded.BatteryChargingFull),
    POCKET(CalibrationPreviewMode.PILL_RING, 4, Icons.Rounded.NoteAlt, supportsCompactPill = false, supportsExpandedCard = true);

    fun label(s: FalconStrings): String = when (this) {
        MUSIC -> s.featureMusic
        ALERTS -> s.featureNotif
        CALLS -> s.featureCall
        IDLE -> s.featureIdle
        TIMER -> s.featureTimer
        MAPS -> s.featureNav
        DOWNLOAD -> s.featureDownload
        SYSTEM -> s.featureSystem
        POCKET -> s.featurePocket
    }
}

@Composable
fun DesignCalibrationScreen(
    listState: LazyListState,
    settings: NotchSettings,
    snapshot: IslandSnapshot,
    canDrawOverlays: Boolean,
    isAccessibilityReady: Boolean,
    engine: IslandStateEngine,
    onUpdateSettings: ((NotchSettings) -> NotchSettings) -> Unit,
    onResetCalibration: () -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current
    val context = LocalContext.current
    val buzz = rememberEditorialBuzz()
    val scope = rememberCoroutineScope()
    val isAr = settings.language == AppLanguage.ARABIC

    val previewActuallyVisible = settings.masterEnabled && (
        snapshot.isOverlayHostConnected ||
            (isAccessibilityReady && snapshot.isAccessibilityConnected) ||
            (canDrawOverlays && snapshot.isNotificationListenerConnected)
        )

    var selectedFeature by remember { mutableStateOf(StudioFeature.MUSIC) }
    var stageShowsCard by remember { mutableStateOf(true) }
    var activeStudioTab by remember { mutableIntStateOf(0) } // 0=Colors, 1=Card&Shapes, 2=Sizes, 3=Themes
    var editCardShellInsteadOfFeature by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    engine.onScreenWake(isStillLocked = false)
                    engine.setCalibrationPreview(true, selectedFeature.pillMode, selectedFeature.cardSampleKind)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> {
                    if (engine.snapshot.value.displayState == IslandDisplayState.EXPANDED &&
                        engine.snapshot.value.isCalibrationPreview
                    ) {
                        engine.collapse()
                    }
                    engine.setCalibrationPreview(false)
                }
                else -> Unit
            }
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            engine.onScreenWake(isStillLocked = false)
            engine.setCalibrationPreview(true, selectedFeature.pillMode, selectedFeature.cardSampleKind)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (engine.snapshot.value.displayState == IslandDisplayState.EXPANDED &&
                engine.snapshot.value.isCalibrationPreview
            ) {
                engine.collapse()
            }
            engine.setCalibrationPreview(false)
        }
    }

    val isShowingRealExpanded = snapshot.displayState == IslandDisplayState.EXPANDED
    val toggleRealTopOverlay = {
        if (isShowingRealExpanded) {
            engine.collapse()
        } else if (!settings.masterEnabled) {
            Toast.makeText(context, strings.demoNeedsMasterToast, Toast.LENGTH_SHORT).show()
        } else if (!previewActuallyVisible) {
            Toast.makeText(context, strings.demoNeedsServiceToast, Toast.LENGTH_SHORT).show()
        } else {
            engine.onScreenWake(isStillLocked = false)
            engine.setCalibrationPreview(true, selectedFeature.pillMode, selectedFeature.cardSampleKind)
            engine.expand(ExpandedPanel.ACTIVE_CONTENT)
        }
    }

    val selectFeature: (StudioFeature) -> Unit = { feat ->
        selectedFeature = feat
        editCardShellInsteadOfFeature = false
        engine.setPreviewAmbientDim(false)
        if (!feat.supportsExpandedCard) {
            stageShowsCard = false
        } else if (!feat.supportsCompactPill) {
            stageShowsCard = true
        }
        engine.setCalibrationPreview(true, feat.pillMode, feat.cardSampleKind)
    }

    val savedThemes = remember(settings.savedThemesJson) {
        DesignThemeSpec.parseThemeListJson(settings.savedThemesJson)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ══════════════════════════════════════════════════════════════════════
        // 1. STICKY LIVE OPTICAL STAGE (Always visible while you customize!)
        // ══════════════════════════════════════════════════════════════════════
        StickyLiveOpticalStage(
            settings = settings,
            selectedFeature = selectedFeature,
            stageShowsCard = stageShowsCard,
            isPreviewingGhost = snapshot.isPreviewingAmbientDim,
            isShowingRealExpanded = isShowingRealExpanded,
            previewActuallyVisible = previewActuallyVisible,
            isAr = isAr,
            onToggleStageView = { showCard ->
                buzz()
                stageShowsCard = showCard
                if (showCard) engine.setPreviewAmbientDim(false)
                if (!showCard) editCardShellInsteadOfFeature = false
                if (showCard && !selectedFeature.supportsExpandedCard) {
                    selectedFeature = StudioFeature.MUSIC
                    engine.setCalibrationPreview(true, StudioFeature.MUSIC.pillMode, StudioFeature.MUSIC.cardSampleKind)
                } else if (!showCard && !selectedFeature.supportsCompactPill) {
                    selectedFeature = StudioFeature.MUSIC
                    engine.setCalibrationPreview(true, StudioFeature.MUSIC.pillMode, StudioFeature.MUSIC.cardSampleKind)
                }
            },
            onToggleRealTopOverlay = {
                buzz()
                engine.setPreviewAmbientDim(false)
                toggleRealTopOverlay()
            },
            onSelectFeature = { feat ->
                buzz()
                selectFeature(feat)
            }
        )

        // ══════════════════════════════════════════════════════════════════════
        // 2. CLEAN 4-TAB STUDIO WORKSPACE BAR (Instant 0ms switching)
        // ══════════════════════════════════════════════════════════════════════
        StudioWorkspaceTabBar(
            activeTab = activeStudioTab,
            onSelectTab = { idx ->
                buzz()
                engine.setPreviewAmbientDim(false)
                activeStudioTab = idx
                scope.launch { listState.scrollToItem(0) }
            }
        )

        // ══════════════════════════════════════════════════════════════════════
        // 3. FOCUSED SCROLLABLE CONTROLS (Only the active tab's controls mount!)
        // ══════════════════════════════════════════════════════════════════════
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeStudioTab) {
                // ── TAB 0: COLORS & GLASS ──
                0 -> {
                    item(key = "tab0_feature_colors") {
                        ActiveFeatureColorCard(
                            feature = selectedFeature,
                            stageShowsCard = stageShowsCard,
                            editCardShell = editCardShellInsteadOfFeature,
                            settings = settings,
                            onToggleCardShell = { showShell ->
                                buzz()
                                editCardShellInsteadOfFeature = showShell
                            },
                            onUpdateSettings = onUpdateSettings
                        )
                    }

                    item(key = "tab0_global_glass") {
                        StudioSectionCard(
                            title = strings.modeCardBodyGroup,
                            subtitle = strings.globalGlassHint
                        ) {
                            GlassFinishGrid(
                                settings = settings,
                                onUpdateSettings = { tf ->
                                    engine.setPreviewAmbientDim(false)
                                    onUpdateSettings(tf)
                                }
                            )

                            EditorialRowDivider()

                            CalibrationSlider(
                                label = strings.glassTransparency,
                                value = settings.glassOpacity,
                                valueText = "${(settings.glassOpacity * 100).roundToInt()}%",
                                range = 0.12f..1.0f,
                                onChange = { v ->
                                    engine.setPreviewAmbientDim(false)
                                    val snapped = ((v * 20f).roundToInt() / 20f).coerceIn(0.12f, 1.0f)
                                    onUpdateSettings { it.copy(glassOpacity = snapped) }
                                }
                            )

                            CalibrationSlider(
                                label = strings.rimGlow,
                                value = settings.rimGlowIntensity,
                                valueText = "${(settings.rimGlowIntensity * 100).roundToInt()}%",
                                range = 0.0f..1.0f,
                                onChange = { v ->
                                    engine.setPreviewAmbientDim(false)
                                    val snapped = ((v * 20f).roundToInt() / 20f).coerceIn(0.0f, 1.0f)
                                    onUpdateSettings { it.copy(rimGlowIntensity = snapped) }
                                }
                            )
                        }
                    }

                    item(key = "tab0_ambient_ghost") {
                        val isGhostPreview = snapshot.isPreviewingAmbientDim
                        StudioSectionCard(
                            title = strings.ambientGhostTitle,
                            subtitle = strings.ambientGhostSubtitle,
                            headerAction = {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (isGhostPreview) p.sectionLabel.copy(alpha = 0.18f) else Color.Transparent)
                                        .border(
                                            width = 1.dp,
                                            color = if (isGhostPreview) p.sectionLabel else p.borderSubtle,
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                        .clickable {
                                            buzz()
                                            val next = !isGhostPreview
                                            if (next) stageShowsCard = false
                                            engine.setPreviewAmbientDim(next)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = strings.ambientGhostPreviewBtn,
                                        color = if (isGhostPreview) p.sectionLabel else p.textSecondary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        ) {
                            SettingSwitchLine(
                                title = strings.ambientGhostToggle,
                                subtitle = "",
                                checked = settings.enableAmbientDim,
                                onCheckedChange = { enabled ->
                                    if (!enabled) engine.setPreviewAmbientDim(false)
                                    onUpdateSettings { it.copy(enableAmbientDim = enabled) }
                                }
                            )

                            if (settings.enableAmbientDim) {
                                EditorialRowDivider()

                                CalibrationSlider(
                                    label = strings.ambientGhostOpacityLabel,
                                    value = settings.ambientDimOpacity,
                                    valueText = "${(settings.ambientDimOpacity * 100).roundToInt()}%",
                                    range = 0.08f..0.80f,
                                    onChange = { v ->
                                        stageShowsCard = false
                                        engine.setPreviewAmbientDim(true)
                                        val snapped = ((v * 50f).roundToInt() / 50f).coerceIn(0.08f, 0.80f)
                                        onUpdateSettings { it.copy(ambientDimOpacity = snapped) }
                                    }
                                )

                                CalibrationSlider(
                                    label = strings.ambientGhostDelayLabel,
                                    value = settings.ambientDimDelaySeconds.toFloat(),
                                    valueText = "${settings.ambientDimDelaySeconds} ${strings.secondsSuffix}",
                                    range = 2f..15f,
                                    onChange = { v ->
                                        onUpdateSettings { it.copy(ambientDimDelaySeconds = v.roundToInt().coerceIn(2, 15)) }
                                    }
                                )
                            }
                        }
                    }
                }

                // ── TAB 1: CARD STYLE, SHAPES & ELEMENTS ──
                1 -> {
                    item(key = "tab1_card_style") {
                        StudioSectionCard(title = strings.expandedCardStyleLabel) {
                            ExpandedCardStyleGrid(
                                selected = settings.expandedCardStyle,
                                onSelect = { style ->
                                    stageShowsCard = true
                                    onUpdateSettings { it.copy(expandedCardStyle = style) }
                                }
                            )
                        }
                    }

                    item(key = "tab1_shapes_icons") {
                        StudioSectionCard(
                            title = strings.tabShapes,
                            subtitle = "${strings.stageEditingPrefix} ${selectedFeature.label(strings)}"
                        ) {
                            FeatureShapesBlock(
                                feature = selectedFeature,
                                settings = settings,
                                onUpdateSettings = onUpdateSettings
                            )
                        }
                    }

                    item(key = "tab1_card_elements") {
                        StudioSectionCard(title = strings.modeCardElementsGroup) {
                            SettingSwitchLine(
                                title = strings.expandedShowTopBar,
                                subtitle = "",
                                checked = settings.expandedShowTopBar,
                                onCheckedChange = { c ->
                                    stageShowsCard = true
                                    onUpdateSettings { it.copy(expandedShowTopBar = c) }
                                }
                            )
                            EditorialRowDivider()
                            SettingSwitchLine(
                                title = strings.expandedShowQuickActions,
                                subtitle = "",
                                checked = settings.expandedShowQuickActions,
                                onCheckedChange = { c ->
                                    stageShowsCard = true
                                    onUpdateSettings { it.copy(expandedShowQuickActions = c) }
                                }
                            )
                            EditorialRowDivider()
                            SettingSwitchLine(
                                title = strings.expandedShowArtwork,
                                subtitle = "",
                                checked = settings.expandedShowArtwork,
                                onCheckedChange = { c ->
                                    stageShowsCard = true
                                    onUpdateSettings { it.copy(expandedShowArtwork = c) }
                                }
                            )
                            EditorialRowDivider()
                            SettingSwitchLine(
                                title = strings.expandedShowSeekBar,
                                subtitle = strings.expandedMusicOnlyNote,
                                checked = settings.expandedShowSeekBar,
                                onCheckedChange = { c ->
                                    stageShowsCard = true
                                    onUpdateSettings { it.copy(expandedShowSeekBar = c) }
                                }
                            )
                            EditorialRowDivider()
                            SettingSwitchLine(
                                title = strings.expandedShowMediaButtons,
                                subtitle = strings.expandedMusicOnlyNote,
                                checked = settings.expandedShowMediaButtons,
                                onCheckedChange = { c ->
                                    stageShowsCard = true
                                    onUpdateSettings { it.copy(expandedShowMediaButtons = c) }
                                }
                            )
                            EditorialRowDivider()
                            SettingSwitchLine(
                                title = strings.expandedShowBottomHandle,
                                subtitle = "",
                                checked = settings.expandedShowBottomHandle,
                                onCheckedChange = { c ->
                                    stageShowsCard = true
                                    onUpdateSettings { it.copy(expandedShowBottomHandle = c) }
                                }
                            )
                            if (!settings.expandedShowTopBar && !settings.expandedShowQuickActions && !settings.expandedShowBottomHandle) {
                                Text(
                                    text = strings.expandedNoCloseWarning,
                                    color = p.warning,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }

                // ── TAB 2: SIZES, POSITION & SPEED ──
                2 -> {
                    item(key = "tab2_compact_geometry") {
                        StudioSectionCard(title = strings.modeCompactSizeGroup) {
                            SegmentedChoiceRow(
                                label = strings.cameraPosLabel,
                                items = listOf(
                                    CameraPosition.RIGHT to strings.camPosLeft,
                                    CameraPosition.CENTER to strings.camPosCenter,
                                    CameraPosition.LEFT to strings.camPosRight
                                ),
                                selected = settings.cameraPosition,
                                onSelect = { pos ->
                                    stageShowsCard = false
                                    onUpdateSettings { it.copy(cameraPosition = pos) }
                                }
                            )
                            CalibrationSlider(
                                label = strings.horizontalOffset,
                                value = settings.offsetX,
                                valueText = "${settings.offsetX.roundToInt()} dp",
                                range = -140f..140f,
                                onChange = { v -> onUpdateSettings { it.copy(offsetX = v.roundToInt().toFloat()) } }
                            )
                            CalibrationSlider(
                                label = strings.verticalOffset,
                                value = settings.offsetY,
                                valueText = "${settings.offsetY.roundToInt()} dp",
                                range = -6f..48f,
                                onChange = { v -> onUpdateSettings { it.copy(offsetY = v.roundToInt().toFloat()) } }
                            )
                            CalibrationSlider(
                                label = strings.pillWidth,
                                value = settings.compactWidth,
                                valueText = "${settings.compactWidth.roundToInt()} dp",
                                range = 74f..220f,
                                onChange = { v ->
                                    stageShowsCard = false
                                    onUpdateSettings { it.copy(compactWidth = v.roundToInt().toFloat()) }
                                }
                            )
                            CalibrationSlider(
                                label = strings.pillHeight,
                                value = settings.compactHeight,
                                valueText = "${settings.compactHeight.roundToInt()} dp",
                                range = 22f..48f,
                                onChange = { v ->
                                    stageShowsCard = false
                                    onUpdateSettings { it.copy(compactHeight = v.roundToInt().toFloat()) }
                                }
                            )
                            CalibrationSlider(
                                label = strings.cameraGapLabel,
                                value = settings.cameraGapWidth,
                                valueText = "${settings.cameraGapWidth.roundToInt()} dp",
                                range = 20f..56f,
                                onChange = { v ->
                                    stageShowsCard = false
                                    onUpdateSettings { it.copy(cameraGapWidth = v.roundToInt().toFloat()) }
                                }
                            )
                            CalibrationSlider(
                                label = strings.cornerRoundness,
                                value = settings.cornerRadiusPercent.toFloat(),
                                valueText = "${settings.cornerRadiusPercent}%",
                                range = 8f..50f,
                                onChange = { v ->
                                    stageShowsCard = false
                                    onUpdateSettings { it.copy(cornerRadiusPercent = v.roundToInt()) }
                                }
                            )
                        }
                    }

                    item(key = "tab2_card_geometry") {
                        StudioSectionCard(title = strings.modeCardSizeGroup) {
                            CalibrationSlider(
                                label = strings.expandedWidthLabel,
                                value = settings.expandedWidthPercent.toFloat(),
                                valueText = "${settings.expandedWidthPercent}%",
                                range = 68f..100f,
                                onChange = { v ->
                                    stageShowsCard = true
                                    onUpdateSettings { it.copy(expandedWidthPercent = v.roundToInt()) }
                                }
                            )
                            CalibrationSlider(
                                label = strings.expandedHeightLabel,
                                value = settings.expandedHeightScale,
                                valueText = "${(settings.expandedHeightScale * 100f).roundToInt()}%",
                                range = 0.78f..1.38f,
                                onChange = { v ->
                                    stageShowsCard = true
                                    val snapped = ((v * 20f).roundToInt() / 20f).coerceIn(0.78f, 1.38f)
                                    onUpdateSettings { it.copy(expandedHeightScale = snapped) }
                                }
                            )
                            CalibrationSlider(
                                label = strings.expandedCornerLabel,
                                value = settings.expandedCornerRadius.toFloat(),
                                valueText = "${settings.expandedCornerRadius} dp",
                                range = 10f..36f,
                                onChange = { v ->
                                    stageShowsCard = true
                                    onUpdateSettings { it.copy(expandedCornerRadius = v.roundToInt()) }
                                }
                            )
                        }
                    }

                    item(key = "tab2_inner_content") {
                        InnerContentAdjustCard(
                            selectedFeature = selectedFeature,
                            stageShowsCard = stageShowsCard,
                            settings = settings,
                            onUpdateSettings = onUpdateSettings
                        )
                    }

                    item(key = "tab2_speed_reset") {
                        StudioSectionCard(title = strings.modeSpeedAndResetGroup) {
                            SegmentedChoiceRow(
                                label = strings.animationSpeedLabel,
                                items = listOf(
                                    AnimationSpeedPreset.BULLET to strings.speedBullet,
                                    AnimationSpeedPreset.FAST to strings.speedFast,
                                    AnimationSpeedPreset.SMOOTH to strings.speedSmooth
                                ),
                                selected = settings.animationSpeedPreset,
                                onSelect = { speed -> onUpdateSettings { it.copy(animationSpeedPreset = speed) } }
                            )
                            EditorialRowDivider()
                            SettingSwitchLine(
                                title = strings.hapticsToggle,
                                subtitle = "",
                                checked = settings.enableHaptics,
                                onCheckedChange = { c -> onUpdateSettings { it.copy(enableHaptics = c) } }
                            )
                            Spacer(Modifier.height(4.dp))
                            EditorialOutlinedButton(
                                text = strings.resetCalibration,
                                icon = Icons.Rounded.Refresh,
                                fullWidth = true,
                                onClick = {
                                    onResetCalibration()
                                    Toast.makeText(context, strings.calibrationResetToast, Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }

                // ── TAB 3: READY TEMPLATES & SAVED THEMES ──
                else -> {
                    item(key = "tab3_templates") {
                        TemplatesGalleryCard(
                            settings = settings,
                            isAr = isAr,
                            onApply = { tpl ->
                                buzz()
                                engine.applyDesignTheme(tpl)
                                Toast.makeText(context, strings.templateAppliedToast, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    item(key = "tab3_saved_themes") {
                        SavedThemesCard(
                            savedThemes = savedThemes,
                            isAr = isAr,
                            onSave = { name ->
                                buzz()
                                engine.saveCurrentTheme(name)
                                Toast.makeText(context, strings.themeSavedToast, Toast.LENGTH_SHORT).show()
                            },
                            onApply = { saved ->
                                buzz()
                                engine.applyDesignTheme(saved)
                                Toast.makeText(context, strings.templateAppliedToast, Toast.LENGTH_SHORT).show()
                            },
                            onDelete = { id ->
                                buzz()
                                engine.deleteSavedTheme(id)
                                Toast.makeText(context, strings.themeDeletedToast, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }

            item(key = "bottom_pad") {
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// STICKY LIVE OPTICAL STAGE
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun StickyLiveOpticalStage(
    settings: NotchSettings,
    selectedFeature: StudioFeature,
    stageShowsCard: Boolean,
    isPreviewingGhost: Boolean,
    isShowingRealExpanded: Boolean,
    previewActuallyVisible: Boolean,
    isAr: Boolean,
    onToggleStageView: (Boolean) -> Unit,
    onToggleRealTopOverlay: () -> Unit,
    onSelectFeature: (StudioFeature) -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.bg)
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact Stage Header: Editing indicator + [Notch | Card] + [Live Top]
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (previewActuallyVisible) p.success else p.warning)
                )
                Text(
                    text = "${strings.stageEditingPrefix} ${selectedFeature.label(strings)}",
                    color = p.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // [Notch | Card] clean segmented pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(p.subtleFill)
                        .border(1.dp, p.borderSubtle, RoundedCornerShape(999.dp))
                        .padding(2.dp)
                ) {
                    StageModeChip(
                        label = strings.stageNotchPill,
                        selected = !stageShowsCard,
                        onClick = { onToggleStageView(false) }
                    )
                    StageModeChip(
                        label = strings.stageExpandedCard,
                        selected = stageShowsCard,
                        onClick = { onToggleStageView(true) }
                    )
                }

                // Live real overlay toggle on top of phone
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isShowingRealExpanded) p.sectionLabel.copy(alpha = 0.18f) else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (isShowingRealExpanded) p.sectionLabel else p.borderSubtle,
                            shape = RoundedCornerShape(999.dp)
                        )
                        .clickable(onClick = onToggleRealTopOverlay)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isShowingRealExpanded) strings.stageCloseLiveOverlay else strings.stagePreviewLiveOverlay,
                        color = if (isShowingRealExpanded) p.sectionLabel else p.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // Ambient Frosted Studio Canvas (soft colored light orbs behind the preview so glass translucency is 100% visible!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, p.borderSubtle, RoundedCornerShape(16.dp))
        ) {
            // Subtle ambient studio backdrop (0 allocations per frame)
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRect(color = Color(0xFF070B18))
                val r1 = size.minDimension * 0.72f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xBBFF7A18), Color(0x00FF7A18)),
                        center = Offset(size.width * 0.14f, size.height * 0.16f),
                        radius = r1
                    ),
                    radius = r1,
                    center = Offset(size.width * 0.14f, size.height * 0.16f)
                )
                val r2 = size.minDimension * 0.85f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xC07C3AED), Color(0x007C3AED)),
                        center = Offset(size.width * 0.86f, size.height * 0.86f),
                        radius = r2
                    ),
                    radius = r2,
                    center = Offset(size.width * 0.86f, size.height * 0.86f)
                )
            }

            if (!stageShowsCard) {
                // LIVE COMPACT NOTCH PILL PREVIEW
                val pillW = settings.compactWidth.coerceIn(74f, 240f).dp
                val pillH = settings.compactHeight.coerceIn(22f, 48f).dp
                val pillCorner = ((pillH.value * settings.cornerRadiusPercent) / 100f).dp
                val pillBg = resolveCompactPillBgColor(
                    settings = settings,
                    activeForDisplay = null,
                    isCalibrationPreview = true,
                    calibrationPreviewMode = selectedFeature.pillMode
                )
                val pillRim = resolveCompactPillRimColor(
                    settings = settings,
                    activeForDisplay = null,
                    isCalibrationPreview = true,
                    calibrationPreviewMode = selectedFeature.pillMode
                )
                val basePillOpacity = resolveCompactPillOpacity(
                    settings = settings,
                    activeForDisplay = null,
                    isCalibrationPreview = true,
                    calibrationPreviewMode = selectedFeature.pillMode
                )
                val ghostTarget = settings.ambientDimOpacity.coerceIn(0.06f, 0.85f)
                val pillOpacity = if (isPreviewingGhost) ghostTarget else basePillOpacity
                val pillRimGlow = if (isPreviewingGhost) settings.rimGlowIntensity * 0.50f else settings.rimGlowIntensity
                val pillContentAlpha = if (isPreviewingGhost) {
                    1f - ((1f - ghostTarget) * 0.45f).coerceIn(0f, 0.52f)
                } else {
                    1f
                }
                val pillAccent = resolveFeaturePreviewAccent(selectedFeature, settings)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassContainer(
                        modifier = Modifier
                            .width(pillW)
                            .height(pillH),
                        shape = RoundedCornerShape(pillCorner),
                        accentColor = pillAccent,
                        glassStyle = settings.glassStyle,
                        customNotchColorArgb = pillBg,
                        customRimColorArgb = pillRim,
                        glassOpacity = pillOpacity,
                        rimGlowIntensity = pillRimGlow,
                        elevation = 0.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = pillContentAlpha },
                            contentAlignment = Alignment.Center
                        ) {
                            CompactPillContent(
                                activity = null,
                                settings = settings,
                                isGamingMode = false,
                                isCalibrationPreview = true,
                                calibrationPreviewMode = selectedFeature.pillMode
                            )
                        }
                    }
                }
            } else {
                // LIVE EXPANDED CARD PREVIEW (compact max height so controls below always stay spacious!)
                val widthFrac = settings.expandedWidthPercent.coerceIn(68, 100) / 100f
                val cardCorner = settings.expandedCornerRadius.coerceIn(10, 36).dp
                val cardAccent = if (settings.expandedCardStyle == ExpandedCardStyle.EDITORIAL_MONO) {
                    cardForegroundColor(resolveExpandedCardBgColor(settings))
                } else {
                    resolveFeaturePreviewAccent(selectedFeature, settings)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 188.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassContainer(
                        modifier = Modifier.fillMaxWidth(widthFrac),
                        shape = RoundedCornerShape(cardCorner),
                        accentColor = cardAccent,
                        glassStyle = settings.glassStyle,
                        cardStyle = settings.expandedCardStyle,
                        customNotchColorArgb = resolveExpandedCardBgColor(settings),
                        customRimColorArgb = resolveExpandedCardRimColor(settings),
                        glassOpacity = resolveExpandedCardOpacity(settings),
                        rimGlowIntensity = settings.rimGlowIntensity,
                        elevation = 0.dp
                    ) {
                        ExpandedCardPreviewContent(
                            settings = settings,
                            isAr = isAr,
                            previewKind = selectedFeature.cardSampleKind,
                            livePlayingOverride = true
                        )
                    }
                }
            }
        }

        // Single Unified Feature Picker Strip (ALL 9 app features!)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 1.dp)
        ) {
            items(StudioFeature.entries, key = { it.name }) { feat ->
                val isSel = feat == selectedFeature
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSel) p.sectionLabel.copy(alpha = 0.16f) else Color.Transparent)
                        .border(
                            width = if (isSel) 1.3.dp else 1.dp,
                            color = if (isSel) p.sectionLabel else p.borderSubtle,
                            shape = RoundedCornerShape(999.dp)
                        )
                        .clickable { onSelectFeature(feat) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = feat.icon,
                        contentDescription = null,
                        tint = if (isSel) p.sectionLabel else p.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = feat.label(strings),
                        color = if (isSel) p.textPrimary else p.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun StageModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = LocalFalconPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) p.border else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) p.bg else p.textSecondary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private fun resolveFeaturePreviewAccent(feature: StudioFeature, settings: NotchSettings): Color = when (feature) {
    StudioFeature.MUSIC -> if (settings.musicAccentColor != 0L) Color(settings.musicAccentColor) else resolveMusicWaveColor(settings)
    StudioFeature.ALERTS -> if (settings.notifAccentColor != 0L) Color(settings.notifAccentColor) else Color(0xFF60A5FA)
    StudioFeature.CALLS -> if (settings.callAccentColor != 0L) Color(settings.callAccentColor) else Color(0xFF22C55E)
    StudioFeature.IDLE -> if (settings.idleAccentColor != 0L) Color(settings.idleAccentColor) else Color(0xFF38BDF8)
    StudioFeature.TIMER -> if (settings.timerAccentColor != 0L) Color(settings.timerAccentColor) else Color(0xFFF59E0B)
    StudioFeature.MAPS -> if (settings.navAccentColor != 0L) Color(settings.navAccentColor) else Color(0xFF60A5FA)
    StudioFeature.DOWNLOAD -> if (settings.downloadAccentColor != 0L) Color(settings.downloadAccentColor) else Color(0xFF22D3EE)
    StudioFeature.SYSTEM -> if (settings.systemPopupAccentColor != 0L) Color(settings.systemPopupAccentColor) else Color(0xFF22C55E)
    StudioFeature.POCKET -> if (settings.pocketAccentColor != 0L) Color(settings.pocketAccentColor) else Color(0xFF38BDF8)
}

// ══════════════════════════════════════════════════════════════════════════════
// 4-TAB WORKSPACE BAR
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun StudioWorkspaceTabBar(
    activeTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current
    val tabs = listOf(
        Triple(0, strings.studioTabColors, Icons.Rounded.Palette),
        Triple(1, strings.studioTabCardShapes, Icons.AutoMirrored.Rounded.ViewQuilt),
        Triple(2, strings.studioTabLayout, Icons.Rounded.Straighten),
        Triple(3, strings.studioTabThemes, Icons.Rounded.AutoAwesome)
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.bg)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEach { (idx, label, icon) ->
                val isSel = activeTab == idx
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSel) p.subtleFill else Color.Transparent)
                        .border(
                            width = if (isSel) 1.3.dp else 0.8.dp,
                            color = if (isSel) p.border else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectTab(idx) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSel) p.sectionLabel else p.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = label,
                        color = if (isSel) p.textPrimary else p.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        EditorialRowDivider()
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// CLEAN GROUPED CARD CONTAINER
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun StudioSectionCard(
    title: String,
    subtitle: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val p = LocalFalconPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(p.cardSurfaceSolid)
            .border(1.dp, p.borderSubtle, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = p.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = p.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            if (headerAction != null) {
                headerAction()
            }
        }
        content()
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// TAB 0: UNIFIED COLOR STUDIO FOR ACTIVE FEATURE OR CARD SHELL
// ══════════════════════════════════════════════════════════════════════════════
private data class ColorFieldSpec(
    val key: String,
    val label: String,
    val currentArgb: Long,
    val fallbackPreviewArgb: Long,
    val resetArgb: Long,
    val onChange: (Long) -> Unit
)

private data class OpacityFieldSpec(
    val label: String,
    val currentOpacity: Float,
    val globalFallback: Float,
    val hasAutoReset: Boolean,
    val resetValue: Float,
    val minValue: Float,
    val onChange: (Float) -> Unit
)

@Composable
private fun ActiveFeatureColorCard(
    feature: StudioFeature,
    stageShowsCard: Boolean,
    editCardShell: Boolean,
    settings: NotchSettings,
    onToggleCardShell: (Boolean) -> Unit,
    onUpdateSettings: ((NotchSettings) -> NotchSettings) -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current
    val buzz = rememberEditorialBuzz()

    val effectiveEditCardShell = stageShowsCard && editCardShell
    val contextKey = if (effectiveEditCardShell) "CARD_SHELL" else feature.name

    val (colorSpecs, opacitySpecs) = if (effectiveEditCardShell) {
        Pair(
            listOf(
                ColorFieldSpec("card_bg", strings.cardBgColorLabel, settings.expandedCardBgColor, settings.customNotchColor, 0L) { c ->
                    onUpdateSettings { it.copy(expandedCardBgColor = c) }
                },
                ColorFieldSpec("card_rim", strings.cardRimColorLabel, settings.expandedCardRimColor, settings.customRimColor.takeIf { it != 0L } ?: 0xFFE2E8F0L, 0L) { c ->
                    onUpdateSettings {
                        it.copy(
                            expandedCardRimColor = c,
                            rimGlowIntensity = if (c != 0L && it.rimGlowIntensity < 0.25f) 0.82f else it.rimGlowIntensity
                        )
                    }
                },
                ColorFieldSpec("card_text", strings.cardTextColorLabel, settings.expandedCardTextColor, 0xFFFFFFFFL, 0L) { c ->
                    onUpdateSettings { it.copy(expandedCardTextColor = c) }
                },
                ColorFieldSpec("global_bg", strings.globalNotchBgLabel, settings.customNotchColor, 0xFF151B28L, 0xFF151B28L) { c ->
                    onUpdateSettings { it.copy(customNotchColor = c) }
                }
            ),
            listOf(
                OpacityFieldSpec(strings.modeOpacity, settings.expandedCardOpacity, settings.glassOpacity, true, -1f, 0.12f) { v ->
                    onUpdateSettings { it.copy(expandedCardOpacity = v) }
                }
            )
        )
    } else when (feature) {
        StudioFeature.IDLE -> Pair(
            listOf(
                ColorFieldSpec("pill_bg", strings.globalNotchBgLabel, settings.customNotchColor, 0xFF151B28L, 0xFF151B28L) { c ->
                    onUpdateSettings { it.copy(customNotchColor = c) }
                },
                ColorFieldSpec("pill_rim", strings.globalNotchRimLabel, settings.customRimColor, 0xFFE2E8F0L, 0L) { c ->
                    onUpdateSettings {
                        it.copy(
                            customRimColor = c,
                            rimGlowIntensity = if (c != 0L && it.rimGlowIntensity < 0.25f) 0.82f else it.rimGlowIntensity
                        )
                    }
                },
                ColorFieldSpec("idle_accent", strings.modeColorAccent, settings.idleAccentColor, 0xFF38BDF8L, 0L) { c ->
                    onUpdateSettings { it.copy(idleAccentColor = c) }
                },
                ColorFieldSpec("idle_text", strings.modeColorText, settings.idleTextColor, 0xFFFFFFFFL, 0L) { c ->
                    onUpdateSettings { it.copy(idleTextColor = c) }
                }
            ),
            listOf(
                OpacityFieldSpec(strings.modeOpacity, settings.idleOpacity, settings.glassOpacity, true, -1f, 0.12f) { v ->
                    onUpdateSettings { it.copy(idleOpacity = v) }
                }
            )
        )

        StudioFeature.ALERTS -> Pair(
            listOf(
                ColorFieldSpec("notif_accent", strings.modeColorAccent, settings.notifAccentColor, 0xFF60A5FAL, 0L) { c ->
                    onUpdateSettings { it.copy(notifAccentColor = c) }
                },
                ColorFieldSpec("notif_text", strings.modeColorText, settings.notifTextColor, 0xFFFFFFFFL, 0L) { c ->
                    onUpdateSettings { it.copy(notifTextColor = c) }
                },
                ColorFieldSpec("notif_bg", strings.modeColorBg, settings.notifPillBgColor, settings.customNotchColor, 0L) { c ->
                    onUpdateSettings { it.copy(notifPillBgColor = c) }
                },
                ColorFieldSpec("notif_rim", strings.modeColorRim, settings.notifRimColor, settings.customRimColor.takeIf { it != 0L } ?: 0xFF60A5FAL, 0L) { c ->
                    onUpdateSettings {
                        it.copy(
                            notifRimColor = c,
                            rimGlowIntensity = if (c != 0L && it.rimGlowIntensity < 0.25f) 0.82f else it.rimGlowIntensity
                        )
                    }
                }
            ),
            listOf(
                OpacityFieldSpec(strings.modeOpacity, settings.notifOpacity, settings.glassOpacity, true, -1f, 0.12f) { v ->
                    onUpdateSettings { it.copy(notifOpacity = v) }
                }
            )
        )

        StudioFeature.MUSIC -> Pair(
            listOf(
                ColorFieldSpec("music_accent", strings.modeColorAccent, settings.musicAccentColor, 0xFF38BDF8L, 0L) { c ->
                    onUpdateSettings { it.copy(musicAccentColor = c) }
                },
                ColorFieldSpec("music_wave", strings.modeColorWave, settings.musicWaveColor, 0xFFFF3B30L, 0xFFFF3B30L) { c ->
                    onUpdateSettings { it.copy(musicWaveColor = c) }
                },
                ColorFieldSpec("music_text", strings.modeColorText, settings.musicTextColor, 0xFFFFFFFFL, 0L) { c ->
                    onUpdateSettings { it.copy(musicTextColor = c) }
                },
                ColorFieldSpec("music_bg", strings.modeColorBg, settings.musicPillBgColor, settings.customNotchColor, 0L) { c ->
                    onUpdateSettings { it.copy(musicPillBgColor = c) }
                },
                ColorFieldSpec("music_rim", strings.modeColorRim, settings.musicRimColor, settings.customRimColor.takeIf { it != 0L } ?: 0xFFFF3B30L, 0L) { c ->
                    onUpdateSettings {
                        it.copy(
                            musicRimColor = c,
                            rimGlowIntensity = if (c != 0L && it.rimGlowIntensity < 0.25f) 0.82f else it.rimGlowIntensity
                        )
                    }
                }
            ),
            listOf(
                OpacityFieldSpec(strings.modeWaveOpacity, settings.musicWaveOpacity, 1.0f, false, 1.0f, 0.20f) { v ->
                    onUpdateSettings { it.copy(musicWaveOpacity = v) }
                },
                OpacityFieldSpec(strings.modeOpacity, settings.musicOpacity, settings.glassOpacity, true, -1f, 0.12f) { v ->
                    onUpdateSettings { it.copy(musicOpacity = v) }
                }
            )
        )

        StudioFeature.CALLS -> Pair(
            listOf(
                ColorFieldSpec("call_accent", strings.modeColorCallAccent, settings.callAccentColor, 0xFF22C55EL, 0L) { c ->
                    onUpdateSettings { it.copy(callAccentColor = c) }
                },
                ColorFieldSpec("call_decline", strings.modeColorCallDecline, settings.callDeclineColor, 0xFFEF4444L, 0L) { c ->
                    onUpdateSettings { it.copy(callDeclineColor = c) }
                },
                ColorFieldSpec("call_text", strings.modeColorCallText, settings.callTextColor, 0xFFFFFFFFL, 0L) { c ->
                    onUpdateSettings { it.copy(callTextColor = c) }
                },
                ColorFieldSpec("global_bg", strings.globalNotchBgLabel, settings.customNotchColor, 0xFF151B28L, 0xFF151B28L) { c ->
                    onUpdateSettings { it.copy(customNotchColor = c) }
                }
            ),
            emptyList()
        )

        StudioFeature.TIMER -> Pair(
            listOf(
                ColorFieldSpec("timer_accent", strings.modeColorFeatureAccent, settings.timerAccentColor, 0xFFF59E0BL, 0L) { c ->
                    onUpdateSettings { it.copy(timerAccentColor = c) }
                },
                ColorFieldSpec("global_bg", strings.globalNotchBgLabel, settings.customNotchColor, 0xFF151B28L, 0xFF151B28L) { c ->
                    onUpdateSettings { it.copy(customNotchColor = c) }
                },
                ColorFieldSpec("global_rim", strings.globalNotchRimLabel, settings.customRimColor, 0xFFE2E8F0L, 0L) { c ->
                    onUpdateSettings { it.copy(customRimColor = c) }
                }
            ),
            emptyList()
        )

        StudioFeature.MAPS -> Pair(
            listOf(
                ColorFieldSpec("nav_accent", strings.modeColorFeatureAccent, settings.navAccentColor, 0xFF60A5FAL, 0L) { c ->
                    onUpdateSettings { it.copy(navAccentColor = c) }
                },
                ColorFieldSpec("global_bg", strings.globalNotchBgLabel, settings.customNotchColor, 0xFF151B28L, 0xFF151B28L) { c ->
                    onUpdateSettings { it.copy(customNotchColor = c) }
                },
                ColorFieldSpec("global_rim", strings.globalNotchRimLabel, settings.customRimColor, 0xFFE2E8F0L, 0L) { c ->
                    onUpdateSettings { it.copy(customRimColor = c) }
                }
            ),
            emptyList()
        )

        StudioFeature.DOWNLOAD -> Pair(
            listOf(
                ColorFieldSpec("dl_accent", strings.modeColorFeatureAccent, settings.downloadAccentColor, 0xFF22D3EEL, 0L) { c ->
                    onUpdateSettings { it.copy(downloadAccentColor = c) }
                },
                ColorFieldSpec("global_bg", strings.globalNotchBgLabel, settings.customNotchColor, 0xFF151B28L, 0xFF151B28L) { c ->
                    onUpdateSettings { it.copy(customNotchColor = c) }
                },
                ColorFieldSpec("global_rim", strings.globalNotchRimLabel, settings.customRimColor, 0xFFE2E8F0L, 0L) { c ->
                    onUpdateSettings { it.copy(customRimColor = c) }
                }
            ),
            emptyList()
        )

        StudioFeature.SYSTEM -> Pair(
            listOf(
                ColorFieldSpec("sys_accent", strings.modeColorFeatureAccent, settings.systemPopupAccentColor, 0xFF22C55EL, 0L) { c ->
                    onUpdateSettings { it.copy(systemPopupAccentColor = c) }
                },
                ColorFieldSpec("global_bg", strings.globalNotchBgLabel, settings.customNotchColor, 0xFF151B28L, 0xFF151B28L) { c ->
                    onUpdateSettings { it.copy(customNotchColor = c) }
                },
                ColorFieldSpec("global_rim", strings.globalNotchRimLabel, settings.customRimColor, 0xFFE2E8F0L, 0L) { c ->
                    onUpdateSettings { it.copy(customRimColor = c) }
                }
            ),
            emptyList()
        )

        StudioFeature.POCKET -> Pair(
            listOf(
                ColorFieldSpec("pocket_accent", strings.modeColorFeatureAccent, settings.pocketAccentColor, 0xFF38BDF8L, 0L) { c ->
                    onUpdateSettings { it.copy(pocketAccentColor = c) }
                },
                ColorFieldSpec("card_bg", strings.cardBgColorLabel, settings.expandedCardBgColor, settings.customNotchColor, 0L) { c ->
                    onUpdateSettings { it.copy(expandedCardBgColor = c) }
                },
                ColorFieldSpec("card_text", strings.cardTextColorLabel, settings.expandedCardTextColor, 0xFFFFFFFFL, 0L) { c ->
                    onUpdateSettings { it.copy(expandedCardTextColor = c) }
                }
            ),
            emptyList()
        )
    }

    var selectedFieldKey by remember(contextKey) { mutableStateOf(colorSpecs.firstOrNull()?.key) }
    val activeField = colorSpecs.firstOrNull { it.key == selectedFieldKey } ?: colorSpecs.first()

    val cardTitle = if (effectiveEditCardShell) {
        strings.modeExpandedCardLabel
    } else {
        "${strings.modeFeatureColorsGroup} • ${feature.label(strings)}"
    }

    StudioSectionCard(
        title = cardTitle,
        headerAction = if (stageShowsCard) {
            {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(p.subtleFill)
                        .border(1.dp, p.borderSubtle, RoundedCornerShape(999.dp))
                        .padding(2.dp)
                ) {
                    StageModeChip(
                        label = feature.label(strings),
                        selected = !editCardShell,
                        onClick = { onToggleCardShell(false) }
                    )
                    StageModeChip(
                        label = strings.stageExpandedCard,
                        selected = editCardShell,
                        onClick = { onToggleCardShell(true) }
                    )
                }
            }
        } else null
    ) {
        // 2-column spacious color part selector
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            colorSpecs.chunked(2).forEach { pairSpecs ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pairSpecs.forEach { spec ->
                        val isSel = activeField.key == spec.key
                        val isAuto = spec.currentArgb == 0L
                        val dotColor = Color(if (isAuto) spec.fallbackPreviewArgb else spec.currentArgb)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) p.subtleFill else Color.Transparent)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) p.border else p.borderSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    buzz()
                                    selectedFieldKey = spec.key
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(1.dp, p.borderSubtle, CircleShape)
                            )
                            Text(
                                text = spec.label,
                                color = if (isSel) p.textPrimary else p.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (pairSpecs.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Active color hex indicator + 1-tap Auto/Reset button
        val activeDisplayArgb = if (activeField.currentArgb == 0L) activeField.fallbackPreviewArgb else activeField.currentArgb
        val isActiveDefault = activeField.currentArgb == activeField.resetArgb
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(activeDisplayArgb))
                        .border(1.2.dp, p.border, CircleShape)
                )
                Text(
                    text = if (activeField.currentArgb == 0L) {
                        "${activeField.label}: ${strings.modeFollowBase}"
                    } else {
                        "${activeField.label}: " + String.format(Locale.US, "#%06X", (activeField.currentArgb and 0xFFFFFFL).toInt())
                    },
                    color = p.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            EditorialOutlinedButton(
                text = strings.modeFollowBase,
                muted = isActiveDefault,
                onClick = {
                    buzz()
                    activeField.onChange(activeField.resetArgb)
                }
            )
        }

        HsvSpectrumAndSwatches(
            pickerKey = "${contextKey}_${activeField.key}",
            activeColorArgb = activeDisplayArgb,
            compactHeight = true,
            selectedExactArgb = activeField.currentArgb,
            onColorSelected = activeField.onChange
        )

        // Optional per-mode opacity sliders
        opacitySpecs.forEach { opSpec ->
            val isAutoOp = opSpec.hasAutoReset && opSpec.currentOpacity < 0f
            val effOpacity = if (opSpec.currentOpacity < 0f) opSpec.globalFallback else opSpec.currentOpacity
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = opSpec.label,
                        color = p.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isAutoOp) "${strings.modeFollowBase} (${(effOpacity * 100).roundToInt()}%)"
                            else "${(effOpacity * 100).roundToInt()}%",
                            color = p.sectionLabel,
                            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                        )
                        if (opSpec.hasAutoReset && !isAutoOp) {
                            Text(
                                text = strings.modeFollowBase,
                                color = p.sectionLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .border(0.9.dp, p.borderSubtle, RoundedCornerShape(50))
                                    .clickable {
                                        buzz()
                                        opSpec.onChange(opSpec.resetValue)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                EditorialSlider(
                    value = effOpacity.coerceIn(opSpec.minValue, 1.0f),
                    onValueChange = { v ->
                        val snapped = ((v * 20f).roundToInt() / 20f).coerceIn(opSpec.minValue, 1.0f)
                        opSpec.onChange(snapped)
                    },
                    valueRange = opSpec.minValue..1.0f
                )
            }
        }
    }
}

@Composable
private fun GlassFinishGrid(
    settings: NotchSettings,
    onUpdateSettings: ((NotchSettings) -> NotchSettings) -> Unit
) {
    val strings = LocalStrings.current
    val buzz = rememberEditorialBuzz()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassStyleSwatch(
                label = strings.styleObsidian,
                dotColor = Color(0xFF334155),
                selected = settings.glassStyle == GlassStyle.OBSIDIAN_DARK,
                modifier = Modifier.weight(1f)
            ) {
                buzz()
                onUpdateSettings {
                    it.copy(
                        glassStyle = GlassStyle.OBSIDIAN_DARK,
                        customRimColor = 0L,
                        rimGlowIntensity = if (it.rimGlowIntensity < 0.15f) 0.82f else it.rimGlowIntensity
                    )
                }
            }
            GlassStyleSwatch(
                label = strings.styleDynamic,
                dotColor = Color(0xFF60A5FA),
                selected = settings.glassStyle == GlassStyle.DYNAMIC_AUTO,
                modifier = Modifier.weight(1f)
            ) {
                buzz()
                onUpdateSettings {
                    it.copy(
                        glassStyle = GlassStyle.DYNAMIC_AUTO,
                        customRimColor = 0L,
                        rimGlowIntensity = if (it.rimGlowIntensity < 0.15f) 0.85f else it.rimGlowIntensity
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassStyleSwatch(
                label = strings.styleCrystal,
                dotColor = Color(0xFFBAE6FD),
                selected = settings.glassStyle == GlassStyle.CRYSTAL_FROST,
                modifier = Modifier.weight(1f)
            ) {
                buzz()
                onUpdateSettings {
                    it.copy(
                        glassStyle = GlassStyle.CRYSTAL_FROST,
                        customRimColor = 0L,
                        rimGlowIntensity = if (it.rimGlowIntensity < 0.15f) 0.85f else it.rimGlowIntensity
                    )
                }
            }
            GlassStyleSwatch(
                label = strings.styleAurora,
                dotColor = Color(0xFFA855F7),
                selected = settings.glassStyle == GlassStyle.AURORA_NEON,
                modifier = Modifier.weight(1f)
            ) {
                buzz()
                onUpdateSettings {
                    it.copy(
                        glassStyle = GlassStyle.AURORA_NEON,
                        customRimColor = 0L,
                        rimGlowIntensity = if (it.rimGlowIntensity < 0.15f) 0.85f else it.rimGlowIntensity
                    )
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// TAB 1: CARD STYLE & FEATURE SHAPES
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun ExpandedCardStyleGrid(
    selected: ExpandedCardStyle,
    onSelect: (ExpandedCardStyle) -> Unit
) {
    val strings = LocalStrings.current
    val buzz = rememberEditorialBuzz()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassStyleSwatch(
                label = strings.cardStyleLiquid,
                dotColor = Color(0xFF38BDF8),
                selected = selected == ExpandedCardStyle.LIQUID_GLASS,
                modifier = Modifier.weight(1f)
            ) {
                buzz()
                onSelect(ExpandedCardStyle.LIQUID_GLASS)
            }
            GlassStyleSwatch(
                label = strings.cardStyleEditorial,
                dotColor = Color(0xFFE8E5DE),
                selected = selected == ExpandedCardStyle.EDITORIAL_MONO,
                modifier = Modifier.weight(1f)
            ) {
                buzz()
                onSelect(ExpandedCardStyle.EDITORIAL_MONO)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassStyleSwatch(
                label = strings.cardStyleMinimal,
                dotColor = Color(0xFF64748B),
                selected = selected == ExpandedCardStyle.MINIMAL_FLAT,
                modifier = Modifier.weight(1f)
            ) {
                buzz()
                onSelect(ExpandedCardStyle.MINIMAL_FLAT)
            }
            GlassStyleSwatch(
                label = strings.cardStyleNeon,
                dotColor = Color(0xFF60A5FA),
                selected = selected == ExpandedCardStyle.NEON_STUDIO,
                modifier = Modifier.weight(1f)
            ) {
                buzz()
                onSelect(ExpandedCardStyle.NEON_STUDIO)
            }
        }
    }
}

@Composable
private fun FeatureShapesBlock(
    feature: StudioFeature,
    settings: NotchSettings,
    onUpdateSettings: ((NotchSettings) -> NotchSettings) -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current

    val frameOptions = listOf(
        IconFrameStyle.FRAMELESS to strings.frameFrameless,
        IconFrameStyle.CIRCLE to strings.frameCircle,
        IconFrameStyle.SQUIRCLE to strings.frameSquircle,
        IconFrameStyle.CAPSULE to strings.frameCapsule,
        IconFrameStyle.OUTLINE_GLOW to strings.frameOutline
    )
    val alertOptions = listOf(
        AlertIconStyle.BELL_FILLED to strings.alertBellFilled,
        AlertIconStyle.BELL_OUTLINE to strings.alertBellOutline,
        AlertIconStyle.CHAT_BUBBLE to strings.alertChatBubble,
        AlertIconStyle.SPARK_BOLT to strings.alertSparkBolt,
        AlertIconStyle.MINIMAL_DOT to strings.alertMinimalDot
    )
    val waveOptions = listOf(
        MusicWaveStyle.CLASSIC_BARS to strings.waveClassic,
        MusicWaveStyle.SLENDER_EQ to strings.waveSlender,
        MusicWaveStyle.FLUID_WAVE to strings.waveFluid,
        MusicWaveStyle.FLOATING_DOTS to strings.waveDots,
        MusicWaveStyle.RING_PULSE to strings.wavePulse
    )
    val musicIconOptions = listOf(
        MusicIconStyle.NOTE_FILLED to strings.musicIconNote,
        MusicIconStyle.NOTE_OUTLINE to strings.musicIconNoteOutline,
        MusicIconStyle.HEADPHONES to strings.musicIconHeadphones,
        MusicIconStyle.VINYL_DISC to strings.musicIconDisc
    )
    val idleIndOptions = listOf(
        IdleIndicatorStyle.DOT to strings.idleIndDot,
        IdleIndicatorStyle.RING_HOLLOW to strings.idleIndRing,
        IdleIndicatorStyle.SPARK_LINE to strings.idleIndLine,
        IdleIndicatorStyle.STAR_SPARK to strings.idleIndStar
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (feature) {
            StudioFeature.MUSIC -> {
                val previewWaveTint = resolveMusicWaveColor(settings)
                ShapeOptionGrid(
                    title = strings.waveStyleLabel,
                    items = waveOptions,
                    selected = settings.musicWaveStyle,
                    onSelect = { wv -> onUpdateSettings { it.copy(musicWaveStyle = wv) } },
                    previewContent = { wv ->
                        AudioVisualizerBars(isPlaying = false, color = previewWaveTint, barHeightMax = 14.dp, waveStyle = wv)
                    }
                )
                EditorialRowDivider()
                ShapeOptionGrid(
                    title = strings.musicIconLabel,
                    items = musicIconOptions,
                    selected = settings.musicIconStyle,
                    onSelect = { mc -> onUpdateSettings { it.copy(musicIconStyle = mc) } },
                    previewContent = { mc ->
                        Icon(resolveMusicIconVector(mc), contentDescription = null, tint = p.sectionLabel, modifier = Modifier.size(15.dp))
                    }
                )
                EditorialRowDivider()
                ShapeOptionGrid(
                    title = strings.iconFrameLabel,
                    items = frameOptions,
                    selected = settings.musicIconFrameStyle,
                    onSelect = { fr -> onUpdateSettings { it.copy(musicIconFrameStyle = fr) } },
                    previewContent = { fr ->
                        NotchIconContainer(frameStyle = fr, size = 20.dp, accentColor = p.sectionLabel) {
                            Icon(resolveMusicIconVector(settings.musicIconStyle), contentDescription = null, tint = p.sectionLabel, modifier = Modifier.size(12.dp))
                        }
                    }
                )
            }

            StudioFeature.ALERTS -> {
                ShapeOptionGrid(
                    title = strings.alertIconLabel,
                    items = alertOptions,
                    selected = settings.alertIconStyle,
                    onSelect = { st -> onUpdateSettings { it.copy(alertIconStyle = st) } },
                    previewContent = { st ->
                        Icon(resolveAlertIconVector(st), contentDescription = null, tint = p.sectionLabel, modifier = Modifier.size(15.dp))
                    }
                )
                EditorialRowDivider()
                ShapeOptionGrid(
                    title = strings.iconFrameLabel,
                    items = frameOptions,
                    selected = settings.notifIconFrameStyle,
                    onSelect = { fr -> onUpdateSettings { it.copy(notifIconFrameStyle = fr) } },
                    previewContent = { fr ->
                        NotchIconContainer(frameStyle = fr, size = 20.dp, accentColor = p.sectionLabel) {
                            Icon(resolveAlertIconVector(settings.alertIconStyle), contentDescription = null, tint = p.sectionLabel, modifier = Modifier.size(12.dp))
                        }
                    }
                )
            }

            StudioFeature.IDLE -> {
                ShapeOptionGrid(
                    title = strings.idleIndicatorLabel,
                    items = idleIndOptions,
                    selected = settings.idleIndicatorStyle,
                    onSelect = { ind -> onUpdateSettings { it.copy(idleIndicatorStyle = ind) } },
                    previewContent = { ind ->
                        IdleIndicatorMark(
                            style = ind,
                            color = if (settings.idleAccentColor != 0L) Color(settings.idleAccentColor) else p.sectionLabel,
                            sizeDp = 12.dp
                        )
                    }
                )
            }

            else -> {
                ShapeOptionGrid(
                    title = strings.iconFrameLabel,
                    items = frameOptions,
                    selected = settings.expandedIconFrameStyle,
                    onSelect = { fr -> onUpdateSettings { it.copy(expandedIconFrameStyle = fr) } },
                    previewContent = { fr ->
                        NotchIconContainer(frameStyle = fr, size = 20.dp, accentColor = resolveFeaturePreviewAccent(feature, settings)) {
                            Icon(feature.icon, contentDescription = null, tint = resolveFeaturePreviewAccent(feature, settings), modifier = Modifier.size(12.dp))
                        }
                    }
                )
                if (feature == StudioFeature.CALLS) {
                    EditorialRowDivider()
                    ShapeOptionGrid(
                        title = strings.waveStyleLabel,
                        items = waveOptions,
                        selected = settings.musicWaveStyle,
                        onSelect = { wv -> onUpdateSettings { it.copy(musicWaveStyle = wv) } },
                        previewContent = { wv ->
                            AudioVisualizerBars(
                                isPlaying = false,
                                color = resolveFeaturePreviewAccent(feature, settings),
                                barHeightMax = 14.dp,
                                waveStyle = wv
                            )
                        }
                    )
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// TAB 2: INNER CONTENT FINE-TUNING CARD
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun InnerContentAdjustCard(
    selectedFeature: StudioFeature,
    stageShowsCard: Boolean,
    settings: NotchSettings,
    onUpdateSettings: ((NotchSettings) -> NotchSettings) -> Unit
) {
    val strings = LocalStrings.current
    val buzz = rememberEditorialBuzz()

    val defaultTarget = when {
        stageShowsCard -> 3
        selectedFeature == StudioFeature.ALERTS -> 1
        selectedFeature == StudioFeature.MUSIC -> 2
        else -> 0
    }
    var targetIdx by remember(selectedFeature, stageShowsCard) { mutableIntStateOf(defaultTarget) }

    StudioSectionCard(title = strings.modeInnerAdjustGroup) {
        SegmentedChoiceRow(
            label = "",
            items = listOf(
                0 to strings.featureIdle,
                1 to strings.featureNotif,
                2 to strings.featureMusic,
                3 to strings.stageExpandedCard
            ),
            selected = targetIdx,
            onSelect = { targetIdx = it }
        )

        when (targetIdx) {
            0 -> {
                CalibrationSlider(
                    label = strings.innerSizeLabel,
                    value = settings.idleContentScale,
                    valueText = "${(settings.idleContentScale * 100).roundToInt()}%",
                    range = 0.70f..1.35f,
                    onChange = { v -> onUpdateSettings { it.copy(idleContentScale = ((v * 20f).roundToInt() / 20f).coerceIn(0.70f, 1.35f)) } }
                )
                CalibrationSlider(
                    label = strings.innerOffsetXLabel,
                    value = settings.idleContentOffsetX,
                    valueText = "${settings.idleContentOffsetX.roundToInt()} dp",
                    range = -28f..28f,
                    onChange = { v -> onUpdateSettings { it.copy(idleContentOffsetX = v.roundToInt().toFloat()) } }
                )
                CalibrationSlider(
                    label = strings.innerOffsetYLabel,
                    value = settings.idleContentOffsetY,
                    valueText = "${settings.idleContentOffsetY.roundToInt()} dp",
                    range = -12f..12f,
                    onChange = { v -> onUpdateSettings { it.copy(idleContentOffsetY = v.roundToInt().toFloat()) } }
                )
            }
            1 -> {
                CalibrationSlider(
                    label = strings.innerSizeLabel,
                    value = settings.notifContentScale,
                    valueText = "${(settings.notifContentScale * 100).roundToInt()}%",
                    range = 0.70f..1.35f,
                    onChange = { v -> onUpdateSettings { it.copy(notifContentScale = ((v * 20f).roundToInt() / 20f).coerceIn(0.70f, 1.35f)) } }
                )
                CalibrationSlider(
                    label = strings.innerOffsetXLabel,
                    value = settings.notifContentOffsetX,
                    valueText = "${settings.notifContentOffsetX.roundToInt()} dp",
                    range = -28f..28f,
                    onChange = { v -> onUpdateSettings { it.copy(notifContentOffsetX = v.roundToInt().toFloat()) } }
                )
                CalibrationSlider(
                    label = strings.innerOffsetYLabel,
                    value = settings.notifContentOffsetY,
                    valueText = "${settings.notifContentOffsetY.roundToInt()} dp",
                    range = -12f..12f,
                    onChange = { v -> onUpdateSettings { it.copy(notifContentOffsetY = v.roundToInt().toFloat()) } }
                )
            }
            2 -> {
                CalibrationSlider(
                    label = strings.innerSizeLabel,
                    value = settings.musicContentScale,
                    valueText = "${(settings.musicContentScale * 100).roundToInt()}%",
                    range = 0.70f..1.35f,
                    onChange = { v -> onUpdateSettings { it.copy(musicContentScale = ((v * 20f).roundToInt() / 20f).coerceIn(0.70f, 1.35f)) } }
                )
                CalibrationSlider(
                    label = strings.innerOffsetXLabel,
                    value = settings.musicContentOffsetX,
                    valueText = "${settings.musicContentOffsetX.roundToInt()} dp",
                    range = -28f..28f,
                    onChange = { v -> onUpdateSettings { it.copy(musicContentOffsetX = v.roundToInt().toFloat()) } }
                )
                CalibrationSlider(
                    label = strings.innerOffsetYLabel,
                    value = settings.musicContentOffsetY,
                    valueText = "${settings.musicContentOffsetY.roundToInt()} dp",
                    range = -12f..12f,
                    onChange = { v -> onUpdateSettings { it.copy(musicContentOffsetY = v.roundToInt().toFloat()) } }
                )
            }
            else -> {
                CalibrationSlider(
                    label = strings.innerOffsetXLabel,
                    value = settings.expandedContentOffsetX,
                    valueText = "${settings.expandedContentOffsetX.roundToInt()} dp",
                    range = -28f..28f,
                    onChange = { v -> onUpdateSettings { it.copy(expandedContentOffsetX = v.roundToInt().toFloat()) } }
                )
                CalibrationSlider(
                    label = strings.innerOffsetYLabel,
                    value = settings.expandedContentOffsetY,
                    valueText = "${settings.expandedContentOffsetY.roundToInt()} dp",
                    range = -16f..16f,
                    onChange = { v -> onUpdateSettings { it.copy(expandedContentOffsetY = v.roundToInt().toFloat()) } }
                )
            }
        }

        EditorialOutlinedButton(
            text = strings.modeFollowBase,
            icon = Icons.Rounded.Refresh,
            fullWidth = true,
            onClick = {
                buzz()
                onUpdateSettings {
                    when (targetIdx) {
                        0 -> it.copy(idleContentScale = 1.0f, idleContentOffsetX = 0f, idleContentOffsetY = 0f)
                        1 -> it.copy(notifContentScale = 1.0f, notifContentOffsetX = 0f, notifContentOffsetY = 0f)
                        2 -> it.copy(musicContentScale = 1.0f, musicContentOffsetX = 0f, musicContentOffsetY = 0f)
                        else -> it.copy(expandedContentOffsetX = 0f, expandedContentOffsetY = 0f)
                    }
                }
            }
        )
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// TAB 3: TEMPLATES & SAVED THEMES
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun TemplatesGalleryCard(
    settings: NotchSettings,
    isAr: Boolean,
    onApply: (DesignThemeSpec) -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current

    StudioSectionCard(title = strings.templatesLabel) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DesignThemeSpec.BUILT_IN_TEMPLATES.chunked(2).forEach { rowTemplates ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowTemplates.forEach { tpl ->
                        val (bgHex, rimHex, waveHex) = tpl.previewDots()
                        val isMatch = settings.glassStyle == tpl.glassStyle &&
                            settings.customNotchColor == tpl.customNotchColor &&
                            settings.customRimColor == tpl.customRimColor &&
                            settings.musicWaveStyle == tpl.musicWaveStyle &&
                            settings.notifIconFrameStyle == tpl.notifIconFrameStyle
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isMatch) p.subtleFill else Color.Transparent)
                                .border(
                                    width = if (isMatch) 1.5.dp else 1.dp,
                                    color = if (isMatch) p.sectionLabel else p.borderSubtle,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onApply(tpl) }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    listOf(bgHex, rimHex, waveHex).forEach { dotArgb ->
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(Color(dotArgb))
                                                .border(0.9.dp, p.borderSubtle, CircleShape)
                                        )
                                    }
                                }
                                if (isMatch) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = p.sectionLabel,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (isAr) tpl.nameAr else tpl.nameEn,
                                color = p.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${(tpl.glassOpacity * 100).roundToInt()}% • ${strings.applyBtn}",
                                color = p.sectionLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (rowTemplates.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedThemesCard(
    savedThemes: List<DesignThemeSpec>,
    isAr: Boolean,
    onSave: (String) -> Unit,
    onApply: (DesignThemeSpec) -> Unit,
    onDelete: (String) -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current
    var themeNameDraft by remember { mutableStateOf("") }

    StudioSectionCard(title = strings.savedThemesLabel) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, p.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (themeNameDraft.isEmpty()) {
                    Text(
                        text = strings.themeNameHint,
                        color = p.textSecondary,
                        fontSize = 12.sp
                    )
                }
                BasicTextField(
                    value = themeNameDraft,
                    onValueChange = { if (it.length <= 28) themeNameDraft = it },
                    singleLine = true,
                    textStyle = TextStyle(color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(p.sectionLabel),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            EditorialOutlinedButton(
                text = strings.saveThemeBtn,
                icon = Icons.Rounded.BookmarkAdd,
                onClick = {
                    onSave(themeNameDraft)
                    themeNameDraft = ""
                }
            )
        }

        if (savedThemes.isEmpty()) {
            Text(
                text = strings.emptySavedThemes,
                color = p.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                savedThemes.forEach { saved ->
                    val (bgHex, rimHex, waveHex) = saved.previewDots()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, p.borderSubtle, RoundedCornerShape(12.dp))
                            .clickable { onApply(saved) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(bgHex, rimHex, waveHex).forEach { dotArgb ->
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(dotArgb))
                                            .border(0.8.dp, p.borderSubtle, CircleShape)
                                    )
                                }
                            }
                            Text(
                                text = if (isAr) saved.nameAr else saved.nameEn,
                                color = p.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = strings.applyBtn,
                                color = p.sectionLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = p.textSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onDelete(saved.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// SHARED LIGHTWEIGHT STUDIO CONTROLS
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun <T> ShapeOptionGrid(
    title: String,
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    previewContent: @Composable (T) -> Unit
) {
    val p = LocalFalconPalette.current
    val buzz = rememberEditorialBuzz()
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = title,
            color = p.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { (value, label) ->
                    val isSel = value == selected
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSel) p.subtleFill else Color.Transparent)
                            .border(
                                width = if (isSel) 1.5.dp else 1.dp,
                                color = if (isSel) p.border else p.borderSubtle,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                buzz()
                                onSelect(value)
                            }
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        previewContent(value)
                        Text(
                            text = label,
                            color = if (isSel) p.textPrimary else p.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HsvSpectrumAndSwatches(
    pickerKey: Any,
    activeColorArgb: Long,
    compactHeight: Boolean,
    selectedExactArgb: Long,
    onColorSelected: (Long) -> Unit
) {
    val p = LocalFalconPalette.current
    val buzz = rememberEditorialBuzz()
    val latestOnColor by rememberUpdatedState(onColorSelected)

    var hue by remember { mutableFloatStateOf(215f) }
    var sat by remember { mutableFloatStateOf(0f) }
    var value by remember { mutableFloatStateOf(0f) }
    var lastEmittedArgb by remember { mutableLongStateOf(Long.MIN_VALUE) }
    var lastSyncedKey by remember { mutableStateOf<Any?>(null) }

    LaunchedEffect(pickerKey, activeColorArgb) {
        if (pickerKey == lastSyncedKey && activeColorArgb == lastEmittedArgb) {
            return@LaunchedEffect
        }
        lastSyncedKey = pickerKey
        lastEmittedArgb = Long.MIN_VALUE
        val arr = FloatArray(3)
        AndroidColor.colorToHSV(activeColorArgb.toInt(), arr)
        if (arr[1] > 0.02f && arr[2] > 0.02f) {
            hue = arr[0]
        }
        sat = arr[1]
        value = arr[2]
    }

    fun emitHsv(newH: Float, newS: Float, newV: Float) {
        hue = newH.coerceIn(0f, 360f)
        sat = newS.coerceIn(0f, 1f)
        value = newV.coerceIn(0f, 1f)
        val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
        val argb = (rgb.toLong() and 0xFFFFFFFFL) or 0xFF000000L
        lastEmittedArgb = argb
        lastSyncedKey = pickerKey
        latestOnColor(argb)
    }

    val swatchRows = remember {
        listOf(
            listOf(
                0xFF151B28L, // Frosted Satin Slate (Signature)
                0xFF000000L, // Pure Black Glass
                0xFF1E293BL, // Charcoal Slate
                0xFF0B1F3AL, // Deep Navy
                0xFF1E1B4BL, // Deep Indigo
                0xFF2E1065L, // Royal Purple
                0xFF4C0519L  // Crimson Wine
            ),
            listOf(
                0xFFFFFFFFL, // Pure White
                0xFFCBD5E1L, // Silver Mist
                0xFF38BDF8L, // Sky Blue
                0xFF22C55EL, // Emerald Green
                0xFFF59E0BL, // Warm Amber
                0xFFA855F7L, // Neon Violet
                0xFFEF4444L  // Vivid Red
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(if (compactHeight) 9.dp else 12.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compactHeight) 9.dp else 12.dp)) {
                val pureHueColor = remember(hue) { Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f))) }
                val satGradientBrush = remember(pureHueColor) {
                    Brush.horizontalGradient(colors = listOf(Color.White, pureHueColor))
                }
                val valGradientBrush = remember {
                    Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black))
                }
                val spectrumHeight = if (compactHeight) 128.dp else 200.dp
                val hueHeight = if (compactHeight) 26.dp else 34.dp

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spectrumHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.2.dp, p.borderSubtle, RoundedCornerShape(12.dp))
                        .pointerInput(pickerKey) {
                            detectTapGestures { pos ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                emitHsv(hue, pos.x / w, 1f - (pos.y / h))
                            }
                        }
                        .pointerInput(pickerKey) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var claimed2D = false
                                val slopChange = awaitTouchSlopOrCancellation(down.id) { change, over ->
                                    if (kotlin.math.abs(over.x) >= kotlin.math.abs(over.y) * 0.65f) {
                                        claimed2D = true
                                        change.consume()
                                    }
                                }
                                if (claimed2D && slopChange != null) {
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    emitHsv(hue, slopChange.position.x / w, 1f - (slopChange.position.y / h))
                                    drag(slopChange.id) { change ->
                                        change.consume()
                                        emitHsv(hue, change.position.x / w, 1f - (change.position.y / h))
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = satGradientBrush)
                        drawRect(brush = valGradientBrush)

                        val cx = (sat * size.width).coerceIn(0f, size.width)
                        val cy = ((1f - value) * size.height).coerceIn(0f, size.height)
                        val pickedColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)))
                        drawCircle(Color.Black.copy(alpha = 0.65f), 10.dp.toPx(), Offset(cx, cy), style = Stroke(2.8.dp.toPx()))
                        drawCircle(Color.White, 8.dp.toPx(), Offset(cx, cy), style = Stroke(2.dp.toPx()))
                        drawCircle(pickedColor, 6.dp.toPx(), Offset(cx, cy))
                    }
                }

                val trueRainbowStops = remember {
                    (0..360 step 30).map { hDeg ->
                        Color(AndroidColor.HSVToColor(floatArrayOf(hDeg.toFloat(), 1f, 1f)))
                    }
                }
                val rainbowBrush = remember(trueRainbowStops) {
                    Brush.horizontalGradient(colors = trueRainbowStops)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(hueHeight)
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, p.borderSubtle, RoundedCornerShape(999.dp))
                        .pointerInput(pickerKey) {
                            detectTapGestures { pos ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val newH = (pos.x / w).coerceIn(0f, 1f) * 360f
                                val effS = if (sat < 0.05f) 0.80f else sat
                                val effV = if (value < 0.08f) 0.72f else value
                                emitHsv(newH, effS, effV)
                            }
                        }
                        .pointerInput(pickerKey) {
                            detectHorizontalDragGestures(
                                onDragStart = { start ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val newH = (start.x / w).coerceIn(0f, 1f) * 360f
                                    val effS = if (sat < 0.05f) 0.80f else sat
                                    val effV = if (value < 0.08f) 0.72f else value
                                    emitHsv(newH, effS, effV)
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val hDrag = (change.position.x / w).coerceIn(0f, 1f) * 360f
                                    emitHsv(hDrag, sat, value)
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRoundRect(
                            brush = rainbowBrush,
                            cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                        )
                        val thumbR = size.height * 0.44f
                        val cx = ((hue / 360f) * (size.width - thumbR * 2f) + thumbR)
                            .coerceIn(thumbR, size.width - thumbR)
                        drawCircle(Color.Black.copy(alpha = 0.55f), thumbR + 1.5.dp.toPx(), Offset(cx, size.height * 0.5f), style = Stroke(2.4.dp.toPx()))
                        drawCircle(Color.White, thumbR, Offset(cx, size.height * 0.5f), style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val swatchSize = if (compactHeight) 28.dp else 34.dp
            swatchRows.forEach { rowColors ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowColors.forEach { argb ->
                        val isSelected = selectedExactArgb == argb
                        Box(
                            modifier = Modifier
                                .size(swatchSize)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (isSelected) 2.3.dp else 1.dp,
                                    color = if (isSelected) p.border else p.borderSubtle,
                                    shape = CircleShape
                                )
                                .clickable {
                                    buzz()
                                    lastEmittedArgb = Long.MIN_VALUE
                                    latestOnColor(argb)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = notchForegroundColor(argb),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> SegmentedChoiceRow(
    label: String,
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val p = LocalFalconPalette.current
    val buzz = rememberEditorialBuzz()
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        if (label.isNotBlank()) {
            Text(label, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items.forEach { (value, title) ->
                    val isSel = value == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isSel) p.subtleFill else Color.Transparent)
                            .border(
                                width = if (isSel) 1.4.dp else 1.dp,
                                color = if (isSel) p.border else p.borderSubtle,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .clickable {
                                buzz()
                                onSelect(value)
                            }
                            .padding(vertical = 7.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            color = if (isSel) p.textPrimary else p.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassStyleSwatch(
    label: String,
    dotColor: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalFalconPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) p.subtleFill else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) p.border else p.borderSubtle,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(dotColor)
                .border(1.dp, p.borderSubtle, CircleShape)
        )
        Text(
            text = label,
            color = if (selected) p.textPrimary else p.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CalibrationSlider(
    label: String,
    value: Float,
    valueText: String,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val p = LocalFalconPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(
                text = valueText,
                color = p.sectionLabel,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
        EditorialSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range
        )
    }
}
