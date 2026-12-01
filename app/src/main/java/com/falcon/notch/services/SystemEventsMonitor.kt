package com.falcon.notch.services

import android.Manifest
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.falcon.notch.data.AppLanguage
import com.falcon.notch.state.IslandActivity
import com.falcon.notch.state.IslandStateEngine
import com.falcon.notch.state.SystemPopupKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Locale

class SystemEventsMonitor(
    private val context: Context,
    private val engine: IslandStateEngine,
    private val scope: CoroutineScope
) {
    private var isRegistered = false
    private var latestBatteryPct: Int = -1
    private var alertedLowBattery = false
    private var lastRingerMode: Int = -1
    private var lastHeadsetPlugState: Int = -1
    private var netSpeedJob: Job? = null
    private var netSpeedObserverJob: Job? = null
    private var unlockWatchJob: Job? = null

    private val audioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    private val keyguardManager by lazy {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }
    private val powerManager by lazy {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }

    /**
     * Watches keyguard unlock briefly (<= 6s max) after SCREEN_ON as a fallback if OEM freezer
     * delays ACTION_USER_PRESENT, without burning battery with a 35s polling loop.
     */
    private fun startUnlockWatch() {
        unlockWatchJob?.cancel()
        unlockWatchJob = scope.launch {
            repeat(24) {
                delay(250L)
                val interactive = powerManager?.isInteractive != false
                if (!interactive) return@launch
                if (keyguardManager?.isKeyguardLocked == false) {
                    engine.onScreenWake(isStillLocked = false)
                    return@launch
                }
            }
        }
    }

    private val protectedSystemReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context, intent: Intent) {
            // ALWAYS track screen/lock lifecycle even when masterEnabled is temporarily OFF
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    unlockWatchJob?.cancel()
                    unlockWatchJob = null
                    engine.onScreenOff()
                    return
                }
                Intent.ACTION_SCREEN_ON -> {
                    val locked = keyguardManager?.isKeyguardLocked == true
                    engine.onScreenWake(isStillLocked = locked)
                    runCatching { audioManager?.ringerMode }?.getOrNull()?.let(engine::setRingerMode)
                    if (locked) {
                        startUnlockWatch()
                    } else {
                        unlockWatchJob?.cancel()
                        unlockWatchJob = null
                    }
                    return
                }
                Intent.ACTION_USER_PRESENT, Intent.ACTION_USER_UNLOCKED -> {
                    unlockWatchJob?.cancel()
                    unlockWatchJob = null
                    engine.onScreenWake(isStillLocked = false)
                    return
                }
            }

            val settings = engine.settings.value
            if (!settings.masterEnabled) return

            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    if (!settings.enableChargingPopup) return
                    val pct = readBatteryPercent()
                    engine.postActivity(
                        IslandActivity.SystemPopup(
                            id = "sys_charging",
                            kind = SystemPopupKind.CHARGING,
                            title = "Charging",
                            subtitle = if (pct >= 0) "$pct%" else "",
                            progress = if (pct >= 0) pct / 100f else null,
                            accentColor = 0xFF60A5FA.toInt()
                        ),
                        autoDismissMs = 3200L
                    )
                }

                Intent.ACTION_POWER_DISCONNECTED -> {
                    if (!settings.enableChargingPopup) return
                    val pct = readBatteryPercent()
                    engine.postActivity(
                        IslandActivity.SystemPopup(
                            id = "sys_charging",
                            kind = SystemPopupKind.CHARGING,
                            title = "Unplugged",
                            subtitle = if (pct >= 0) "$pct%" else "",
                            progress = if (pct >= 0) pct / 100f else null,
                            accentColor = 0xFF94A3B8.toInt()
                        ),
                        autoDismissMs = 2000L
                    )
                }

                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    val pct = if (level >= 0) (level * 100) / scale else -1
                    latestBatteryPct = pct
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL

                    if (!isCharging && pct in 1..15 && !alertedLowBattery && settings.enableChargingPopup) {
                        alertedLowBattery = true
                        engine.postActivity(
                            IslandActivity.SystemPopup(
                                id = "sys_low_battery",
                                kind = SystemPopupKind.LOW_BATTERY,
                                title = "Low Battery",
                                subtitle = "$pct%",
                                progress = pct / 100f,
                                accentColor = 0xFFEF4444.toInt()
                            ),
                            autoDismissMs = 3800L
                        )
                    } else if (pct > 20 || isCharging) {
                        alertedLowBattery = false
                    }
                }

                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)
                    if (mode == -1) return
                    engine.setRingerMode(mode)
                    if (mode == lastRingerMode) return
                    val isFirst = lastRingerMode == -1
                    lastRingerMode = mode
                    if (isFirst || !settings.enableRingerPopup) return

                    val title = when (mode) {
                        AudioManager.RINGER_MODE_SILENT -> "Silent Mode"
                        AudioManager.RINGER_MODE_VIBRATE -> "Vibrate Mode"
                        else -> "Ring Mode"
                    }
                    engine.postActivity(
                        IslandActivity.SystemPopup(
                            id = "sys_ringer",
                            kind = SystemPopupKind.RINGER_MODE,
                            title = title,
                            accentColor = 0xFF60A5FA.toInt()
                        ),
                        autoDismissMs = 2200L
                    )
                }

                AudioManager.ACTION_HEADSET_PLUG -> {
                    if (!settings.enableBluetoothPopup) return
                    val state = intent.getIntExtra("state", -1)
                    if (state == -1 || state == lastHeadsetPlugState) return
                    val isFirst = lastHeadsetPlugState == -1
                    lastHeadsetPlugState = state
                    if (isFirst) return

                    engine.postActivity(
                        IslandActivity.SystemPopup(
                            id = "sys_headset",
                            kind = SystemPopupKind.HEADSET,
                            title = "Headphones",
                            subtitle = if (state == 1) "Connected" else "Unplugged",
                            accentColor = if (state == 1) 0xFF38BDF8.toInt() else 0xFF94A3B8.toInt()
                        ),
                        autoDismissMs = 2500L
                    )
                }

                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    if (!settings.enableBluetoothPopup) return
                    val deviceName = extractBluetoothName(intent) ?: "Bluetooth Device"
                    engine.postActivity(
                        IslandActivity.SystemPopup(
                            id = "sys_bluetooth",
                            kind = SystemPopupKind.BLUETOOTH,
                            title = deviceName,
                            subtitle = "Connected",
                            accentColor = 0xFF38BDF8.toInt()
                        ),
                        autoDismissMs = 3200L
                    )
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    if (!settings.enableBluetoothPopup) return
                    val deviceName = extractBluetoothName(intent) ?: "Bluetooth Device"
                    engine.postActivity(
                        IslandActivity.SystemPopup(
                            id = "sys_bluetooth",
                            kind = SystemPopupKind.BLUETOOTH,
                            title = deviceName,
                            subtitle = "Disconnected",
                            accentColor = 0xFF94A3B8.toInt()
                        ),
                        autoDismissMs = 2400L
                    )
                }
            }
        }
    }

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != "android.media.VOLUME_CHANGED_ACTION") return
            val settings = engine.settings.value
            if (!settings.masterEnabled || !settings.enableVolumePopup) return
            if (engine.snapshot.value.isGestureScrubbing || engine.snapshot.value.isDeviceLocked) return
            val stream = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
            if (stream != AudioManager.STREAM_MUSIC) return
            val vol = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", -1)
            val prev = intent.getIntExtra("android.media.EXTRA_PREV_VOLUME_STREAM_VALUE", -1)
            if (vol < 0 || vol == prev) return
            val max = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
            val pct = (vol * 100) / max
            engine.postActivity(
                IslandActivity.SystemPopup(
                    id = "sys_volume",
                    kind = SystemPopupKind.VOLUME,
                    title = "Volume",
                    subtitle = "$pct%",
                    progress = vol.toFloat() / max.toFloat(),
                    accentColor = 0xFF38BDF8.toInt()
                ),
                autoDismissMs = 1700L
            )
        }
    }

    private fun readBatteryPercent(): Int {
        if (latestBatteryPct >= 0) return latestBatteryPct
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        return bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: -1
    }

    @SuppressLint("MissingPermission")
    private fun extractBluetoothName(intent: Intent): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return null
        }
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        return runCatching { device?.name }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun start() {
        engine.setDeviceLocked(keyguardManager?.isKeyguardLocked == true)
        runCatching { audioManager?.ringerMode }?.getOrNull()?.let { initialMode ->
            lastRingerMode = initialMode
            engine.setRingerMode(initialMode)
        }

        if (!isRegistered) {
            val protectedFilter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_USER_UNLOCKED)
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                addAction(AudioManager.ACTION_HEADSET_PLUG)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            }
            val volumeFilter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(protectedSystemReceiver, protectedFilter, Context.RECEIVER_EXPORTED)
                context.registerReceiver(volumeReceiver, volumeFilter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(protectedSystemReceiver, protectedFilter)
                context.registerReceiver(volumeReceiver, volumeFilter)
            }
            isRegistered = true
        }

        // Only poll network speed when feature is ON AND screen is unlocked & interactive!
        netSpeedObserverJob?.cancel()
        netSpeedObserverJob = scope.launch {
            combine(engine.settings, engine.snapshot) { cfg, snap ->
                cfg.masterEnabled && cfg.enableNetSpeed && snap.isScreenInteractive && !snap.isDeviceLocked
            }.distinctUntilChanged().collectLatest { shouldRun ->
                if (shouldRun) {
                    startNetSpeedLoop()
                } else {
                    stopNetSpeedLoop()
                }
            }
        }
    }

    fun stop() {
        unlockWatchJob?.cancel()
        unlockWatchJob = null
        netSpeedObserverJob?.cancel()
        stopNetSpeedLoop()
        if (isRegistered) {
            runCatching { context.unregisterReceiver(protectedSystemReceiver) }
            runCatching { context.unregisterReceiver(volumeReceiver) }
            isRegistered = false
        }
    }

    private fun startNetSpeedLoop() {
        if (netSpeedJob?.isActive == true) return
        netSpeedJob = scope.launch {
            var lastRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
            var lastTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
            var lastTs = System.currentTimeMillis()
            while (true) {
                delay(1500L)
                val now = System.currentTimeMillis()
                val elapsedSec = ((now - lastTs).coerceAtLeast(500L)) / 1000.0
                val rx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
                val tx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
                val rxPerSec = ((rx - lastRx).coerceAtLeast(0L)) / elapsedSec
                val txPerSec = ((tx - lastTx).coerceAtLeast(0L)) / elapsedSec
                lastRx = rx
                lastTx = tx
                lastTs = now

                engine.postActivity(
                    IslandActivity.NetSpeedActivity(
                        downloadText = formatSpeed(rxPerSec),
                        uploadText = formatSpeed(txPerSec)
                    )
                )
            }
        }
    }

    private fun stopNetSpeedLoop() {
        netSpeedJob?.cancel()
        netSpeedJob = null
        engine.removeActivity("net_speed")
    }

    private fun formatSpeed(bytesPerSec: Double): String {
        return when {
            bytesPerSec >= 1_048_576.0 -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / 1_048_576.0)
            bytesPerSec >= 1024.0 -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
            else -> "${bytesPerSec.toInt()} B/s"
        }
    }
}
