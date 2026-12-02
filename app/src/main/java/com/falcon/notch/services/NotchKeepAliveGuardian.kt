package com.falcon.notch.services

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobService
import android.app.job.JobScheduler
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationCompat
import com.falcon.notch.FalconNotchApp
import com.falcon.notch.R
import com.falcon.notch.ui.MainActivity
import com.falcon.notch.util.PermissionUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Background survival & self-healing guardian for Falcon Notch on aggressive OEM ROMs
 * (Infinix / TECNO XOS Usf_Hiber, TranPM, RAM Cleaner, Recents task sweep, and Android 14-16 freeze).
 *
 * Guarantees Falcon Notch stays alive 24/7 & auto-rebinds even if swiped from Recents:
 * 1. Immediate `specialUse` ForegroundService (FOREGROUND_SERVICE_IMMEDIATE, silent IMPORTANCE_MIN).
 * 2. Instant one-shot JobScheduler + AlarmManager revive on `onTaskRemoved()` (<1s respawn after Recents clear).
 * 3. Persisted 15-minute JobScheduler guardian survives SIGKILL, RAM Cleaner, and device reboots.
 * 4. Serialized self-healing for BOTH NotificationListener (`requestRebind`) AND AccessibilityService
 *    (`mCrashedServices` recovery via safe >=900ms serialized WRITE_SECURE_SETTINGS cycle).
 */
object NotchKeepAliveHelper {

    const val ACTION_REBIND_CHECK = "com.falcon.notch.ACTION_REBIND_CHECK"
    private const val JOB_ID_GUARDIAN = 6401
    private const val JOB_ID_INSTANT_REVIVE = 6405
    private const val REQ_REBIND_ALARM = 6411
    private const val REQ_REBIND_ALARM_BACKUP = 6412
    private const val REQ_FGS_REVIVE_ALARM = 6413
    private const val PERIODIC_INTERVAL_MS = 15L * 60L * 1000L

    private val guardianScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val notifHealMutex = Mutex()
    private val accHealMutex = Mutex()
    @Volatile
    private var lastNotifHealElapsedMs: Long = 0L
    @Volatile
    private var lastAccHealElapsedMs: Long = 0L

