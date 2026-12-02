package com.falcon.notch.services

import android.app.KeyguardManager
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.LruCache
import android.view.WindowManager
import com.falcon.notch.FalconNotchApp
import com.falcon.notch.state.IslandActivity
import com.falcon.notch.state.MediaActionBridge
import com.falcon.notch.state.NavDirection
import com.falcon.notch.state.ReplyActionData
import com.falcon.notch.util.PermissionUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class IslandNotificationListener : NotificationListenerService(), MediaActionBridge {

    private val app get() = FalconNotchApp.instance
    private val engine get() = app.stateEngine
    private val appScope get() = app.appScope

    private var hostScope: CoroutineScope? = null
    private var overlayHost: OverlayWindowHost? = null

    private val powerManager by lazy { getSystemService(Context.POWER_SERVICE) as? PowerManager }
    private val keyguardManager by lazy { getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager }

    /**
     * Self-heals stale lock state whenever OS Binder IPC wakes this listener after OEM cgroup freeze
     * (e.g. XOS Usf_Hiber holding ACTION_USER_PRESENT while frozen on screen-off).
     */
    private fun healLockStateIfUnlocked() {
        val snap = engine.snapshot.value
        if (snap.isDeviceLocked || !snap.isScreenInteractive) {
            val isInteractive = powerManager?.isInteractive != false
            val isLocked = !isInteractive || (keyguardManager?.isKeyguardLocked == true)
            if (isInteractive && !isLocked) {
                engine.onScreenWake(isStillLocked = false)
            }
        }
    }

    private val accentCache = LruCache<String, Int>(64)
    private val appNameCache = LruCache<String, String>(128)
    private val appIconCache = LruCache<String, Bitmap>(48)
    private val autoClearedKeys = ConcurrentHashMap.newKeySet<String>()
    private val catchUpDeliveredPosts = ConcurrentHashMap.newKeySet<String>()

    private val controllerLock = Any()
    private var mediaSessionManager: MediaSessionManager? = null
    @Volatile
    private var activeController: MediaController? = null
    @Volatile
    private var lastWasPlaying: Boolean = false
    private val trackedControllers = linkedMapOf<MediaController, MediaController.Callback>()
    private val sessionLastActiveMs = mutableMapOf<MediaSession.Token, Long>()
    private val sessionOsOrder = mutableMapOf<MediaSession.Token, Int>()
    private var lastPlayingToken: MediaSession.Token? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        syncAllMediaControllers(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        healLockStateIfUnlocked()
        NotchKeepAliveHelper.cancelRebindAlarm(this)
        engine.setServiceStatus(notifConnected = true)
        engine.mediaBridge = this
        engine.notificationCancelBridge = { key ->
            runCatching { cancelNotification(key) }
        }
        NotchKeepAliveHelper.ensureRunningIfEligible(this)
        startOverlayHostArbitration()
        setupMediaSessions()
        syncActiveNotificationsCatchUp()
        // Retry once shortly after bind: MediaSessionManager & activeNotifications can populate ~200-450ms post-rebind.
        appScope.launch(Dispatchers.Main.immediate) {
            delay(450L)
            if (activeController == null) {
                setupMediaSessions()
            }
            syncActiveNotificationsCatchUp()
        }
    }

    private fun syncActiveNotificationsCatchUp() {
        runCatching {
            val nowMs = System.currentTimeMillis()
            activeNotifications?.forEach { sbn ->
                if (sbn.isOngoing) {
                    handleNotification(sbn, isInitialSync = true)
                } else if ((nowMs - sbn.postTime) in 0L..45_000L) {
                    // Catch up any fresh notification that arrived during the Recents-swipe respawn window!
                    val postSignature = "${sbn.key}_${sbn.postTime}"
                    if (catchUpDeliveredPosts.add(postSignature)) {
                        handleNotification(sbn, isInitialSync = false)
                    }
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        stopOverlayHostArbitration()
        engine.setServiceStatus(notifConnected = false)
        if (engine.mediaBridge === this) engine.mediaBridge = null
        engine.notificationCancelBridge = null
        detachMediaSessions()
        engine.clearNotificationListenerActivities()
        // Auto-schedule background rebind on unexpected OEM disconnect so user never has to open MainActivity!
        if (NotchKeepAliveHelper.shouldStayAlive(this)) {
            NotchKeepAliveHelper.scheduleRebindCheck(this, delayMs = 2000L)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlayHost?.onConfigurationChanged(newConfig)
    }

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        super.onTaskRemoved(rootIntent)
        if (NotchKeepAliveHelper.shouldStayAlive(this)) {
            NotchKeepAliveHelper.scheduleInstantRevive(this)
        }
    }

    override fun onDestroy() {
        stopOverlayHostArbitration()
        detachMediaSessions()
        if (engine.mediaBridge === this) engine.mediaBridge = null
        engine.notificationCancelBridge = null
        super.onDestroy()
    }

    /**
     * Permanently hosts the Liquid Glass notch via TYPE_APPLICATION_OVERLAY inside this OS-bound
     * NotificationListenerService whenever optional AccessibilityService is OFF (InstaPay/banking safe,
     * zero persistent shade notification, survives Recents clear & auto-rebinds on boot!).
     */
    private fun startOverlayHostArbitration() {
        stopOverlayHostArbitration()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        hostScope = scope
        scope.launch {
            combine(
                engine.snapshot.map { it.isAccessibilityConnected }.distinctUntilChanged(),
                engine.overlayPermissionTick,
                BankGuard.paused
            ) { accConnected, _, bankPaused -> accConnected to bankPaused }.collect { (accConnected, bankPaused) ->
                if (bankPaused) {
                    // InstaPay / bank app is in the foreground: remove our overlay window completely!
                    overlayHost?.detach()
                    overlayHost = null
                } else if (accConnected) {
                    overlayHost?.detach()
                    overlayHost = null
                } else if (PermissionUtils.canDrawOverlays(this@IslandNotificationListener)) {
                    if (overlayHost == null) {
                        val backoffDelays = longArrayOf(0L, 450L, 1000L, 2000L, 4000L)
                        for (waitMs in backoffDelays) {
                            if (waitMs > 0L) delay(waitMs)
                            if (engine.snapshot.value.isAccessibilityConnected ||
                                !PermissionUtils.canDrawOverlays(this@IslandNotificationListener)
                            ) {
                                break
                            }
                            val host = OverlayWindowHost(
                                serviceContext = this@IslandNotificationListener,
                                windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                                engine = engine,
                                pocketRepository = app.pocketRepository,
                                scope = scope
                            )
                            if (host.attach()) {
                                overlayHost = host
                                break
                            }
                        }
                    }
                } else {
                    overlayHost?.detach()
                    overlayHost = null
                }
            }
        }
    }

    private fun stopOverlayHostArbitration() {
        overlayHost?.detach()
        overlayHost = null
        hostScope?.cancel()
        hostScope = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        healLockStateIfUnlocked()
        handleNotification(sbn, isInitialSync = false)
        reconcileActiveDownloads()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (autoClearedKeys.remove(sbn.key)) {
            reconcileActiveDownloads()
            return
        }
        engine.removeByNotificationKey(sbn.key)
        reconcileActiveDownloads()
    }

    private fun reconcileActiveDownloads() {
        if (!engine.hasAnyDownload()) return
        val liveKeys = runCatching {
            activeNotifications?.mapNotNull { it.key }?.toSet()
        }.getOrNull() ?: return
        engine.pruneDownloadsMissingFromKeys(liveKeys)
    }

    private fun isSystemChargingOrUsbAlert(
        pkg: String,
        notif: Notification,
        extras: android.os.Bundle
    ): Boolean {
        val dedicatedPowerPkgs = pkg == "com.transsion.batterylab" ||
            pkg == "com.transsion.aichargeprovider" ||
            pkg == "com.mediatek.batterywarning" ||
            pkg == "com.android.systemui.charge.overlay"
        if (dedicatedPowerPkgs) return true
        val systemUtilPkgs = pkg == "com.android.systemui" ||
            pkg == "android" ||
            pkg == "com.transsion.systemui.plugins" ||
            pkg == "com.transsion.phonemanager" ||
            pkg == "com.transsion.phonemaster" ||
            pkg == "com.transsion.ossettingsext" ||
            pkg == "com.transsion.systemserver"
        if (!systemUtilPkgs) {
            return false
        }
        val ch = (notif.channelId ?: "").lowercase()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.lowercase().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.lowercase().orEmpty()
        val combined = "$ch $title $text"
        return combined.contains("charg") ||
            combined.contains("securecharge") ||
            combined.contains("usb") ||
            combined.contains("battery") ||
            combined.contains("power") ||
            combined.contains("شحن") ||
            combined.contains("الشاحن") ||
            combined.contains("بطارية") ||
            combined.contains("البطارية")
    }

    private fun handleNotification(sbn: StatusBarNotification, isInitialSync: Boolean) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val notif = sbn.notification ?: return
        val extras = notif.extras ?: return

        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (isSystemChargingOrUsbAlert(pkg, notif, extras)) return

        // 1. Incoming / Active Calls (CATEGORY_CALL or CallStyle)
        val isCallStyle = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            extras.containsKey(Notification.EXTRA_CALL_PERSON)
        if (notif.category == Notification.CATEGORY_CALL || isCallStyle) {
            if (!engine.settings.value.enableCalls) return
            val caller = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
                ?: getAppName(pkg)
            val subtitle = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val actions = notif.actions.orEmpty()

            val answerAction = actions.firstOrNull { act ->
                val t = act.title?.toString()?.lowercase().orEmpty()
                t.contains("answer") || t.contains("accept") || t.contains("رد") || t.contains("قبول") ||
                    t.contains("répondre") || t.contains("antworten")
            }
            val declineAction = actions.firstOrNull { act ->
                if (act === answerAction) return@firstOrNull false
                val t = act.title?.toString()?.lowercase().orEmpty()
                t.contains("decline") || t.contains("reject") || t.contains("hang") ||
                    t.contains("end") || t.contains("dismiss") ||
                    t.contains("رفض") || t.contains("إنهاء") || t.contains("إغلاق") ||
                    t.contains("refuser") || t.contains("ablehnen")
            }

            val senderPhoto = extractLargeIconOnly(notif)
            val realAppIcon = getAppIconBitmap(pkg)
            engine.postActivity(
                IslandActivity.ActiveCall(
                    id = "call_${sbn.key}",
                    notificationKey = sbn.key,
                    callerName = caller,
                    subtitle = subtitle,
                    isIncoming = answerAction != null,
                    icon = senderPhoto ?: realAppIcon,
                    appIcon = realAppIcon,
                    answerIntent = answerAction?.actionIntent,
                    declineIntent = declineAction?.actionIntent,
                    contentIntent = notif.contentIntent,
                    accentColor = if (answerAction != null) 0xFF60A5FA.toInt() else 0xFF38BDF8.toInt()
                )
            )
            return
        }

        // 2. Turn-by-Turn Navigation (Google Maps & Waze)
        if ((pkg == "com.google.android.apps.maps" || pkg == "com.waze") && sbn.isOngoing) {
            if (!engine.settings.value.enableMapsNav) return
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val sub = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
            if (title.isBlank() && text.isBlank()) return

            val combined = "$title $text".lowercase()
            val direction = when {
                combined.contains("u-turn") || combined.contains("u turn") ||
                    combined.contains("العودة للخلف") || combined.contains("استدر للخلف") -> NavDirection.U_TURN
                combined.contains("left") || combined.contains("يسار") || combined.contains("اليسار") -> NavDirection.LEFT
                combined.contains("right") || combined.contains("يمين") || combined.contains("اليمين") -> NavDirection.RIGHT
                combined.contains("arrived") || combined.contains("destination") || combined.contains("وصلت") -> NavDirection.DESTINATION
                else -> NavDirection.STRAIGHT
            }
            engine.postActivity(
                IslandActivity.NavigationActivity(
                    notificationKey = sbn.key,
                    instruction = text.ifBlank { title },
                    distanceText = title.ifBlank { "" },
                    etaText = sub,
                    direction = direction,
                    contentIntent = notif.contentIntent
                )
            )
            return
        }

        // 3. Active Download / Transfer / Upload Progress (handles completion, indeterminate handoff & 99% freeze)
        val downloadId = "dl_${sbn.key}"
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progressVal = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val combinedProgressText = "$pkg $rawTitle $rawText".lowercase()
        val looksCompletedText = combinedProgressText.contains("complete") ||
            combinedProgressText.contains("finished") ||
            combinedProgressText.contains("uploaded") ||
            combinedProgressText.contains("تم الإرسال") ||
            combinedProgressText.contains("تم الرفع") ||
            combinedProgressText.contains("تم التحميل") ||
            combinedProgressText.contains("تم التنزيل") ||
            combinedProgressText.contains("اكتمل")

        if (!extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) {
            if (progressMax > 0 && !indeterminate && progressVal < progressMax && !looksCompletedText) {
                if (!engine.settings.value.enableDownloads) return
                val looksLikeDownload = notif.category == Notification.CATEGORY_PROGRESS ||
                    pkg.contains("download") || pkg.contains("browser") || pkg.contains("chrome") ||
                    pkg.contains("vending") || pkg.contains("telegram") || pkg.contains("adm") ||
                    pkg.contains("whatsapp") ||
                    combinedProgressText.contains("download") || combinedProgressText.contains("upload") ||
                    combinedProgressText.contains("sending") || combinedProgressText.contains("install") ||
                    combinedProgressText.contains("تحميل") || combinedProgressText.contains("تنزيل") ||
                    combinedProgressText.contains("إرسال") || combinedProgressText.contains("تثبيت")

                if (looksLikeDownload) {
                    engine.postActivity(
                        IslandActivity.DownloadActivity(
                            id = downloadId,
                            notificationKey = sbn.key,
                            fileName = rawTitle.ifBlank { getAppName(pkg) },
                            progress = progressVal,
                            max = progressMax,
                            contentIntent = notif.contentIntent
                        )
                    )
                    return
                }
            } else if (engine.hasActivity(downloadId)) {
                // Notification finished (progressMax == 0, indeterminate final pass, >= max, or "Sent"/"Completed")
                engine.removeActivity(downloadId)
                if (sbn.isOngoing) return
            }
        }

        if (isInitialSync || sbn.isOngoing) return
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return

        // 4. Standard Notifications & Messages (with Quick Reply extraction)
        val cfg = engine.settings.value
        if (!cfg.enableNotifications || cfg.blockedNotificationPackages.contains(pkg)) return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val (stackedBody, latestMsgText, latestFromSelf) = analyzeMessagingStyleExtras(extras, title)
        val body = stackedBody.ifBlank { bigText.ifBlank { text } }
        if (title.isBlank() && body.isBlank()) return

        // Suppress self-reply confirmation echoes (e.g. "You: ..." after sending via Quick Reply)
        if (latestFromSelf || isSelfSenderLabel(title, extras) ||
            engine.isQuickReplyEcho(sbn.key, pkg, body, latestMsgText.ifBlank { text })
        ) {
            return
        }

        val resolvedTitle = resolveConversationTitle(extras, title).ifBlank { getAppName(pkg) }
        val appName = getAppName(pkg)
        val cachedAccent = accentCache.get(pkg) ?: 0xFF38BDF8.toInt()
        val replyAction = if (cfg.enableQuickReply) extractQuickReply(notif) else null
        val hasMessagingMessages = extras.containsKey(Notification.EXTRA_MESSAGES)
        if (isBackgroundSyncNoiseNotification(
                category = notif.category,
                channelId = notif.channelId,
                title = title,
                body = body,
                hasQuickReply = replyAction != null,
                hasMessagingMessages = hasMessagingMessages
            )
        ) {
            return
        }
        val notifId = "notif_${sbn.key}"
        val sbnKey = sbn.key
        val contentIntent = notif.contentIntent
        val isOngoing = sbn.isOngoing

        // Decode bitmaps off the Binder/Main thread to prevent touch & notification jank
        appScope.launch(Dispatchers.Default) {
            val senderPhoto = extractLargeIconOnly(notif, extras)
            val realAppIcon = getAppIconBitmap(pkg)
            val iconBmp = senderPhoto ?: realAppIcon

            engine.postActivity(
                IslandActivity.IncomingNotification(
                    id = notifId,
                    notificationKey = sbnKey,
                    packageName = pkg,
                    appName = appName,
                    title = resolvedTitle,
                    message = body,
                    icon = iconBmp,
                    appIcon = realAppIcon,
                    hasContactAvatar = senderPhoto != null,
                    contentIntent = contentIntent,
                    replyAction = replyAction,
                    extraActions = emptyList(),
                    accentColor = cachedAccent
                )
            )

            if (accentCache.get(pkg) == null) {
                val color = PermissionUtils.extractAccentColor(realAppIcon ?: iconBmp, fallback = 0xFF38BDF8.toInt())
                accentCache.put(pkg, color)
                engine.updateActivityAccent(notifId, color)
            }
        }

        if (cfg.autoClearSystemBanner && !isOngoing && replyAction == null) {
            autoClearedKeys.add(sbnKey)
            runCatching { cancelNotification(sbnKey) }.onFailure {
                autoClearedKeys.remove(sbnKey)
            }
        }
    }

    private fun isSelfSenderLabel(label: String, extras: android.os.Bundle): Boolean {
        val clean = label.trim()
        if (clean.isEmpty()) return false
        val selfDisplay = extras.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME)?.toString()?.trim().orEmpty()
        if (selfDisplay.isNotBlank() && clean.equals(selfDisplay, ignoreCase = true)) return true
        return clean.equals("You", ignoreCase = true) ||
            clean.equals("Me", ignoreCase = true) ||
            clean == "أنت" ||
            clean == "انت" ||
            clean == "أنا" ||
            clean == "انا"
    }

    private fun resolveConversationTitle(extras: android.os.Bundle, fallbackTitle: String): String {
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        return if (isSelfSenderLabel(fallbackTitle, extras) && convTitle.isNotBlank()) convTitle else fallbackTitle
    }

    @Suppress("DEPRECATION")
    private fun analyzeMessagingStyleExtras(
        extras: android.os.Bundle,
        headerTitle: String
    ): Triple<String, String, Boolean> {
        val msgBundles = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (!msgBundles.isNullOrEmpty()) {
            val parsed = Notification.MessagingStyle.Message.getMessagesFromBundleArray(msgBundles)
            val selfPerson = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_MESSAGING_PERSON, android.app.Person::class.java)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                extras.getParcelable(Notification.EXTRA_MESSAGING_PERSON)
            } else {
                null
            }
            val latest = parsed.lastOrNull()
            val latestText = latest?.text?.toString()?.trim().orEmpty()
            val latestSenderName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                latest?.senderPerson?.name?.toString()?.trim().orEmpty()
            } else {
                latest?.sender?.toString()?.trim().orEmpty()
            }
            val latestFromSelf = latest != null && (
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                    selfPerson != null &&
                    latest.senderPerson != null &&
                    ((selfPerson.key != null && selfPerson.key == latest.senderPerson?.key) ||
                        (!selfPerson.name.isNullOrBlank() &&
                            selfPerson.name.toString().equals(latestSenderName, ignoreCase = true)))) ||
                    isSelfSenderLabel(latestSenderName, extras)
                )

            val lines = parsed.takeLast(25).mapNotNull { msg ->
                val txt = msg.text?.toString()?.trim().orEmpty()
                if (txt.isBlank()) return@mapNotNull null
                val sender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    msg.senderPerson?.name?.toString()?.trim().orEmpty()
                } else {
                    msg.sender?.toString()?.trim().orEmpty()
                }
                if (sender.isNotBlank() && !sender.equals(headerTitle, ignoreCase = true)) {
                    "$sender: $txt"
                } else {
                    txt
                }
            }
            val stacked = if (lines.size >= 2 || (lines.size == 1 && lines.first().contains(": "))) {
                lines.joinToString("\n")
            } else {
                ""
            }
            return Triple(stacked, latestText, latestFromSelf)
        }
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        if (!textLines.isNullOrEmpty()) {
            val lines = textLines.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) }.takeLast(25)
            if (lines.size >= 2) {
                return Triple(lines.joinToString("\n"), lines.last(), false)
            }
        }
        return Triple("", "", false)
    }

    private fun extractQuickReply(notif: Notification): ReplyActionData? {
        val actions = notif.actions ?: return null
        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            val input = remoteInputs.firstOrNull { it.allowFreeFormInput } ?: remoteInputs.firstOrNull()
            if (input != null && action.actionIntent != null) {
                return ReplyActionData(
                    actionIntent = action.actionIntent,
                    remoteInput = input,
                    label = action.title?.toString() ?: "Reply"
                )
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun extractLargeIconOnly(notif: Notification, extras: android.os.Bundle? = null): Bitmap? {
        val largeIcon = runCatching { notif.getLargeIcon()?.loadDrawable(this) }.getOrNull()
        if (largeIcon != null) {
            return PermissionUtils.drawableToBitmap(largeIcon, 96)
        }
        if (extras != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val msgBundles = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            if (!msgBundles.isNullOrEmpty()) {
                val parsed = Notification.MessagingStyle.Message.getMessagesFromBundleArray(msgBundles)
                val personIcon = parsed.lastOrNull()?.senderPerson?.icon
                val drawable = runCatching { personIcon?.loadDrawable(this) }.getOrNull()
                if (drawable != null) {
                    return PermissionUtils.drawableToBitmap(drawable, 96)
                }
            }
        }
        return null
    }

    private fun getAppIconBitmap(pkg: String): Bitmap? {
        appIconCache.get(pkg)?.let { return it }
        val bmp = runCatching {
            PermissionUtils.drawableToBitmap(packageManager.getApplicationIcon(pkg), 96)
        }.getOrNull()
        if (bmp != null) {
            appIconCache.put(pkg, bmp)
        }
        return bmp
    }

    private fun getAppName(pkg: String): String {
        appNameCache.get(pkg)?.let { return it }
        val resolved = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)
        appNameCache.put(pkg, resolved)
        return resolved
    }

    // ---- Recency-Aware Thread-Safe MediaSession Monitoring ----

    private fun setupMediaSessions() {
        runCatching {
            val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            mediaSessionManager = mgr
            val cn = ComponentName(this, IslandNotificationListener::class.java)
            mgr.addOnActiveSessionsChangedListener(sessionsListener, cn)
            val current = mgr.getActiveSessions(cn)
            syncAllMediaControllers(current)
        }
    }

    private fun detachMediaSessions() {
        val snapshot = synchronized(controllerLock) {
            val copy = trackedControllers.toList()
            trackedControllers.clear()
            sessionLastActiveMs.clear()
            sessionOsOrder.clear()
            lastPlayingToken = null
            copy
        }
        snapshot.forEach { (ctrl, cb) ->
            runCatching { ctrl.unregisterCallback(cb) }
        }
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        activeController = null
    }

    private fun syncAllMediaControllers(controllers: List<MediaController>) {
        val toUnregister = mutableListOf<Pair<MediaController, MediaController.Callback>>()
        val now = SystemClock.elapsedRealtime()
        synchronized(controllerLock) {
            sessionOsOrder.clear()
            controllers.forEachIndexed { index, ctrl ->
                sessionOsOrder[ctrl.sessionToken] = index
            }

            val stale = trackedControllers.keys.filter { existing ->
                controllers.none { it.sessionToken == existing.sessionToken }
            }
            stale.forEach { ctrl ->
                trackedControllers.remove(ctrl)?.let { cb -> toUnregister.add(ctrl to cb) }
                sessionLastActiveMs.remove(ctrl.sessionToken)
                if (lastPlayingToken == ctrl.sessionToken) {
                    lastPlayingToken = null
                }
            }

            controllers.forEach { ctrl ->
                val alreadyTracked = trackedControllers.keys.any { it.sessionToken == ctrl.sessionToken }
                val st = ctrl.playbackState?.state
                if (st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING) {
                    sessionLastActiveMs[ctrl.sessionToken] = now
                    lastPlayingToken = ctrl.sessionToken
                }
                if (!alreadyTracked) {
                    val cb = object : MediaController.Callback() {
                        override fun onPlaybackStateChanged(state: PlaybackState?) {
                            val code = state?.state
                            synchronized(controllerLock) {
                                if (code == PlaybackState.STATE_PLAYING || code == PlaybackState.STATE_BUFFERING) {
                                    sessionLastActiveMs[ctrl.sessionToken] = SystemClock.elapsedRealtime()
                                    lastPlayingToken = ctrl.sessionToken
                                } else if (code == PlaybackState.STATE_PAUSED && lastPlayingToken == ctrl.sessionToken) {
                                    // Keep the session the user JUST paused at the top of recency!
                                    sessionLastActiveMs[ctrl.sessionToken] = SystemClock.elapsedRealtime()
                                }
                            }
                            selectAndPushBestController()
                        }

                        override fun onMetadataChanged(metadata: MediaMetadata?) {
                            synchronized(controllerLock) {
                                val code = ctrl.playbackState?.state
                                if (code == PlaybackState.STATE_PLAYING ||
                                    code == PlaybackState.STATE_BUFFERING ||
                                    ctrl.sessionToken == lastPlayingToken
                                ) {
                                    sessionLastActiveMs[ctrl.sessionToken] = SystemClock.elapsedRealtime()
                                }
                            }
                            selectAndPushBestController()
                        }

                        override fun onSessionDestroyed() {
                            synchronized(controllerLock) {
                                trackedControllers.remove(ctrl)
                                sessionLastActiveMs.remove(ctrl.sessionToken)
                                sessionOsOrder.remove(ctrl.sessionToken)
                                if (lastPlayingToken == ctrl.sessionToken) {
                                    lastPlayingToken = null
                                }
                            }
                            selectAndPushBestController()
                        }
                    }
                    if (runCatching { ctrl.registerCallback(cb) }.isSuccess) {
                        trackedControllers[ctrl] = cb
                    }
                }
            }
        }
        toUnregister.forEach { (ctrl, cb) -> runCatching { ctrl.unregisterCallback(cb) } }
        selectAndPushBestController()
    }

    private fun isRealMediaController(ctrl: MediaController): Boolean {
        val pkg = ctrl.packageName.orEmpty()
        if (pkg.isBlank() ||
            pkg == packageName ||
            pkg == "com.android.server.telecom" ||
            pkg == "com.fasha.threefingershot"
        ) {
            return false
        }
        val state = ctrl.playbackState
        val stateCode = state?.state ?: PlaybackState.STATE_NONE
        if (stateCode == PlaybackState.STATE_NONE || stateCode == PlaybackState.STATE_STOPPED) {
            return false
        }
        val meta = ctrl.metadata
        val hasMetadata = meta != null && (
            !meta.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() ||
                !meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).isNullOrBlank() ||
                !meta.getString(MediaMetadata.METADATA_KEY_ARTIST).isNullOrBlank() ||
                meta.getLong(MediaMetadata.METADATA_KEY_DURATION) > 0L
            )
        val hasPlaybackActions = (state?.actions ?: 0L) != 0L
        // Filter out dummy/utility keep-alive or button-interceptor MediaSessions (metadata == null AND actions == 0)
        return hasMetadata || hasPlaybackActions
    }

    private fun selectAndPushBestController() {
        healLockStateIfUnlocked()
        val (rawList, activeTimes, osOrder, preferredToken) = synchronized(controllerLock) {
            Quad(
                trackedControllers.keys.toList(),
                sessionLastActiveMs.toMap(),
                sessionOsOrder.toMap(),
                lastPlayingToken
            )
        }

        val list = rawList.filter { isRealMediaController(it) }

        val comparator = compareByDescending<MediaController> { ctrl ->
            maxOf(
                activeTimes[ctrl.sessionToken] ?: 0L,
                ctrl.playbackState?.lastPositionUpdateTime ?: 0L
            )
        }.thenBy { osOrder[it.sessionToken] ?: Int.MAX_VALUE }

        val playing = list.filter {
            val st = it.playbackState?.state
            st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
        }.minWithOrNull(comparator)

        if (playing != null) {
            lastWasPlaying = true
            activeController = playing
            synchronized(controllerLock) {
                lastPlayingToken = playing.sessionToken
            }
            pushMediaUpdate(playing, popPill = true)
            return
        }

        // When paused: ALWAYS prefer the session the user JUST paused (never snap back to old YouTube!)
        val pausedList = list.filter { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        val paused = pausedList.firstOrNull { it.sessionToken == preferredToken }
            ?: pausedList.minWithOrNull(comparator)

        if (paused != null && lastWasPlaying) {
            lastWasPlaying = false
            activeController = paused
            pushMediaUpdate(paused, popPill = true)
        } else if (paused != null) {
            lastWasPlaying = false
            activeController = paused
            pushMediaUpdate(paused, popPill = false)
        } else {
            lastWasPlaying = false
            activeController = null
            if (!engine.isDemoMusicActive()) {
                engine.clearMusicCompletely()
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private fun pushMediaUpdate(controller: MediaController?, popPill: Boolean = true) {
        if (!engine.settings.value.enableMusic) {
            engine.clearMusicCompletely()
            return
        }
        if (controller == null) {
            engine.clearMusicCompletely()
            return
        }
        val state = controller.playbackState
        val stateCode = state?.state ?: PlaybackState.STATE_NONE
        if (stateCode == PlaybackState.STATE_NONE || stateCode == PlaybackState.STATE_STOPPED) {
            if (!engine.isDemoMusicActive()) {
                engine.clearMusicCompletely()
            }
            return
        }

        healLockStateIfUnlocked()
        val metadata = controller.metadata
        val pkgName = controller.packageName
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: getAppName(pkgName)
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: getAppName(pkgName)
        val rawArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val position = state?.position?.coerceAtLeast(0L) ?: 0L
        val isPlaying = stateCode == PlaybackState.STATE_PLAYING || stateCode == PlaybackState.STATE_BUFFERING
        val artCacheKey = "music_${pkgName}_${title.hashCode()}"
        val cachedAccent = accentCache.get(artCacheKey) ?: 0xFF818CF8.toInt()
        val updateTimeMs = System.currentTimeMillis()

        // Scale album art & decode icons off the Main/Binder thread!
        appScope.launch(Dispatchers.Default) {
            val mediaAppIcon = getAppIconBitmap(pkgName)
            val art = PermissionUtils.scaleBitmapPreservingAspect(rawArt, maxSizePx = 144) ?: mediaAppIcon

            val session = IslandActivity.MusicSession(
                packageName = pkgName,
                title = title,
                artist = artist,
                albumArt = art,
                appIcon = mediaAppIcon,
                isPlaying = isPlaying,
                durationMs = duration,
                positionMs = position,
                lastPositionUpdateMs = updateTimeMs,
                isDemo = false,
                accentColor = cachedAccent
            )

            if (popPill) {
                engine.postActivity(session)
            } else {
                engine.updateBackgroundMusicOnly(session)
            }

            if (accentCache.get(artCacheKey) == null && art != null) {
                val color = PermissionUtils.extractAccentColor(art, fallback = 0xFF818CF8.toInt())
                accentCache.put(artCacheKey, color)
                engine.updateActivityAccent("music", color)
            }
        }
    }

    override fun togglePlayPause() {
        val ctrl = activeController ?: return
        val isPlaying = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        if (isPlaying) ctrl.transportControls.pause() else ctrl.transportControls.play()
    }

    override fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    override fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    override fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs)
    }

    override fun openMediaApp() {
        val ctrl = activeController ?: return
        engine.systemBridge?.openPendingIntent(ctrl.sessionActivity, ctrl.packageName)
    }

    companion object {
        private val SYNC_NOISE_BODY_TOKENS = listOf(
            "checking for new messages",
            "checking for new calls",
            "checking for messages",
            "waiting for new messages",
            "syncing messages",
            "updating messages",
            "loading messages",
            "backing up messages",
            "backup in progress",
            "preparing backup",
            "finishing backup",
            "restoring media",
            "restoring messages",
            "التحقق من وجود رسائل جديدة",
            "تحقق من وجود رسائل جديدة",
            "التحقق من وجود مكالمات جديدة",
            "تحقق من وجود مكالمات جديدة",
            "في انتظار الرسائل الجديدة",
            "بانتظار الرسائل الجديدة",
            "البحث عن رسائل جديدة",
            "جاري النسخ الاحتياطي",
            "جار النسخ الاحتياطي",
            "استعادة الرسائل",
            "استعادة الوسائط"
        )

        internal fun isBackgroundSyncNoiseNotification(
            category: String?,
            channelId: String?,
            title: String,
            body: String,
            hasQuickReply: Boolean,
            hasMessagingMessages: Boolean
        ): Boolean {
            if (hasQuickReply || hasMessagingMessages) return false
            if (category == Notification.CATEGORY_SERVICE) return true

            val cleanBody = body
                .trim()
                .trimEnd('.', '…', '!')
                .lowercase()
            if (cleanBody.isBlank()) return false

            if (SYNC_NOISE_BODY_TOKENS.any { token ->
                    cleanBody == token || cleanBody.startsWith(token) || cleanBody.contains(token)
                }
            ) {
                return true
            }

            val cleanCh = channelId.orEmpty().lowercase()
            val cleanTitle = title.trim().lowercase()
            if (cleanCh.contains("critical_app_updates") ||
                cleanCh.contains("background_sync") ||
                cleanCh.contains("service")
            ) {
                return cleanTitle == "whatsapp" || cleanTitle == "whatsapp business" || cleanTitle == "telegram"
            }
            return false
        }
    }
}
