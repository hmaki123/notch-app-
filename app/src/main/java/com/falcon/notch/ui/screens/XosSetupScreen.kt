package com.falcon.notch.ui.screens

import android.content.ComponentName
import android.os.Build
import android.service.notification.NotificationListenerService
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.falcon.notch.FalconNotchApp
import com.falcon.notch.services.IslandNotificationListener
import com.falcon.notch.services.NotchKeepAliveHelper
import com.falcon.notch.ui.i18n.LocalStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.falcon.notch.ui.theme.EditorialIconBox
import com.falcon.notch.ui.theme.EditorialOutlinedButton
import com.falcon.notch.ui.theme.EditorialRowDivider
import com.falcon.notch.ui.theme.EditorialSectionHeader
import com.falcon.notch.ui.theme.LocalFalconPalette
import com.falcon.notch.util.PermissionUtils

private enum class StepStatus { GRANTED, NEEDS_RECONNECT, MISSING }

@Composable
fun XosSetupScreen(
    listState: LazyListState,
    canDrawOverlays: Boolean,
    isOverlayHostConnected: Boolean,
    isAccessibilityReady: Boolean,
    isAccessibilityConnected: Boolean,
    isNotifReady: Boolean,
    isNotifConnected: Boolean,
    isBatteryIgnored: Boolean,
    canWriteSettings: Boolean,
    isBluetoothGranted: Boolean,
    isUsageAccessGranted: Boolean,
    isSecureSettingsGranted: Boolean,
    onRequestBluetoothPermission: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current
    val scope = rememberCoroutineScope()
    val isXos = remember { PermissionUtils.isTranssionXosDevice() }

    val overlayStatus = when {
        canDrawOverlays && (isOverlayHostConnected || isNotifConnected) -> StepStatus.GRANTED
        canDrawOverlays -> StepStatus.NEEDS_RECONNECT
        else -> StepStatus.MISSING
    }
    val accStatus = when {
        isAccessibilityReady && isAccessibilityConnected -> StepStatus.GRANTED
        isAccessibilityReady -> StepStatus.NEEDS_RECONNECT
        else -> StepStatus.MISSING
    }
    val notifStatus = when {
        isNotifReady && isNotifConnected -> StepStatus.GRANTED
        isNotifReady -> StepStatus.NEEDS_RECONNECT
        else -> StepStatus.MISSING
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // ---- TIER 1: REQUIRED ----
        item(key = "tier_req") { EditorialSectionHeader(strings.setupTierRequired) }

        item(key = "overlay_perm") {
            PermissionFlatRow(
                icon = Icons.Rounded.Layers,
                title = strings.stepOverlayTitle,
                desc = strings.stepOverlayDesc,
                status = overlayStatus,
                onClick = { PermissionUtils.openOverlayPermissionSettings(context) }
            )
            EditorialRowDivider()
        }

        item(key = "notif") {
            PermissionFlatRow(
                icon = Icons.Rounded.NotificationsActive,
                title = strings.stepNotifTitle,
                desc = strings.stepNotifDesc,
                status = notifStatus,
                onClick = {
                    if (notifStatus == StepStatus.NEEDS_RECONNECT) {
                        runCatching {
                            NotificationListenerService.requestRebind(
                                ComponentName(context, IslandNotificationListener::class.java)
                            )
                        }
                        scope.launch {
                            delay(550L)
                            val connected = runCatching {
                                FalconNotchApp.instance.stateEngine.snapshot.value.isNotificationListenerConnected
                            }.getOrDefault(false)
                            if (!connected) {
                                PermissionUtils.openNotificationListenerSettings(context)
                            }
                        }
                    } else {
                        PermissionUtils.openNotificationListenerSettings(context)
                    }
                }
            )
        }

        // ---- TIER 2: RECOMMENDED / OPTIONAL ----
        item(key = "tier_rec") { EditorialSectionHeader(strings.setupTierRecommended) }

        item(key = "battery") {
            PermissionFlatRow(
                icon = Icons.Rounded.BatterySaver,
                title = strings.stepBatteryTitle,
                desc = strings.stepBatteryDesc,
                status = if (isBatteryIgnored) StepStatus.GRANTED else StepStatus.MISSING,
                onClick = { PermissionUtils.requestIgnoreBatteryOptimizations(context) }
            )
            EditorialRowDivider()
        }

        item(key = "accessibility") {
            PermissionFlatRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = strings.stepAccessibilityTitle,
                desc = strings.stepAccessibilityDesc,
                status = accStatus,
                onClick = {
                    if (accStatus == StepStatus.NEEDS_RECONNECT && isSecureSettingsGranted) {
                        NotchKeepAliveHelper.ensureServicesHealthyAsync(context, forceImmediateAccHeal = true)
                        scope.launch {
                            delay(1300L)
                            val boundNow = PermissionUtils.isAccessibilityBound(context)
                            if (!boundNow) {
                                PermissionUtils.openAccessibilitySettings(context)
                            }
                        }
                    } else {
                        PermissionUtils.openAccessibilitySettings(context)
                    }
                }
            )
            EditorialRowDivider()
        }

        item(key = "usage_access") {
            PermissionFlatRow(
                icon = Icons.Rounded.Layers,
                title = strings.stepUsageAccessTitle,
                desc = strings.stepUsageAccessDesc,
                status = if (isUsageAccessGranted) StepStatus.GRANTED else StepStatus.MISSING,
                onClick = { PermissionUtils.openUsageAccessSettings(context) }
            )
            EditorialRowDivider()
        }

        item(key = "secure_bank_mode") {
            PermissionFlatRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = strings.stepSecureBankTitle,
                desc = strings.stepSecureBankDesc,
                status = if (isSecureSettingsGranted) StepStatus.GRANTED else StepStatus.MISSING,
                onClick = {
                    Toast.makeText(context, strings.stepSecureBankCmdToast, Toast.LENGTH_LONG).show()
                }
            )
            EditorialRowDivider()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            item(key = "bluetooth_perm") {
                PermissionFlatRow(
                    icon = Icons.Rounded.Bluetooth,
                    title = strings.stepBluetoothTitle,
                    desc = strings.stepBluetoothDesc,
                    status = if (isBluetoothGranted) StepStatus.GRANTED else StepStatus.MISSING,
                    onClick = onRequestBluetoothPermission
                )
                EditorialRowDivider()
            }
        }

        item(key = "write_settings") {
            PermissionFlatRow(
                icon = Icons.Rounded.Brightness6,
                title = strings.stepWriteSettingsTitle,
                desc = strings.stepWriteSettingsDesc,
                status = if (canWriteSettings) StepStatus.GRANTED else StepStatus.MISSING,
                onClick = { PermissionUtils.openWriteSettings(context) }
            )
        }

        // ---- TIER 3: OPTIONAL SYSTEM SHORTCUTS ----
        item(key = "tier_sys") { EditorialSectionHeader(strings.setupTierSystemShortcuts) }

        item(key = "hide_banners") {
            SystemShortcutFlatRow(
                icon = Icons.Rounded.NotificationsOff,
                title = strings.stepHideTopBannersTitle,
                desc = strings.stepHideTopBannersDesc,
                actionLabel = strings.btnOpenSettings,
                onClick = { PermissionUtils.openXosBannerNotificationSettings(context) }
            )
            if (isXos) EditorialRowDivider()
        }

        if (isXos) {
            item(key = "disable_stock_notch") {
                SystemShortcutFlatRow(
                    icon = Icons.Rounded.DoNotDisturbOn,
                    title = strings.stepDisableStockNotchTitle,
                    desc = strings.stepDisableStockNotchDesc,
                    actionLabel = strings.btnOpenSettings,
                    onClick = { PermissionUtils.openXosDynamicBarSettings(context) }
                )
            }
        }

        // ---- TIER 4: STABILITY TIPS ----
        item(key = "tier_tips") {
            EditorialSectionHeader(if (isXos) strings.stepXosTipsTitle else strings.stepGenericTipsTitle)
        }

        item(key = "device_tips") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EditorialIconBox(icon = Icons.Rounded.Smartphone)
                    Text(
                        text = if (isXos) strings.stepXosTipsBody else strings.stepGenericTipsBody,
                        color = p.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
                EditorialOutlinedButton(
                    text = strings.btnOpenSettings,
                    fullWidth = true,
                    onClick = {
                        if (isXos) PermissionUtils.openXosAutoStartOrSettings(context)
                        else PermissionUtils.openAppDetailsSettings(context)
                    }
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PermissionFlatRow(
    icon: ImageVector,
    title: String,
    desc: String,
    status: StepStatus,
    onClick: () -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current

    val resolvedIcon = when (status) {
        StepStatus.GRANTED -> Icons.Rounded.Check
        StepStatus.NEEDS_RECONNECT -> Icons.Rounded.WarningAmber
        StepStatus.MISSING -> icon
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EditorialIconBox(
            icon = resolvedIcon,
            dimmed = status == StepStatus.GRANTED,
            tintOverride = if (status == StepStatus.NEEDS_RECONNECT) p.warning else null
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = p.textPrimary, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(desc, color = p.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        EditorialOutlinedButton(
            text = when (status) {
                StepStatus.GRANTED -> strings.btnGranted
                StepStatus.NEEDS_RECONNECT -> strings.btnReconnect
                StepStatus.MISSING -> strings.btnGrant
            },
            muted = status == StepStatus.GRANTED,
            warning = status == StepStatus.NEEDS_RECONNECT,
            onClick = onClick
        )
    }
}

@Composable
private fun SystemShortcutFlatRow(
    icon: ImageVector,
    title: String,
    desc: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    val p = LocalFalconPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EditorialIconBox(icon = icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = p.textPrimary, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(desc, color = p.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        EditorialOutlinedButton(
            text = actionLabel,
            onClick = onClick
        )
    }
}
