package com.falcon.notch.ui.screens

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.falcon.notch.data.NotchSettings
import com.falcon.notch.data.VisibilityMode
import com.falcon.notch.services.IslandNotificationListener
import com.falcon.notch.state.ExpandedPanel
import com.falcon.notch.state.IslandActivity
import com.falcon.notch.state.IslandSnapshot
import com.falcon.notch.state.IslandStateEngine
import com.falcon.notch.ui.i18n.LocalStrings
import com.falcon.notch.ui.theme.EditorialIconBox
import com.falcon.notch.ui.theme.EditorialOutlinedButton
import com.falcon.notch.ui.theme.EditorialRowDivider
import com.falcon.notch.ui.theme.EditorialSectionHeader
import com.falcon.notch.ui.theme.EditorialSlider
import com.falcon.notch.ui.theme.EditorialSwitch
import com.falcon.notch.ui.theme.LocalFalconPalette
import com.falcon.notch.ui.theme.rememberEditorialBuzz
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    listState: LazyListState,
    settings: NotchSettings,
    snapshot: IslandSnapshot,
    canDrawOverlays: Boolean,
    isAccessibilityReady: Boolean,
    isNotifReady: Boolean,
    engine: IslandStateEngine,
    onUpdateSettings: ((NotchSettings) -> NotchSettings) -> Unit,
    onNavigateSetup: () -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current
    val context = LocalContext.current
    val buzz = rememberEditorialBuzz()

    val overlayLive = snapshot.isOverlayHostConnected || (isAccessibilityReady && snapshot.isAccessibilityConnected)
    val notifLive = isNotifReady && snapshot.isNotificationListenerConnected
    val demoNotifActive = snapshot.primaryActivity?.id == "demo_notif"
    val demoChargeActive = snapshot.primaryActivity?.id == "demo_charging"
    val demoMusicActive = (snapshot.primaryActivity as? IslandActivity.MusicSession)?.isDemo == true ||
        (snapshot.secondaryActivity as? IslandActivity.MusicSession)?.isDemo == true
    val demoSplitActive = demoMusicActive &&
        ((snapshot.primaryActivity as? IslandActivity.TimerActivity)?.isDemo == true ||
            (snapshot.secondaryActivity as? IslandActivity.TimerActivity)?.isDemo == true)
    val pocketExpandedActive = snapshot.displayState == com.falcon.notch.state.IslandDisplayState.EXPANDED &&
        snapshot.expandedPanel == ExpandedPanel.POCKET

    fun runTriggerIfReady(block: () -> Unit) {
        when {
            !settings.masterEnabled ->
                Toast.makeText(context, strings.demoNeedsMasterToast, Toast.LENGTH_SHORT).show()
            !overlayLive -> {
                // Attempt instant self-heal rebind if permissions are already granted!
                if (canDrawOverlays && isNotifReady) {
                    engine.onScreenWake(isStillLocked = false)
                    engine.notifyOverlayPermissionChanged()
                    runCatching {
                        NotificationListenerService.requestRebind(
                            ComponentName(context, IslandNotificationListener::class.java)
                        )
                    }
                }
                Toast.makeText(context, strings.demoNeedsServiceToast, Toast.LENGTH_SHORT).show()
            }
            else -> {
                // Clear any stale lock flag from OEM freezer before posting live demo activity!
                engine.onScreenWake(isStillLocked = false)
                block()
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // ── Setup Alert (Flat, Card-Free, Only Visible If Any Core Permission Is Missing) ──
        if (!overlayLive || !notifLive) {
            item(key = "perm_banner") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatusLine(
                        ready = overlayLive,
                        text = when {
                            overlayLive -> strings.statusOverlayReady
                            canDrawOverlays || isAccessibilityReady -> strings.statusOverlayDisconnected
                            else -> strings.statusOverlayNeeded
                        }
                    )
                    StatusLine(
                        ready = notifLive,
                        text = when {
                            notifLive -> strings.statusNotifReady
                            isNotifReady -> strings.statusNotifDisconnected
                            else -> strings.statusNotifNeeded
                        }
                    )
                    Spacer(Modifier.height(2.dp))
                    EditorialOutlinedButton(
                        text = strings.openSetupAction,
                        onClick = onNavigateSetup,
                        fullWidth = true
                    )
                }
                EditorialRowDivider()
            }
        }

        // ── Section 1: Live Test Triggers (Transparent Outlined Pills) ──
        item(key = "sec_quick_tests") {
            EditorialSectionHeader(strings.quickTestTitle)
        }

        item(key = "quick_tests") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestActionChip(Icons.Rounded.NotificationsActive, strings.testNotif, active = demoNotifActive) {
                    buzz()
                    runTriggerIfReady { engine.triggerDemoNotification() }
                }
                TestActionChip(Icons.Rounded.MusicNote, strings.testMusic, active = demoMusicActive && !demoSplitActive) {
                    buzz()
                    runTriggerIfReady { engine.triggerDemoMusic() }
                }
                TestActionChip(Icons.Rounded.BatteryChargingFull, strings.testCharge, active = demoChargeActive) {
                    buzz()
                    runTriggerIfReady { engine.triggerDemoCharging() }
                }
                TestActionChip(Icons.Rounded.DynamicFeed, strings.testSplit, active = demoSplitActive) {
                    buzz()
                    runTriggerIfReady { engine.triggerDemoSplit() }
                }
                TestActionChip(Icons.Rounded.Inventory2, strings.testPocket, active = pocketExpandedActive) {
                    buzz()
                    runTriggerIfReady {
                        if (!settings.enablePocket) {
                            Toast.makeText(context, strings.demoPocketDisabledToast, Toast.LENGTH_SHORT).show()
                        } else if (pocketExpandedActive) {
                            engine.collapse()
                        } else {
                            engine.clearAllDemoActivities(collapseIfShowingDemo = false)
                            engine.expand(ExpandedPanel.POCKET)
                        }
                    }
                }
            }
        }

        // ── Section 2: Visibility & Auto-Hide (Flat Rows + Hairlines) ──
        item(key = "sec_visibility") {
            EditorialSectionHeader(strings.visibilitySection)
        }

        item(key = "visibility_modes") {
            Column(modifier = Modifier.fillMaxWidth()) {
                VisibilityOptionRow(
                    title = strings.modeSmartAutoHide,
                    desc = strings.modeSmartAutoHideDesc,
                    selected = settings.visibilityMode == VisibilityMode.SMART_AUTO_HIDE,
                    onClick = {
                        buzz()
                        onUpdateSettings { it.copy(visibilityMode = VisibilityMode.SMART_AUTO_HIDE) }
                    }
                )
                EditorialRowDivider()
                VisibilityOptionRow(
                    title = strings.modeActiveOnly,
                    desc = strings.modeActiveOnlyDesc,
                    selected = settings.visibilityMode == VisibilityMode.ACTIVE_ONLY,
                    onClick = {
                        buzz()
                        onUpdateSettings { it.copy(visibilityMode = VisibilityMode.ACTIVE_ONLY) }
                    }
                )
                EditorialRowDivider()
                VisibilityOptionRow(
                    title = strings.modeAlwaysOn,
                    desc = strings.modeAlwaysOnDesc,
                    selected = settings.visibilityMode == VisibilityMode.ALWAYS_ON,
                    onClick = {
                        buzz()
                        onUpdateSettings { it.copy(visibilityMode = VisibilityMode.ALWAYS_ON) }
                    }
                )
                EditorialRowDivider()

                SettingSwitchLine(
                    title = strings.invisibleTouchZone,
                    subtitle = strings.invisibleTouchZoneDesc,
                    checked = settings.invisibleCameraTouchZone,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(invisibleCameraTouchZone = c) } }
                )
                EditorialRowDivider()

                SettingSwitchLine(
                    title = strings.hideInLandscape,
                    subtitle = strings.hideInLandscapeDesc,
                    checked = settings.hideInLandscape,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(hideInLandscape = c) } }
                )
                EditorialRowDivider()

                SettingSwitchLine(
                    title = strings.bankModeTitle,
                    subtitle = strings.bankModeDesc,
                    checked = settings.bankSafeModeEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(bankSafeModeEnabled = c) } }
                )
                EditorialRowDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.autoHideDuration,
                            color = p.textPrimary,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${settings.autoHideSeconds} ${strings.secondsSuffix}",
                            color = p.sectionLabel,
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                    EditorialSlider(
                        value = settings.autoHideSeconds.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(autoHideSeconds = v.roundToInt()) } },
                        valueRange = 2f..12f,
                        steps = 9
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StatusLine(ready: Boolean, text: String) {
    val p = LocalFalconPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EditorialIconBox(
            icon = if (ready) Icons.Rounded.Check else Icons.Rounded.WarningAmber,
            tintOverride = if (ready) p.textReadyMuted else p.warning
        )
        Text(
            text = text,
            color = if (ready) p.textSecondary else p.textPrimary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TestActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val p = LocalFalconPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Transparent)
            .border(
                width = if (active) 1.5.dp else 1.1.dp,
                color = if (active) p.sectionLabel else p.border,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) p.sectionLabel else p.textPrimary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = if (active) p.sectionLabel else p.textPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun VisibilityOptionRow(
    title: String,
    desc: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = LocalFalconPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) p.border else p.textSecondary,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(20.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                color = p.textPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
            )
            Text(
                text = desc,
                color = p.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun SettingSwitchLine(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val p = LocalFalconPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
            Text(
                text = title,
                color = p.textPrimary,
                style = MaterialTheme.typography.titleSmall
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = p.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        EditorialSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
