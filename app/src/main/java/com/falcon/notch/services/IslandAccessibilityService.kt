package com.falcon.notch.services

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.service.notification.NotificationListenerService
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.falcon.notch.FalconNotchApp
import com.falcon.notch.util.PermissionUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Optional Accessibility host for full global actions (Screenshot, Lock Screen, Gaming auto-detect).
 * When disabled (recommended for InstaPay / banking apps), IslandNotificationListener seamlessly
 * hosts the exact same OverlayWindowHost using TYPE_APPLICATION_OVERLAY instead!
 */
class IslandAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        internal var activeInstance: IslandAccessibilityService? = null

        internal fun matchesInstaPayLaunchLabel(text: CharSequence?): Boolean {
            if (text.isNullOrBlank()) return false
            val s = text.toString().trim().lowercase()
            return s == "instapay" || s.contains("instapay") ||
                s.contains("انستاباي") || s.contains("إنستاباي") || s.contains("انستا باي") || s.contains("إنستا باي")
        }
    }

    private val app get() = FalconNotchApp.instance
    private val engine get() = app.stateEngine
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val keyguardManager by lazy { getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager }
    private var overlayHost: OverlayWindowHost? = null

    internal fun disableImmediatelyForBank() {
        overlayHost?.detach()
        overlayHost = null
        if (activeInstance === this || activeInstance == null) {
            engine.setServiceStatus(accessibilityConnected = false)
        }
        runCatching { disableSelf() }
    }

    internal fun detachHostForReplacement() {
        overlayHost?.detach()
        overlayHost = null
        serviceScope.coroutineContext[kotlinx.coroutines.Job]?.let { job ->
            // Stop child collectors on superseded binding without killing process scope.
            job.children.forEach { it.cancel() }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val previous = activeInstance
        if (previous != null && previous !== this) {
            previous.detachHostForReplacement()
        }
        activeInstance = this
        if (BankGuard.paused.value) {
            activeInstance = null
            engine.setServiceStatus(accessibilityConnected = false)
            runCatching { disableSelf() }
            return
        }
        // Signal accessibilityConnected FIRST so NotificationListener detaches TYPE_APPLICATION_OVERLAY cleanly
        engine.setServiceStatus(accessibilityConnected = true)
        NotchKeepAliveHelper.ensureRunningIfEligible(this)

        val host = OverlayWindowHost(
            serviceContext = this,
            windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            engine = engine,
            pocketRepository = app.pocketRepository,
            scope = serviceScope,
            onTakeScreenshot = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                }
            },
            onLockScreen = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                }
            }
        )
        overlayHost = host
        // Bank-Safe Mode: remove our overlay windows & unbind while InstaPay is open, restore right after it closes
        serviceScope.launch {
            BankGuard.paused.collect { bankPaused ->
                if (bankPaused) {
                    host.detach()
                    runCatching { disableSelf() }
                } else if (!host.isAttached) {
                    host.attach()
                }
            }
        }

        // Self-heal NotificationListener binding whenever AccessibilityService connects (breaks XOS 90s penalty!)
        serviceScope.launch {
            repeat(4) { attempt ->
                if (engine.snapshot.value.isNotificationListenerConnected) return@launch
                NotchKeepAliveHelper.healNotificationListenerIfStuck(
                    context = this@IslandAccessibilityService,
                    forceImmediate = (attempt == 0)
                )
                delay(2200L * (attempt + 1))
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        if (type == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            val clickedInstaPay = matchesInstaPayLaunchLabel(event.contentDescription) ||
                event.text.any { matchesInstaPayLaunchLabel(it) }
            if (clickedInstaPay) {
                BankGuard.notifyPreLaunchHint("launcher_click")
            }
            return
        }
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            val cls = event.className?.toString()
            if ((pkg == "com.android.systemui" || pkg == "android") &&
                (matchesInstaPayLaunchLabel(cls) || matchesInstaPayLaunchLabel(event.contentDescription) ||
                    event.text.any { matchesInstaPayLaunchLabel(it) })
            ) {
                BankGuard.notifyPreLaunchHint("starting_window")
                return
            }
            BankGuard.notifyForeground(pkg, cls)
            if (pkg == "com.transsion.aod") {
                engine.setDeviceLocked(true)
                return
            }
            if (engine.snapshot.value.isDeviceLocked && keyguardManager?.isKeyguardLocked == false) {
                engine.setDeviceLocked(false)
            }
            if (pkg != packageName && pkg != "com.android.systemui") {
                if (engine.snapshot.value.isCalibrationPreview) {
                    engine.setCalibrationPreview(false)
                }
                engine.setForegroundPackage(pkg)
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlayHost?.onConfigurationChanged(newConfig)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        overlayHost?.detach()
        overlayHost = null
        if (activeInstance === this) {
            activeInstance = null
            engine.setServiceStatus(accessibilityConnected = false)
        }
        return super.onUnbind(intent)
    }

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        super.onTaskRemoved(rootIntent)
        if (NotchKeepAliveHelper.shouldStayAlive(this)) {
            NotchKeepAliveHelper.scheduleInstantRevive(this)
        }
    }

    override fun onDestroy() {
        overlayHost?.detach()
        overlayHost = null
        // Notify AFTER detach only if this instance was still the active one, preventing stale bindings
        // from tearing down a replacement host or falsely forcing NotificationListener double-attach.
        if (activeInstance === this) {
            activeInstance = null
            engine.setServiceStatus(accessibilityConnected = false)
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}