    fun ensureListenerComponentEnabled(context: Context) {
        runCatching {
            val appCtx = context.applicationContext
            val pm = appCtx.packageManager
            val cn = ComponentName(appCtx, IslandNotificationListener::class.java)
            if (pm.getComponentEnabledSetting(cn) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                pm.setComponentEnabledSetting(
                    cn,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    fun shouldStayAlive(context: Context): Boolean {
        val app = runCatching { FalconNotchApp.instance }.getOrNull() ?: return false
        val cfg = app.stateEngine.settings.value
        if (!cfg.masterEnabled) return false
        val hasNotif = PermissionUtils.isNotificationListenerEnabled(context)
        val hasOverlay = PermissionUtils.canDrawOverlays(context)
        val hasAcc = PermissionUtils.isAccessibilityEnabled(context)
        return hasNotif || hasOverlay || hasAcc
    }

    fun ensureRunningIfEligible(context: Context) {
        val appCtx = context.applicationContext
        ensureListenerComponentEnabled(appCtx)
        if (!shouldStayAlive(appCtx)) {
            stopAll(appCtx)
            return
        }
        schedulePeriodicGuardian(appCtx)
        startForegroundGuardian(appCtx)
        requestNotificationRebindIfNeeded(appCtx)
        ensureServicesHealthyAsync(appCtx)
    }

    fun stopAll(context: Context) {
        val appCtx = context.applicationContext
        cancelRebindAlarm(appCtx)
        runCatching {
            val js = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            js?.cancel(JOB_ID_GUARDIAN)
            js?.cancel(JOB_ID_INSTANT_REVIVE)
        }
        runCatching {
            appCtx.stopService(Intent(appCtx, NotchKeepAliveService::class.java))
        }
    }

    fun startForegroundGuardian(context: Context) {
        val appCtx = context.applicationContext
        if (!shouldStayAlive(appCtx)) return
        val intent = Intent(appCtx, NotchKeepAliveService::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appCtx.startForegroundService(intent)
            } else {
                appCtx.startService(intent)
            }
        }
    }

    fun schedulePeriodicGuardian(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            val js = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (js.getPendingJob(JOB_ID_GUARDIAN) != null) return
            val job = JobInfo.Builder(
                JOB_ID_GUARDIAN,
                ComponentName(appCtx, NotchKeepAliveJobService::class.java)
            )
                .setPeriodic(PERIODIC_INTERVAL_MS)
                .setPersisted(true)
                .build()
            js.schedule(job)
        }
    }

    /**
     * Triggered inside onTaskRemoved() when the user clears Falcon Notch from Recent Apps.
     * Combines an immediate JobScheduler one-shot job (<700ms) + dual wakeup alarms + FGS kick
     * so XOS/OEM task killing never shuts down the notch.
     */
    fun scheduleInstantRevive(context: Context) {
        val appCtx = context.applicationContext
        if (!shouldStayAlive(appCtx)) return
        schedulePeriodicGuardian(appCtx)
        startForegroundGuardian(appCtx)
        runCatching {
            val js = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            val builder = JobInfo.Builder(
                JOB_ID_INSTANT_REVIVE,
                ComponentName(appCtx, NotchKeepAliveJobService::class.java)
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Expedited jobs execute immediately with BFGS quota and avoid Android 16 deadline warnings.
                builder.setExpedited(true)
            } else {
                builder.setMinimumLatency(150L).setOverrideDeadline(700L)
            }
            js?.schedule(builder.build())
        }
        scheduleForegroundServiceAlarm(appCtx, delayMs = 600L)
        scheduleRebindCheck(appCtx, delayMs = 1300L, requestCode = REQ_REBIND_ALARM)
        scheduleRebindCheck(appCtx, delayMs = 4200L, requestCode = REQ_REBIND_ALARM_BACKUP)
    }

    private fun scheduleForegroundServiceAlarm(appCtx: Context, delayMs: Long) {
        if (!shouldStayAlive(appCtx)) return
        runCatching {
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildForegroundRevivePendingIntent(appCtx, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
            val triggerAt = SystemClock.elapsedRealtime() + delayMs.coerceIn(400L, 10_000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } else {
                am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        }
    }

    fun schedulePostBackgroundSanityCheck(context: Context) {
        val appCtx = context.applicationContext
        if (!shouldStayAlive(appCtx)) return
        // Arms an OS-side wake before XOS SwipeUpCleanPolicy can SIGKILL the process on Recents clear.
        scheduleRebindCheck(appCtx, delayMs = 2400L, requestCode = REQ_REBIND_ALARM_BACKUP)
    }

    fun cancelPostBackgroundSanityCheck(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildRebindPendingIntent(appCtx, REQ_REBIND_ALARM_BACKUP, PendingIntent.FLAG_NO_CREATE)
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun scheduleRebindCheck(
        context: Context,
        delayMs: Long = 2200L,
        requestCode: Int = REQ_REBIND_ALARM
    ) {
        val appCtx = context.applicationContext
        if (!shouldStayAlive(appCtx)) return
        runCatching {
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildRebindPendingIntent(appCtx, requestCode, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
            val triggerAt = SystemClock.elapsedRealtime() + delayMs.coerceIn(600L, 15_000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } else {
                am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        }
    }

    fun cancelRebindAlarm(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            for (req in intArrayOf(REQ_REBIND_ALARM, REQ_REBIND_ALARM_BACKUP)) {
                val pi = buildRebindPendingIntent(appCtx, req, PendingIntent.FLAG_NO_CREATE)
                if (pi != null) {
                    am.cancel(pi)
                    pi.cancel()
                }
            }
            buildForegroundRevivePendingIntent(appCtx, PendingIntent.FLAG_NO_CREATE)?.let { fgsPi ->
                am.cancel(fgsPi)
                fgsPi.cancel()
            }
        }
    }

    fun requestNotificationRebindIfNeeded(context: Context) {
        val appCtx = context.applicationContext
        ensureListenerComponentEnabled(appCtx)
        val app = runCatching { FalconNotchApp.instance }.getOrNull() ?: return
        healLockStateNow(appCtx)
        val snap = app.stateEngine.snapshot.value
        if (PermissionUtils.isNotificationListenerEnabled(appCtx) && !snap.isNotificationListenerConnected) {
            runCatching {
                NotificationListenerService.requestRebind(
                    ComponentName(appCtx, IslandNotificationListener::class.java)
                )
            }
        } else if (PermissionUtils.canDrawOverlays(appCtx) &&
            !snap.isAccessibilityConnected &&
            !snap.isOverlayHostConnected
        ) {
            app.stateEngine.notifyOverlayPermissionChanged()
        }
    }

    /**
     * Breaks out of OEM ActivityManager's 90s-900s `mRestartingServices` penalty after Recents swipe:
     * When XOS kills the process, `IslandNotificationListener` is NOT snoozed, so `requestRebind()` alone
     * is ignored by Android `ManagedServices`. Briefly cycling `COMPONENT_ENABLED_STATE_DISABLED -> ENABLED`
     * with `DONT_KILL_APP` forces `NotificationManagerService` to drop the dead `ServiceRecord` and rebind
     * `IslandNotificationListener` into our live process in ~350ms without touching user permissions!
     */
    suspend fun healNotificationListenerIfStuck(context: Context, forceImmediate: Boolean = false) {
        val appCtx = context.applicationContext
        ensureListenerComponentEnabled(appCtx)
        val app = runCatching { FalconNotchApp.instance }.getOrNull() ?: return
        if (!shouldStayAlive(appCtx)) return
        if (!PermissionUtils.isNotificationListenerEnabled(appCtx)) return
        if (app.stateEngine.snapshot.value.isNotificationListenerConnected) return

        val cn = ComponentName(appCtx, IslandNotificationListener::class.java)
        runCatching { NotificationListenerService.requestRebind(cn) }

        if (!forceImmediate) {
            delay(650L)
        }
        if (app.stateEngine.snapshot.value.isNotificationListenerConnected) return

        notifHealMutex.withLock {
            if (!shouldStayAlive(appCtx) ||
                !PermissionUtils.isNotificationListenerEnabled(appCtx) ||
                app.stateEngine.snapshot.value.isNotificationListenerConnected
            ) {
                return
            }
            val now = SystemClock.elapsedRealtime()
            val cooldown = if (forceImmediate) 2_500L else 4_500L
            if (now - lastNotifHealElapsedMs < cooldown) return
            lastNotifHealElapsedMs = now

            val pm = appCtx.packageManager
            runCatching {
                try {
                    pm.setComponentEnabledSetting(
                        cn,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                    delay(300L)
                } finally {
                    pm.setComponentEnabledSetting(
                        cn,
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
                NotificationListenerService.requestRebind(cn)
            }
        }
    }

    fun ensureServicesHealthyAsync(
        context: Context,
        forceImmediateAccHeal: Boolean = false,
        onComplete: (() -> Unit)? = null
    ) {
        val appCtx = context.applicationContext
        val app = runCatching { FalconNotchApp.instance }.getOrNull()
        if (app == null) {
            onComplete?.invoke()
            return
        }
        val scope = runCatching { app.appScope }.getOrDefault(guardianScope)
        scope.launch(Dispatchers.Main.immediate) {
            try {
                if (!shouldStayAlive(appCtx)) return@launch
                requestNotificationRebindIfNeeded(appCtx)
                healNotificationListenerIfStuck(appCtx, forceImmediate = forceImmediateAccHeal)

                if (!BankGuard.paused.value &&
                    app.stateEngine.settings.value.masterEnabled &&
                    PermissionUtils.isAccessibilityListedInSettings(appCtx) &&
                    PermissionUtils.hasSecureSettingsPermission(appCtx) &&
                    !app.stateEngine.snapshot.value.isAccessibilityConnected
                ) {
                    if (!forceImmediateAccHeal) {
                        // Let Android 16's native AccessibilityManager rebind finish before touching Settings.Secure.
                        delay(2800L)
                    }
                    accHealMutex.withLock {
                        val snapNow = app.stateEngine.snapshot.value
                        // Never disable AccessibilityService while it is already connected in this process:
                        // Android 16 mCrashedServices can make isAccessibilityBound() transiently return false.
                        val stillNeedsHeal = !BankGuard.paused.value &&
                            app.stateEngine.settings.value.masterEnabled &&
                            PermissionUtils.isAccessibilityListedInSettings(appCtx) &&
                            !snapNow.isAccessibilityConnected &&
                            !PermissionUtils.isAccessibilityBound(appCtx)
                        if (stillNeedsHeal) {
                            val now = SystemClock.elapsedRealtime()
                            val cooldown = if (forceImmediateAccHeal) 5_000L else 30_000L
                            if (now - lastAccHealElapsedMs >= cooldown) {
                                lastAccHealElapsedMs = now
                                PermissionUtils.setAccessibilityServiceEnabled(appCtx, false)
                                delay(1100L)
                                if (!BankGuard.paused.value &&
                                    app.stateEngine.settings.value.masterEnabled &&
                                    !app.stateEngine.snapshot.value.isAccessibilityConnected
                                ) {
                                    PermissionUtils.setAccessibilityServiceEnabled(appCtx, true)
                                }
                            }
                        }
                    }
                }
            } finally {
                onComplete?.invoke()
            }
        }
    }

    fun healLockStateNow(context: Context) {
        val app = runCatching { FalconNotchApp.instance }.getOrNull() ?: return
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val interactive = pm?.isInteractive != false
        val locked = !interactive || (km?.isKeyguardLocked == true)
        val snap = app.stateEngine.snapshot.value
        if (interactive && !locked && (snap.isDeviceLocked || !snap.isScreenInteractive)) {
            app.stateEngine.onScreenWake(isStillLocked = false)
        }
    }

    private fun buildRebindPendingIntent(appCtx: Context, requestCode: Int, baseFlags: Int): PendingIntent? {
        val intent = Intent(appCtx, NotchRebindReceiver::class.java).apply {
            action = ACTION_REBIND_CHECK
        }
        return PendingIntent.getBroadcast(
            appCtx,
            requestCode,
            intent,
            baseFlags or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildForegroundRevivePendingIntent(appCtx: Context, baseFlags: Int): PendingIntent? {
        val intent = Intent(appCtx, NotchKeepAliveService::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(
                appCtx,
                REQ_FGS_REVIVE_ALARM,
                intent,
                baseFlags or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getService(
                appCtx,
                REQ_FGS_REVIVE_ALARM,
                intent,
                baseFlags or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}

class NotchKeepAliveService : Service() {

    companion object {
        private const val CHANNEL_ID = "falcon_notch_keepalive"
        private const val NOTIF_ID = 6402
    }

    private var screenReceiverRegistered = false
    private val serviceWatchScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val screenHealReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT,
                Intent.ACTION_USER_UNLOCKED -> {
                    NotchKeepAliveHelper.healLockStateNow(context)
                    NotchKeepAliveHelper.ensureServicesHealthyAsync(context)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startSilentForeground()
        registerScreenHealReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startSilentForeground()
        if (!NotchKeepAliveHelper.shouldStayAlive(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        NotchKeepAliveHelper.schedulePeriodicGuardian(this)
        NotchKeepAliveHelper.ensureServicesHealthyAsync(this)
        // Event-driven self-heal watchdog: runs ONLY while NotificationListener is disconnected (0% idle CPU once bound!)
        serviceWatchScope.launch {
            val retryDelays = longArrayOf(1200L, 3500L, 6500L)
            for (waitMs in retryDelays) {
                delay(waitMs)
                val app = runCatching { FalconNotchApp.instance }.getOrNull() ?: break
                if (app.stateEngine.snapshot.value.isNotificationListenerConnected) break
                if (!NotchKeepAliveHelper.shouldStayAlive(this@NotchKeepAliveService)) break
                NotchKeepAliveHelper.healNotificationListenerIfStuck(this@NotchKeepAliveService)
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (NotchKeepAliveHelper.shouldStayAlive(this)) {
            NotchKeepAliveHelper.scheduleInstantRevive(this)
        }
    }

    override fun onDestroy() {
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenHealReceiver) }
            screenReceiverRegistered = false
        }
        serviceWatchScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        super.onDestroy()
    }

    private fun registerScreenHealReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_USER_UNLOCKED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenHealReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                registerReceiver(screenHealReceiver, filter)
            }
            screenReceiverRegistered = true
        }
    }

    private fun startSilentForeground() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = getSystemService(NotificationManager::class.java)
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    setShowBadge(false)
                    enableLights(false)
                    enableVibration(false)
                    setSound(null, null)
                    lockscreenVisibility = Notification.VISIBILITY_SECRET
                }
                nm?.createNotificationChannel(channel)
            }
            val openAppPi = PendingIntent.getActivity(
                this,
                6403,
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("Active")
                .setContentIntent(openAppPi)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .setOngoing(true)
                .setSilent(true)
                .setShowWhen(false)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        }
    }
}

class NotchRebindReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != NotchKeepAliveHelper.ACTION_REBIND_CHECK) return
        if (!NotchKeepAliveHelper.shouldStayAlive(context)) return
        val snap = runCatching { FalconNotchApp.instance.stateEngine.snapshot.value }.getOrNull()
        if (snap != null) {
            val needNotif = PermissionUtils.isNotificationListenerEnabled(context) &&
                !snap.isNotificationListenerConnected
            val needAcc = PermissionUtils.isAccessibilityListedInSettings(context) &&
                !BankGuard.paused.value &&
                !snap.isAccessibilityConnected
            val needOverlay = PermissionUtils.canDrawOverlays(context) &&
                !BankGuard.paused.value &&
                !snap.isOverlayHostConnected
            if (!needNotif && !needAcc && !needOverlay) {
                return
            }
        }
        NotchKeepAliveHelper.schedulePeriodicGuardian(context)
        NotchKeepAliveHelper.startForegroundGuardian(context)
        val pending = goAsync()
        NotchKeepAliveHelper.ensureServicesHealthyAsync(context) {
            runCatching { pending.finish() }
        }
    }
}

class NotchKeepAliveJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        if (!NotchKeepAliveHelper.shouldStayAlive(applicationContext)) {
            return false
        }
        NotchKeepAliveHelper.startForegroundGuardian(applicationContext)
        NotchKeepAliveHelper.ensureServicesHealthyAsync(applicationContext) {
            runCatching { jobFinished(params, false) }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}
