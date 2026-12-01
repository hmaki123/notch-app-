package com.falcon.notch.services

import android.app.Application
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import com.falcon.notch.FalconNotchApp
import com.falcon.notch.util.PermissionUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Bank-Safe Mode (same idea as 3-Finger Shot's InstaPay guard):
 *
 * The moment InstaPay becomes the foreground app, Falcon Notch steps completely aside:
 *  - the overlay windows are REMOVED (not just hidden) via [paused] observed by the listener / accessibility host,
 *  - if WRITE_SECURE_SETTINGS was granted over ADB, our optional Accessibility service is switched off too,
 * and as soon as the user leaves InstaPay everything is restored automatically.
 *
 * Detection = UsageStats foreground events (Usage Access) polled very lightly while the screen is on
 * + instant hint from our Accessibility service window events when it is running.
 */
object BankGuard {

    private const val PREFS = "falcon_bank_guard"
    private const val KEY_ACC_SUSPENDED = "acc_suspended"
    private const val FULL_SCAN_LOOKBACK_MS = 10 * 60_000L

    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()

    private val lock = Any()
    private var instaForeground = false
    private val instaActivities = HashSet<String>()
    private var cursorMs = 0L
    private var needsFullScan = true

    @Volatile
    private var accSuspended = false

    @Volatile
    private var appCtx: Context? = null
    @Volatile
    private var cachedPowerManager: PowerManager? = null
    @Volatile
    private var cachedUsageStatsManager: UsageStatsManager? = null
    @Volatile
    private var guardScope: CoroutineScope? = null
    private var loopJob: Job? = null
    private var restoreJob: Job? = null
    private var stripVerifyJob: Job? = null

    fun start(app: Application, scope: CoroutineScope) {
        guardScope = scope
        if (loopJob?.isActive == true) return
        val ctxInit = app.applicationContext
        appCtx = ctxInit
        cachedPowerManager = ctxInit.getSystemService(Context.POWER_SERVICE) as? PowerManager
        cachedUsageStatsManager = ctxInit.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        accSuspended = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ACC_SUSPENDED, false)

        loopJob = scope.launch {
            while (isActive) {
                val ctx = appCtx ?: break
                val cfg = runCatching { FalconNotchApp.instance.stateEngine.settings.value }.getOrNull()
                val featureOn = cfg?.bankSafeModeEnabled == true
                val hasUsage = PermissionUtils.hasUsageStatsPermission(ctx)

                if (!featureOn) {
                    resetState()
                    publish()
                    delay(2000L)
                    continue
                }
                if (!hasUsage) {
                    // Only the Accessibility hint (if running) can drive the state in this case.
                    delay(2500L)
                    continue
                }

                val pm = cachedPowerManager
                if (pm != null && !pm.isInteractive) {
                    delay(2500L)
                    continue
                }

                runCatching { pollOnce(ctx) }
                publish()
                val accConnected = runCatching {
                    FalconNotchApp.instance.stateEngine.snapshot.value.isAccessibilityConnected
                }.getOrDefault(false)
                val pollDelayMs = when {
                    _paused.value -> 550L
                    accConnected -> 1200L
                    else -> 500L
                }
                delay(pollDelayMs)
            }
        }
    }

    /**
     * Instant hint from IslandAccessibilityService window events.
     * Pausing is always instant; un-pausing from this path is only allowed when Usage Access is
     * missing (otherwise the reliable UsageStats poll decides, so transient dialogs never un-pause us).
     */
    fun notifyForeground(pkg: String?, cls: String?) {
        val ctx = appCtx ?: return
        if (pkg.isNullOrBlank()) return
        val cfg = runCatching { FalconNotchApp.instance.stateEngine.settings.value }.getOrNull() ?: return
        if (!cfg.bankSafeModeEnabled) return
        val hasUsage = PermissionUtils.hasUsageStatsPermission(ctx)
        synchronized(lock) {
            if (isInstaPayPackage(pkg)) {
                instaForeground = true
                instaActivities.add(cls ?: pkg)
            } else if (!hasUsage && !isTransientSystemPackage(pkg, cls)) {
                instaForeground = false
                instaActivities.clear()
            }
        }
        publish()
    }

    private fun resetState() {
        synchronized(lock) {
            instaForeground = false
            instaActivities.clear()
            needsFullScan = true
        }
    }

    private fun pollOnce(ctx: Context) {
        val usm = cachedUsageStatsManager ?: (ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager)?.also {
            cachedUsageStatsManager = it
        } ?: return
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (needsFullScan) {
                cursorMs = now - FULL_SCAN_LOOKBACK_MS
                instaForeground = false
                instaActivities.clear()
                needsFullScan = false
            }
        }
        val events = usm.queryEvents(cursorMs, now) ?: return
        val ev = UsageEvents.Event()
        var maxTs = cursorMs
        synchronized(lock) {
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                val pkg = ev.packageName ?: continue
                if (ev.timeStamp > maxTs) maxTs = ev.timeStamp
                when (ev.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (isInstaPayPackage(pkg)) {
                            instaForeground = true
                            instaActivities.add(ev.className ?: pkg)
                        } else if (!isTransientSystemPackage(pkg, ev.className)) {
                            instaForeground = false
                            instaActivities.clear()
                        }
                    }
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        if (isInstaPayPackage(pkg)) {
                            instaActivities.remove(ev.className ?: pkg)
                        }
                    }
                }
            }
        }
        cursorMs = if (maxTs > cursorMs) maxTs + 1 else maxOf(cursorMs, now - 90_000L)
    }

    private fun publish() {
        val ctx = appCtx ?: return
        val newVal = synchronized(lock) { instaForeground }
        if (_paused.value != newVal) {
            if (newVal) {
                // Record & update Settings.Secure FIRST before emitting _paused = true so
                // IslandAccessibilityService.disableSelf() cannot erase the "was enabled" evidence!
                onPausedChanged(ctx, true)
                _paused.value = true
            } else {
                _paused.value = false
                onPausedChanged(ctx, false)
            }
        } else if (!newVal && accSuspended && restoreJob?.isActive != true) {
            // Fresh process or retry after exit: restore our Accessibility service automatically.
            onPausedChanged(ctx, false)
        }
    }

    private fun onPausedChanged(ctx: Context, paused: Boolean) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (paused) {
            restoreJob?.cancel()
            restoreJob = null
            stripVerifyJob?.cancel()
            stripVerifyJob = null
            val accConnected = runCatching {
                FalconNotchApp.instance.stateEngine.snapshot.value.isAccessibilityConnected
            }.getOrDefault(false)
            val wasEnabled = accConnected ||
                PermissionUtils.isAccessibilityEnabled(ctx)
            if (wasEnabled) {
                accSuspended = true
                prefs.edit().putBoolean(KEY_ACC_SUSPENDED, true).apply()
                if (PermissionUtils.hasSecureSettingsPermission(ctx)) {
                    PermissionUtils.setAccessibilityServiceEnabled(ctx, false)
                    // Re-verify twice so simultaneous sibling writes (e.g. 3-Finger Shot) can never re-add us.
                    stripVerifyJob = guardScope?.launch {
                        for (checkDelay in longArrayOf(80L, 200L)) {
                            delay(checkDelay)
                            if (!_paused.value || !accSuspended) return@launch
                            if (PermissionUtils.isAccessibilityListedInSettings(ctx)) {
                                PermissionUtils.setAccessibilityServiceEnabled(ctx, false)
                            }
                        }
                    }
                }
            }
        } else if (accSuspended) {
            stripVerifyJob?.cancel()
            stripVerifyJob = null
            if (!PermissionUtils.hasSecureSettingsPermission(ctx)) {
                accSuspended = false
                prefs.edit().putBoolean(KEY_ACC_SUSPENDED, false).apply()
                return
            }
            if (restoreJob?.isActive == true) return
            val scope = guardScope ?: return
            restoreJob = scope.launch {
                // Attempt immediate restore, then verify/retry so simultaneous sibling restores
                // (e.g., 3-Finger Shot restoring at the exact same moment) never overwrite our entry!
                val delays = longArrayOf(0L, 350L, 800L, 1400L, 2200L)
                for (waitMs in delays) {
                    if (waitMs > 0L) delay(waitMs)
                    if (_paused.value || !accSuspended) return@launch
                    PermissionUtils.setAccessibilityServiceEnabled(ctx, true)
                    if (waitMs == 0L) delay(320L)
                    if (_paused.value) return@launch
                    if (PermissionUtils.isAccessibilityListedInSettings(ctx) &&
                        PermissionUtils.isAccessibilityBound(ctx)
                    ) {
                        accSuspended = false
                        prefs.edit().putBoolean(KEY_ACC_SUSPENDED, false).apply()
                        return@launch
                    }
                }
            }
        }
    }

    internal fun computeUpdatedAccessibilityServicesList(
        currentList: String,
        fullComponent: String,
        shortComponent: String,
        enabled: Boolean
    ): String = PermissionUtils.computeUpdatedAccessibilityServicesList(
        currentList = currentList,
        fullComponent = fullComponent,
        shortComponent = shortComponent,
        enabled = enabled
    )

    private fun isInstaPayPackage(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        val l = pkg.lowercase()
        return l == "com.egyptianbanks.instapay" || l.contains("instapay") || l.contains("egyptianbanks")
    }

    /** System surfaces that can pop above InstaPay (biometric, keyboard, permission, credential dialogs...). */
    private fun isTransientSystemPackage(pkg: String, cls: String?): Boolean {
        val l = pkg.lowercase()
        val c = cls?.lowercase().orEmpty()
        if (l == "android" || l == "com.android.systemui" || l == "com.google.android.gms" || l == "com.transsion.aod") {
            return true
        }
        if (l == "com.android.settings" && (
                c.contains("confirm") || c.contains("biometric") || c.contains("credential") ||
                    c.contains("password") || c.contains("fingerprint") || c.contains("lock") ||
                    c.contains("dialog") || c.contains("chooser")
                )
        ) {
            return true
        }
        return l.contains("biometric") ||
            l.contains("fingerprint") ||
            l.contains("facelock") ||
            l.contains("faceunlock") ||
            l.contains("keyguard") ||
            l.contains("permissioncontroller") ||
            l.contains("inputmethod") ||
            l.contains("keyboard") ||
            l.contains("latinime") ||
            l.contains("gboard") ||
            l.contains("intentresolver")
    }
}
