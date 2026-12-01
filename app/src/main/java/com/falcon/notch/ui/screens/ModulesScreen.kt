package com.falcon.notch.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.falcon.notch.data.DoubleTapAction
import com.falcon.notch.data.LongPressAction
import com.falcon.notch.data.NotchSettings
import com.falcon.notch.data.PocketRepository
import com.falcon.notch.data.SwipeGestureAction
import com.falcon.notch.ui.components.AppPickerDialog
import com.falcon.notch.ui.i18n.LocalStrings
import com.falcon.notch.ui.theme.EditorialDialogSurface
import com.falcon.notch.ui.theme.EditorialIconBox
import com.falcon.notch.ui.theme.EditorialOutlinedButton
import com.falcon.notch.ui.theme.EditorialRowDivider
import com.falcon.notch.ui.theme.EditorialSectionHeader
import com.falcon.notch.ui.theme.EditorialSwitch
import com.falcon.notch.ui.theme.LocalFalconPalette
import com.falcon.notch.ui.theme.rememberEditorialBuzz
import com.falcon.notch.util.PermissionUtils
import kotlinx.coroutines.launch

private enum class ActivePicker { NONE, NOTIF_APPS, GAMING_APPS, FAVORITE_APP }

@Composable
fun ModulesScreen(
    listState: LazyListState,
    settings: NotchSettings,
    pocketRepository: PocketRepository,
    onUpdateSettings: ((NotchSettings) -> NotchSettings) -> Unit
) {
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activePicker by remember { mutableStateOf(ActivePicker.NONE) }
    var showClearPocketConfirm by remember { mutableStateOf(false) }

    val favoriteAppLabel = remember(settings.doubleTapAppPackage) {
        if (settings.doubleTapAppPackage.isBlank()) ""
        else PermissionUtils.getAppLabel(context, settings.doubleTapAppPackage)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // ---- SECTION 1: ALERTS & MEDIA ----
        item(key = "sec_alerts") { EditorialSectionHeader(strings.secAlertsMedia) }

        item(key = "notif") {
            ModuleFlatRow(
                icon = Icons.Rounded.Notifications,
                title = strings.modNotifications,
                desc = strings.modNotificationsDesc,
                checked = settings.enableNotifications,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableNotifications = c) } }
            ) {
                SettingSwitchLine(
                    title = strings.modQuickReply,
                    subtitle = "",
                    checked = settings.enableQuickReply,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(enableQuickReply = c) } }
                )
                SettingSwitchLine(
                    title = strings.modAutoClearBanner,
                    subtitle = strings.modAutoClearBannerDesc,
                    checked = settings.autoClearSystemBanner,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(autoClearSystemBanner = c) } }
                )
                EditorialOutlinedButton(
                    text = strings.btnDisableSystemBanners,
                    onClick = { PermissionUtils.openXosBannerNotificationSettings(context) },
                    fullWidth = true
                )
                EditorialOutlinedButton(
                    text = "${strings.modAppFilter} (${settings.blockedNotificationPackages.size} ${strings.mutedSuffix})",
                    icon = Icons.Rounded.FilterList,
                    onClick = { activePicker = ActivePicker.NOTIF_APPS },
                    fullWidth = true
                )
            }
            EditorialRowDivider()
        }

        item(key = "music") {
            ModuleFlatRow(
                icon = Icons.Rounded.MusicNote,
                title = strings.modMusic,
                desc = strings.modMusicDesc,
                checked = settings.enableMusic,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableMusic = c) } }
            ) {
                SettingSwitchLine(
                    title = strings.modVisualizer,
                    subtitle = "",
                    checked = settings.enableMusicVisualizer,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(enableMusicVisualizer = c) } }
                )
            }
            EditorialRowDivider()
        }

        item(key = "calls") {
            ModuleFlatRow(
                icon = Icons.Rounded.Call,
                title = strings.modCalls,
                desc = strings.modCallsDesc,
                checked = settings.enableCalls,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableCalls = c) } }
            )
        }

        // ---- SECTION 2: SYSTEM POPUPS ----
        item(key = "sec_system") { EditorialSectionHeader(strings.secSystemPopups) }

        item(key = "charging") {
            ModuleFlatRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = strings.modCharging,
                desc = strings.modChargingDesc,
                checked = settings.enableChargingPopup,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableChargingPopup = c) } }
            )
            EditorialRowDivider()
        }

        item(key = "bluetooth") {
            ModuleFlatRow(
                icon = Icons.Rounded.Bluetooth,
                title = strings.modBluetooth,
                desc = strings.modBluetoothDesc,
                checked = settings.enableBluetoothPopup,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableBluetoothPopup = c) } }
            )
            EditorialRowDivider()
        }

        item(key = "volume_popup") {
            ModuleFlatRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = strings.modVolumePopup,
                desc = strings.modVolumePopupDesc,
                checked = settings.enableVolumePopup,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableVolumePopup = c) } }
            )
            EditorialRowDivider()
        }

        item(key = "ringer_popup") {
            ModuleFlatRow(
                icon = Icons.Rounded.NotificationsActive,
                title = strings.modRingerPopup,
                desc = strings.modRingerPopupDesc,
                checked = settings.enableRingerPopup,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableRingerPopup = c) } }
            )
        }

        // ---- SECTION 3: NOTCH TOOLS ----
        item(key = "sec_tools") { EditorialSectionHeader(strings.secTools) }

        item(key = "pocket") {
            ModuleFlatRow(
                icon = Icons.Rounded.Inventory2,
                title = strings.modPocket,
                desc = strings.modPocketDesc,
                checked = settings.enablePocket,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enablePocket = c) } }
            ) {
                EditorialOutlinedButton(
                    text = strings.clearAllBtn,
                    danger = true,
                    fullWidth = true,
                    onClick = { showClearPocketConfirm = true }
                )
            }
            EditorialRowDivider()
        }

        item(key = "downloads") {
            ModuleFlatRow(
                icon = Icons.Rounded.Download,
                title = strings.modDownloads,
                desc = strings.modDownloadsDesc,
                checked = settings.enableDownloads,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableDownloads = c) } }
            )
            EditorialRowDivider()
        }

        item(key = "maps") {
            ModuleFlatRow(
                icon = Icons.Rounded.Map,
                title = strings.modMaps,
                desc = strings.modMapsDesc,
                checked = settings.enableMapsNav,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableMapsNav = c) } }
            )
            EditorialRowDivider()
        }

        item(key = "netspeed") {
            ModuleFlatRow(
                icon = Icons.Rounded.Speed,
                title = strings.modNetSpeed,
                desc = strings.modNetSpeedDesc,
                checked = settings.enableNetSpeed,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableNetSpeed = c) } }
            )
        }

        // ---- SECTION 4: GESTURES & PERFORMANCE ----
        item(key = "sec_gestures") { EditorialSectionHeader(strings.secGesturesPerf) }

        item(key = "gestures") {
            ModuleFlatRow(
                icon = Icons.Rounded.TouchApp,
                title = strings.modGestures,
                desc = strings.modGesturesDesc,
                checked = settings.enableGestures,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableGestures = c) } }
            ) {
                OptionChipGroup(
                    label = strings.gestureSwipe,
                    options = listOf(
                        SwipeGestureAction.VOLUME to strings.actVolume,
                        SwipeGestureAction.BRIGHTNESS to strings.actBrightness,
                        SwipeGestureAction.NONE to strings.actNone
                    ),
                    selected = settings.swipeAction,
                    onSelect = { act -> onUpdateSettings { it.copy(swipeAction = act) } }
                )

                OptionChipGroup(
                    label = strings.gestureLongPress,
                    options = listOf(
                        LongPressAction.FLASHLIGHT to strings.actFlashlight,
                        LongPressAction.SCREENSHOT to strings.actScreenshot,
                        LongPressAction.OPEN_POCKET to strings.actOpenPocket,
                        LongPressAction.NONE to strings.actNone
                    ),
                    selected = settings.longPressAction,
                    onSelect = { act -> onUpdateSettings { it.copy(longPressAction = act) } }
                )

                OptionChipGroup(
                    label = strings.gestureDoubleTap,
                    options = listOf(
                        DoubleTapAction.OPEN_POCKET to strings.actOpenPocket,
                        DoubleTapAction.LOCK_SCREEN to strings.actLockScreen,
                        DoubleTapAction.OPEN_APP to strings.actOpenApp,
                        DoubleTapAction.NONE to strings.actNone
                    ),
                    selected = settings.doubleTapAction,
                    onSelect = { act -> onUpdateSettings { it.copy(doubleTapAction = act) } }
                )

                AnimatedVisibility(visible = settings.doubleTapAction == DoubleTapAction.OPEN_APP) {
                    EditorialOutlinedButton(
                        text = if (favoriteAppLabel.isBlank()) strings.pickFavoriteApp
                        else "${strings.pickFavoriteApp}: $favoriteAppLabel",
                        fullWidth = true,
                        onClick = { activePicker = ActivePicker.FAVORITE_APP }
                    )
                }
            }
            EditorialRowDivider()
        }

        item(key = "gaming") {
            ModuleFlatRow(
                icon = Icons.Rounded.SportsEsports,
                title = strings.modGaming,
                desc = strings.modGamingDesc,
                checked = settings.enableGamingMode,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableGamingMode = c) } }
            ) {
                EditorialOutlinedButton(
                    text = "${strings.modGamingApps} (${settings.gamingPackages.size})",
                    fullWidth = true,
                    onClick = { activePicker = ActivePicker.GAMING_APPS }
                )
            }
            EditorialRowDivider()
        }

        item(key = "split") {
            ModuleFlatRow(
                icon = Icons.Rounded.DynamicFeed,
                title = strings.modSplitIsland,
                desc = strings.modSplitIslandDesc,
                checked = settings.enableSplitIsland,
                onCheckedChange = { c -> onUpdateSettings { it.copy(enableSplitIsland = c) } }
            )
            Spacer(Modifier.height(18.dp))
        }
    }

    if (showClearPocketConfirm) {
        Dialog(onDismissRequest = { showClearPocketConfirm = false }) {
            EditorialDialogSurface(cornerRadius = 18.dp) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.confirmClearPocketTitle,
                        color = p.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.confirmClearPocketBody,
                        color = p.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                    ) {
                        EditorialOutlinedButton(
                            text = strings.cancelBtn,
                            muted = true,
                            onClick = { showClearPocketConfirm = false }
                        )
                        EditorialOutlinedButton(
                            text = strings.confirmBtn,
                            danger = true,
                            onClick = {
                                showClearPocketConfirm = false
                                scope.launch {
                                    pocketRepository.clearAll()
                                    Toast.makeText(context, strings.pocketClearedToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    when (activePicker) {
        ActivePicker.NOTIF_APPS -> AppPickerDialog(
            title = strings.modAppFilter,
            multiSelect = true,
            selectedPackages = settings.blockedNotificationPackages,
            invertSelectionLabel = true,
            helperSubtitle = strings.appFilterHint,
            onTogglePackage = { pkg ->
                onUpdateSettings { cur ->
                    val next = cur.blockedNotificationPackages.toMutableSet()
                    if (!next.add(pkg)) next.remove(pkg)
                    cur.copy(blockedNotificationPackages = next)
                }
            },
            onDismiss = { activePicker = ActivePicker.NONE }
        )

        ActivePicker.GAMING_APPS -> AppPickerDialog(
            title = strings.modGamingApps,
            multiSelect = true,
            selectedPackages = settings.gamingPackages,
            onTogglePackage = { pkg ->
                onUpdateSettings { cur ->
                    val next = cur.gamingPackages.toMutableSet()
                    if (!next.add(pkg)) next.remove(pkg)
                    cur.copy(gamingPackages = next)
                }
            },
            onDismiss = { activePicker = ActivePicker.NONE }
        )

        ActivePicker.FAVORITE_APP -> AppPickerDialog(
            title = strings.pickFavoriteApp,
            multiSelect = false,
            selectedPackages = setOf(settings.doubleTapAppPackage),
            onTogglePackage = { pkg ->
                onUpdateSettings { it.copy(doubleTapAppPackage = pkg) }
            },
            onDismiss = { activePicker = ActivePicker.NONE }
        )

        ActivePicker.NONE -> Unit
    }
}

@Composable
private fun ModuleFlatRow(
    icon: ImageVector,
    title: String,
    desc: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    extraContent: (@Composable () -> Unit)? = null
) {
    val p = LocalFalconPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EditorialIconBox(icon = icon, dimmed = !checked)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = p.textPrimary, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(desc, color = p.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
            EditorialSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }

        if (extraContent != null) {
            AnimatedVisibility(
                visible = checked,
                enter = fadeIn(tween(90)) + expandVertically(tween(110)),
                exit = fadeOut(tween(75)) + shrinkVertically(tween(95))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    extraContent()
                }
            }
        }
    }
}

@Composable
private fun <T> OptionChipGroup(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val p = LocalFalconPalette.current
    val buzz = rememberEditorialBuzz()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = p.textPrimary, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (value, text) ->
                val isSel = value == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Transparent)
                        .border(
                            width = if (isSel) 1.4.dp else 1.dp,
                            color = if (isSel) p.border else p.borderSubtle,
                            shape = RoundedCornerShape(999.dp)
                        )
                        .clickable {
                            buzz()
                            onSelect(value)
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = text,
                        color = if (isSel) p.textPrimary else p.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
