package com.falcon.notch

import android.app.PendingIntent
import com.falcon.notch.data.AlertIconStyle
import com.falcon.notch.data.CalibrationPreviewMode
import com.falcon.notch.data.CameraPosition
import com.falcon.notch.data.DesignThemeSpec
import com.falcon.notch.data.IconFrameStyle
import com.falcon.notch.data.MusicWaveStyle
import com.falcon.notch.data.NotchSettings
import com.falcon.notch.data.SettingsStorage
import com.falcon.notch.data.VisibilityMode
import com.falcon.notch.state.ExpandedPanel
import com.falcon.notch.state.IslandActivity
import com.falcon.notch.state.IslandDisplayState
import com.falcon.notch.state.IslandStateEngine
import com.falcon.notch.state.MediaActionBridge
import com.falcon.notch.state.ReplyActionData
import com.falcon.notch.state.SystemActionBridge
import com.falcon.notch.state.SystemPopupKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IslandStateEngineTest {

    private class FakeSettingsStorage(initial: NotchSettings = NotchSettings()) : SettingsStorage {
        private val flow = MutableStateFlow(initial)
        override val settingsFlow: Flow<NotchSettings> = flow
        override suspend fun update(transform: (NotchSettings) -> NotchSettings) {
            flow.value = transform(flow.value)
        }
    }

    private class RecordingMediaBridge : MediaActionBridge {
        var playPauseCount = 0
        var nextCount = 0
        var prevCount = 0
        var seekCount = 0
        var openCount = 0
        override fun togglePlayPause() { playPauseCount++ }
        override fun skipNext() { nextCount++ }
        override fun skipPrevious() { prevCount++ }
        override fun seekTo(positionMs: Long) { seekCount++ }
        override fun openMediaApp() { openCount++ }
    }

    private class RecordingSystemBridge : SystemActionBridge {
        var screenshotCount = 0
        var clipboardCaptureCount = 0
        override fun toggleFlashlight(): Boolean = true
        override fun takeScreenshot() { screenshotCount++ }
        override fun lockScreen() = Unit
        override fun launchApp(packageName: String) = Unit
        override fun openPendingIntent(pendingIntent: PendingIntent?, fallbackPackage: String?) = Unit
        override fun getCurrentVolumeFraction(): Float = 0.5f
        override fun setVolumeFraction(fraction: Float): Int = (fraction * 100).toInt()
        override fun getCurrentBrightnessFraction(): Float = 0.5f
        override fun setBrightnessFraction(fraction: Float): Int = (fraction * 100).toInt()
        override fun copyTextToClipboard(text: String) = Unit
        override fun requestClipboardCapture(force: Boolean) { clipboardCaptureCount++ }
        override fun triggerHaptic(strong: Boolean) = Unit
        override fun sendQuickReply(replyAction: ReplyActionData, replyText: String): Boolean = true
    }

    @Test
    fun multipleTransientNotificationsDismissIndependently() = runTest {
        var now = 10_000L
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope,
            elapsedRealtimeProvider = { now },
            currentTimeProvider = { now }
        )
        runCurrent()

        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "notif_1",
                notificationKey = "k1",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Ali",
                message = "First"
            ),
            autoDismissMs = 4000L
        )
        advanceTimeBy(1000L)
        now += 1000L

        engine.postActivity(
            IslandActivity.SystemPopup(
                id = "sys_volume",
                kind = SystemPopupKind.VOLUME,
                title = "Volume",
                subtitle = "60%"
            ),
            autoDismissMs = 1500L
        )
        runCurrent()
        assertEquals(IslandDisplayState.SPLIT, engine.snapshot.value.displayState)

        // Volume dismisses at t=2500ms, notif_1 remains until t=4000ms
        advanceTimeBy(1600L)
        now += 1600L
        runCurrent()
        assertEquals("notif_1", engine.snapshot.value.primaryActivity?.id)
        assertNull(engine.snapshot.value.secondaryActivity)

        // notif_1 MUST still auto-dismiss at t=4000ms (previously stuck forever!)
        advanceTimeBy(1600L)
        now += 1600L
        runCurrent()
        assertNull(engine.snapshot.value.primaryActivity)
        assertEquals(IslandDisplayState.HIDDEN, engine.snapshot.value.displayState)
    }

    @Test
    fun visibilityModesBehaveDistinctly() = runTest {
        val storage = FakeSettingsStorage(NotchSettings(visibilityMode = VisibilityMode.ACTIVE_ONLY))
        val engine = IslandStateEngine(
            settingsStorage = storage,
            scope = backgroundScope,
            elapsedRealtimeProvider = { 10_000L },
            currentTimeProvider = { 10_000L }
        )
        runCurrent()

        // In ACTIVE_ONLY mode, passive notifications & charging popups are suppressed
        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "notif_passive",
                notificationKey = "k1",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Test",
                message = "Hello"
            )
        )
        assertNull(engine.snapshot.value.primaryActivity)
        assertEquals(IslandDisplayState.HIDDEN, engine.snapshot.value.displayState)

        // Ongoing activities (e.g., Music) ARE shown in ACTIVE_ONLY mode
        engine.postActivity(
            IslandActivity.MusicSession(
                packageName = "com.spotify.music",
                title = "Track",
                artist = "Artist",
                isPlaying = true
            )
        )
        assertEquals("music", engine.snapshot.value.primaryActivity?.id)
        assertEquals(IslandDisplayState.COMPACT, engine.snapshot.value.displayState)

        // Switch to ALWAYS_ON -> remains COMPACT even when idle
        engine.clearMusicCompletely()
        engine.updateSettings { it.copy(visibilityMode = VisibilityMode.ALWAYS_ON) }
        assertEquals(IslandDisplayState.COMPACT, engine.snapshot.value.displayState)

        // Switch to SMART_AUTO_HIDE -> hides when idle, shows notifications
        engine.updateSettings { it.copy(visibilityMode = VisibilityMode.SMART_AUTO_HIDE) }
        assertEquals(IslandDisplayState.HIDDEN, engine.snapshot.value.displayState)
        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "notif_2",
                notificationKey = "k2",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Test",
                message = "Hello"
            )
        )
        assertEquals("notif_2", engine.snapshot.value.primaryActivity?.id)
    }

    @Test
    fun swapPrimaryAndSecondaryPersistsAcrossTimerTicks() = runTest {
        var now = 10_000L
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope,
            elapsedRealtimeProvider = { now },
            currentTimeProvider = { now }
        )
        runCurrent()

        engine.postActivity(
            IslandActivity.MusicSession(
                packageName = "com.spotify.music",
                title = "Song",
                artist = "Artist",
                isPlaying = true
            )
        )
        engine.startTimer(seconds = 60, label = "Focus")
        runCurrent()
        assertEquals("music", engine.snapshot.value.primaryActivity?.id)
        assertEquals("timer", engine.snapshot.value.secondaryActivity?.id)

        // User taps secondary bubble to swap Timer to primary
        engine.swapPrimaryAndSecondary()
        assertEquals("timer", engine.snapshot.value.primaryActivity?.id)
        assertEquals("music", engine.snapshot.value.secondaryActivity?.id)

        // Advance 2 seconds so Timer ticks and triggers recomputeState()
        now += 2000L
        advanceTimeBy(2100L)
        runCurrent()
        assertEquals("timer", engine.snapshot.value.primaryActivity?.id)
        assertEquals("music", engine.snapshot.value.secondaryActivity?.id)
    }

    @Test
    fun dismissOngoingActivityStaysHiddenUntilChangedOrExpanded() = runTest {
        var now = 10_000L
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(NotchSettings(enableNetSpeed = true)),
            scope = backgroundScope,
            elapsedRealtimeProvider = { now },
            currentTimeProvider = { now }
        )
        runCurrent()

        engine.postActivity(
            IslandActivity.NetSpeedActivity(downloadText = "1.2 MB/s", uploadText = "100 KB/s")
        )
        assertEquals(IslandDisplayState.COMPACT, engine.snapshot.value.displayState)

        // User swipes up to dismiss NetSpeed
        engine.dismissCurrentOrCollapse()
        assertEquals(IslandDisplayState.HIDDEN, engine.snapshot.value.displayState)

        // Next periodic NetSpeed update must NOT pop it back!
        engine.postActivity(
            IslandActivity.NetSpeedActivity(downloadText = "2.5 MB/s", uploadText = "200 KB/s")
        )
        assertEquals(IslandDisplayState.HIDDEN, engine.snapshot.value.displayState)

        // Tapping notch to expand un-suppresses ongoing items
        engine.expand(ExpandedPanel.ACTIVE_CONTENT)
        assertEquals("net_speed", engine.snapshot.value.primaryActivity?.id)
    }

    @Test
    fun demoMusicControlsNeverHijackRealMediaBridge() = runTest {
        val media = RecordingMediaBridge()
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope,
            elapsedRealtimeProvider = { 10_000L },
            currentTimeProvider = { 10_000L }
        )
        engine.mediaBridge = media
        runCurrent()

        engine.triggerDemoMusic()
        assertTrue(engine.isDemoMusicActive())

        engine.skipNextMedia()
        engine.skipPreviousMedia()
        engine.seekMediaTo(30_000L)
        engine.toggleDemoOrRealPlayPause()
        engine.openMediaApp()

        assertEquals(0, media.nextCount)
        assertEquals(0, media.prevCount)
        assertEquals(0, media.seekCount)
        assertEquals(0, media.playPauseCount)
        assertEquals(0, media.openCount)

        // Toggle demo split on and then cleanly off
        engine.triggerDemoSplit()
        assertTrue(engine.isDemoSplitActive())
        engine.triggerDemoSplit()
        assertFalse(engine.isDemoSplitActive())
        assertNull(engine.snapshot.value.primaryActivity)
    }

    @Test
    fun cleanScreenshotSuppressesOverlayBeforeCapturing() = runTest {
        val sys = RecordingSystemBridge()
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope,
            elapsedRealtimeProvider = { 10_000L },
            currentTimeProvider = { 10_000L }
        )
        engine.systemBridge = sys
        runCurrent()

        engine.requestCleanScreenshot()
        advanceTimeBy(50L)
        runCurrent()
        assertTrue(engine.snapshot.value.suppressOverlayForScreenshot)
        assertEquals(0, sys.screenshotCount)

        advanceTimeBy(150L)
        runCurrent()
        assertEquals(1, sys.screenshotCount)

        advanceTimeBy(450L)
        runCurrent()
        assertFalse(engine.snapshot.value.suppressOverlayForScreenshot)
    }

    @Test
    fun volumeAndRingerPopupsWorkIndependentlyOfGesturesToggle() = runTest {
        val storage = FakeSettingsStorage(
            NotchSettings(enableGestures = false, enableVolumePopup = true, enableRingerPopup = true)
        )
        val engine = IslandStateEngine(
            settingsStorage = storage,
            scope = backgroundScope,
            elapsedRealtimeProvider = { 10_000L },
            currentTimeProvider = { 10_000L }
        )
        runCurrent()

        engine.postActivity(
            IslandActivity.SystemPopup(id = "sys_volume", kind = SystemPopupKind.VOLUME, title = "Volume", subtitle = "50%")
        )
        assertNotNull(engine.snapshot.value.primaryActivity)

        engine.updateSettings { it.copy(enableVolumePopup = false) }
        assertNull(engine.snapshot.value.primaryActivity)
    }

    @Test
    fun recentNotificationSurvivesAutoHideDuringMusicAndClearsOnDismiss() = runTest {
        var now = 10_000L
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope,
            elapsedRealtimeProvider = { now },
            currentTimeProvider = { now }
        )
        runCurrent()

        engine.postActivity(
            IslandActivity.MusicSession(
                packageName = "com.awedea.nyx",
                title = "Track",
                artist = "Artist",
                isPlaying = true
            )
        )
        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "notif_wa",
                notificationKey = "wa_key_1",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Ahmed",
                message = "Hey!"
            ),
            autoDismissMs = 3000L
        )
        runCurrent()
        assertEquals("notif_wa", engine.snapshot.value.primaryActivity?.id)
        assertEquals(1, engine.snapshot.value.recentNotifications.size)

        // After 3.2s, compact pill returns to Music, BUT notification remains available in recentNotifications!
        now += 3200L
        advanceTimeBy(3200L)
        runCurrent()
        assertEquals("music", engine.snapshot.value.primaryActivity?.id)
        assertEquals(1, engine.snapshot.value.recentNotifications.size)
        assertEquals("notif_wa", engine.snapshot.value.recentNotifications.first().id)

        // Dismissing it from the notch clears it cleanly
        engine.dismissRecentNotification("notif_wa")
        assertTrue(engine.snapshot.value.recentNotifications.isEmpty())
    }

    @Test
    fun quickTimerLauncherIsDisabledAndIdleExpandCollapsesToHidden() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope,
            elapsedRealtimeProvider = { 10_000L },
            currentTimeProvider = { 10_000L }
        )
        runCurrent()
        assertEquals(IslandDisplayState.HIDDEN, engine.snapshot.value.displayState)

        // Attempting to open TIMER_LAUNCHER falls back to ACTIVE_CONTENT (Quick Timer UI removed)
        engine.expand(ExpandedPanel.TIMER_LAUNCHER)
        assertEquals(IslandDisplayState.EXPANDED, engine.snapshot.value.displayState)
        assertEquals(ExpandedPanel.ACTIVE_CONTENT, engine.snapshot.value.expandedPanel)

        engine.switchExpandedPanel(ExpandedPanel.TIMER_LAUNCHER)
        assertEquals(ExpandedPanel.ACTIVE_CONTENT, engine.snapshot.value.expandedPanel)

        // Collapsing with no notifications/activities returns straight to HIDDEN (never pops compact pill)
        engine.collapse()
        assertEquals(IslandDisplayState.HIDDEN, engine.snapshot.value.displayState)
        assertNull(engine.snapshot.value.primaryActivity)
    }

    @Test
    fun bankGuardAccessibilityListPreservesSiblingServices() {
        val sibling = "com.fasha.threefingershot/.ThreeFingerAccessibilityService"
        val falconFull = "com.falcon.notch/com.falcon.notch.services.IslandAccessibilityService"
        val falconShort = "com.falcon.notch/.services.IslandAccessibilityService"

        // Removing Falcon when pausing for InstaPay must NOT touch 3-Finger Shot
        val removed = com.falcon.notch.services.BankGuard.computeUpdatedAccessibilityServicesList(
            currentList = "$sibling:$falconShort",
            fullComponent = falconFull,
            shortComponent = falconShort,
            enabled = false
        )
        assertEquals(sibling, removed)

        // Restoring Falcon after InstaPay closes must append cleanly while keeping sibling intact
        val restored = com.falcon.notch.services.BankGuard.computeUpdatedAccessibilityServicesList(
            currentList = sibling,
            fullComponent = falconFull,
            shortComponent = falconShort,
            enabled = true
        )
        assertEquals("$sibling:$falconFull", restored)

        // No duplicates if already present
        val idempotent = com.falcon.notch.services.BankGuard.computeUpdatedAccessibilityServicesList(
            currentList = restored,
            fullComponent = falconFull,
            shortComponent = falconShort,
            enabled = true
        )
        assertEquals(restored, idempotent)
    }

    @Test
    fun touchSafeDefaultsAndBackgroundKeepAliveContractsHold() {
        // Camera touch zone stays enabled by default (tightly centered over the punch-hole lens) for instant 1st-tap open
        val defaults = NotchSettings()
        assertTrue(defaults.invisibleCameraTouchZone)
        assertEquals(CameraPosition.CENTER, defaults.cameraPosition)

        val manifest = java.io.File("src/main/AndroidManifest.xml").readText()
        assertTrue("NotchKeepAliveService must be registered in manifest", manifest.contains("NotchKeepAliveService"))
        assertTrue("NotchKeepAliveJobService must be registered in manifest", manifest.contains("NotchKeepAliveJobService"))
        assertTrue("FOREGROUND_SERVICE_SPECIAL_USE permission must be declared", manifest.contains("FOREGROUND_SERVICE_SPECIAL_USE"))
        assertFalse("Services must not use exported=false on BIND_* services", manifest.contains("IslandNotificationListener\"\n            android:exported=\"false\""))
    }

    @Test
    fun calibrationPreviewStaysActiveAcrossModeSwitchesAndResetRestoresDefaults() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope,
            elapsedRealtimeProvider = { 10_000L },
            currentTimeProvider = { 10_000L }
        )
        runCurrent()

        engine.setCalibrationPreview(true, com.falcon.notch.data.CalibrationPreviewMode.NOTIFICATION_PILL)
        assertEquals(IslandDisplayState.COMPACT, engine.snapshot.value.displayState)
        assertEquals(
            com.falcon.notch.data.CalibrationPreviewMode.NOTIFICATION_PILL,
            engine.snapshot.value.calibrationPreviewMode
        )

        // Collapsing expanded preview while isCalibrationPreview remains true brings back COMPACT pill
        engine.triggerDemoMusic()
        engine.expand(ExpandedPanel.ACTIVE_CONTENT)
        assertEquals(IslandDisplayState.EXPANDED, engine.snapshot.value.displayState)
        engine.collapse()
        assertEquals(IslandDisplayState.COMPACT, engine.snapshot.value.displayState)
        assertTrue(engine.snapshot.value.isCalibrationPreview)

        // Updating animation speed / haptics and calling resetCalibration restores all defaults
        engine.updateSettings {
            it.copy(
                animationSpeedPreset = com.falcon.notch.data.AnimationSpeedPreset.SMOOTH,
                enableHaptics = false
            )
        }
        runCurrent()
        engine.resetCalibration()
        runCurrent()

        val reset = engine.settings.value
        assertEquals(com.falcon.notch.data.AnimationSpeedPreset.BULLET, reset.animationSpeedPreset)
        assertEquals(0.65f, reset.glassOpacity, 0.001f)
        assertEquals(0xFF151B28L, reset.customNotchColor)
        assertEquals(com.falcon.notch.data.ExpandedCardStyle.LIQUID_GLASS, reset.expandedCardStyle)
        assertTrue(reset.enableHaptics)
    }

    @Test
    fun multiMessageInboxRetainsUpTo15AndRecoversCleanlyWhenEmptied() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope,
            elapsedRealtimeProvider = { 10_000L },
            currentTimeProvider = { 10_000L }
        )
        runCurrent()

        repeat(12) { idx ->
            engine.postActivity(
                IslandActivity.IncomingNotification(
                    id = "notif_$idx",
                    notificationKey = "key_$idx",
                    packageName = "com.whatsapp",
                    appName = "WhatsApp",
                    title = "User $idx",
                    message = "Message $idx"
                )
            )
        }
        runCurrent()
        assertEquals(12, engine.snapshot.value.recentNotifications.size)

        engine.expand(ExpandedPanel.NOTIFICATIONS)
        assertEquals(IslandDisplayState.EXPANDED, engine.snapshot.value.displayState)
        assertEquals(ExpandedPanel.NOTIFICATIONS, engine.snapshot.value.expandedPanel)

        engine.clearAllRecentNotifications()
        runCurrent()
        assertTrue(engine.snapshot.value.recentNotifications.isEmpty())
        assertEquals(ExpandedPanel.ACTIVE_CONTENT, engine.snapshot.value.expandedPanel)
    }

    @Test
    fun ringerModeTracksNormalVibrateAndSilentCleanly() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope
        )
        runCurrent()

        assertEquals(android.media.AudioManager.RINGER_MODE_NORMAL, engine.snapshot.value.ringerMode)
        engine.setRingerMode(android.media.AudioManager.RINGER_MODE_VIBRATE)
        assertEquals(android.media.AudioManager.RINGER_MODE_VIBRATE, engine.snapshot.value.ringerMode)
        engine.setRingerMode(android.media.AudioManager.RINGER_MODE_SILENT)
        assertEquals(android.media.AudioManager.RINGER_MODE_SILENT, engine.snapshot.value.ringerMode)
        engine.setRingerMode(android.media.AudioManager.RINGER_MODE_NORMAL)
        assertEquals(android.media.AudioManager.RINGER_MODE_NORMAL, engine.snapshot.value.ringerMode)
    }

    @Test
    fun consecutiveMessagesFromSameSenderMergeIntoSingleCardThread() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope
        )
        runCurrent()

        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "notif_key_1",
                notificationKey = "key_1",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Ahmed",
                message = "ازيك يا صاحبي"
            )
        )
        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "notif_key_2",
                notificationKey = "key_2",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Ahmed",
                message = "فينك دلوقتي؟"
            )
        )
        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "notif_key_3",
                notificationKey = "key_3",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Ahmed",
                message = "فينك دلوقتي؟\nمستنيك تحت"
            )
        )
        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "notif_other",
                notificationKey = "key_other",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Omar",
                message = "وصلت؟"
            )
        )
        runCurrent()

        val recent = engine.snapshot.value.recentNotifications
        assertEquals(2, recent.size)
        assertEquals("Omar", recent[0].title)
        assertEquals("Ahmed", recent[1].title)
        assertEquals("ازيك يا صاحبي\nفينك دلوقتي؟\nمستنيك تحت", recent[1].message)
    }

    @Test
    fun saveApplyAndDeleteDesignThemePreservesSavedThemesOnCalibrationReset() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope
        )
        runCurrent()

        engine.updateSettings {
            it.copy(
                customRimColor = 0xFF38BDF8L,
                musicWaveStyle = MusicWaveStyle.FLUID_WAVE,
                alertIconStyle = AlertIconStyle.SPARK_BOLT,
                notifIconFrameStyle = IconFrameStyle.FRAMELESS,
                musicContentOffsetX = 6f,
                notifContentScale = 1.25f
            )
        }
        runCurrent()

        val saved = engine.saveCurrentTheme("My Neon Setup")
        runCurrent()

        val parsed = DesignThemeSpec.parseThemeListJson(engine.settings.value.savedThemesJson)
        assertEquals(1, parsed.size)
        assertEquals("My Neon Setup", parsed[0].nameEn)
        assertEquals(0xFF38BDF8L, parsed[0].customRimColor)
        assertEquals(MusicWaveStyle.FLUID_WAVE, parsed[0].musicWaveStyle)
        assertEquals(AlertIconStyle.SPARK_BOLT, parsed[0].alertIconStyle)
        assertEquals(IconFrameStyle.FRAMELESS, parsed[0].notifIconFrameStyle)
        assertEquals(6f, parsed[0].musicContentOffsetX, 0.01f)
        assertEquals(1.25f, parsed[0].notifContentScale, 0.01f)

        // Reset calibration resets styling back to defaults but preserves savedThemesJson
        engine.resetCalibration()
        runCurrent()
        assertEquals(0L, engine.settings.value.customRimColor)
        assertEquals(MusicWaveStyle.CLASSIC_BARS, engine.settings.value.musicWaveStyle)
        assertEquals(1.0f, engine.settings.value.notifContentScale, 0.01f)
        assertEquals(1, DesignThemeSpec.parseThemeListJson(engine.settings.value.savedThemesJson).size)

        // Re-apply saved theme restores custom styles & transforms
        engine.applyDesignTheme(parsed[0])
        runCurrent()
        assertEquals(0xFF38BDF8L, engine.settings.value.customRimColor)
        assertEquals(MusicWaveStyle.FLUID_WAVE, engine.settings.value.musicWaveStyle)
        assertEquals(IconFrameStyle.FRAMELESS, engine.settings.value.notifIconFrameStyle)

        // Delete removes it cleanly
        engine.deleteSavedTheme(saved.id)
        runCurrent()
        assertTrue(DesignThemeSpec.parseThemeListJson(engine.settings.value.savedThemesJson).isEmpty())
    }

    @Test
    fun calibrationPreviewTracksModeAndSampleKindWithoutTouchingRealActivities() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope
        )
        runCurrent()

        engine.setCalibrationPreview(
            enabled = true,
            mode = CalibrationPreviewMode.MUSIC_PILL,
            cardSampleKind = 2
        )
        runCurrent()

        val snap = engine.snapshot.value
        assertTrue(snap.isCalibrationPreview)
        assertEquals(CalibrationPreviewMode.MUSIC_PILL, snap.calibrationPreviewMode)
        assertEquals(2, snap.calibrationCardSampleKind)
        assertNull(snap.primaryActivity)
        assertTrue(snap.recentNotifications.isEmpty())
    }

    @Test
    fun stalledUploadAt99AutoClearsAndCollapsesExpandedCardCleanly() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope
        )
        runCurrent()

        engine.postActivity(
            IslandActivity.DownloadActivity(
                id = "dl_wa_video",
                notificationKey = "k_wa_video",
                fileName = "WhatsApp Video",
                progress = 99,
                max = 100
            )
        )
        engine.expand()
        runCurrent()
        assertEquals(IslandDisplayState.EXPANDED, engine.snapshot.value.displayState)
        assertEquals("dl_wa_video", engine.snapshot.value.primaryActivity?.id)

        // Advance past the 7.5s 98-99% stall watchdog
        advanceTimeBy(7600L)
        runCurrent()

        assertFalse(engine.hasActivity("dl_wa_video"))
        assertNull(engine.snapshot.value.primaryActivity)
        assertEquals(IslandDisplayState.HIDDEN, engine.snapshot.value.displayState)
    }

    @Test
    fun expandedCardAutoClosesAfterAutoHideSecondsAndPausesWhileInteracting() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(NotchSettings(autoHideSeconds = 4)),
            scope = backgroundScope
        )
        runCurrent()

        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "n_1",
                notificationKey = "k_1",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "7amd",
                message = "Hello"
            )
        )
        engine.expand()
        runCurrent()
        assertEquals(IslandDisplayState.EXPANDED, engine.snapshot.value.displayState)

        // While typing / keyboard active, expanded card stays open past autoHideSeconds
        engine.setKeyboardInputActive(true)
        advanceTimeBy(5000L)
        runCurrent()
        assertEquals(IslandDisplayState.EXPANDED, engine.snapshot.value.displayState)

        // After keyboard closes, wait less than autoHideSeconds -> still open
        engine.setKeyboardInputActive(false)
        advanceTimeBy(3000L)
        runCurrent()
        assertEquals(IslandDisplayState.EXPANDED, engine.snapshot.value.displayState)

        // Touch interaction resets timer -> waits full 4s after interaction ends
        engine.noteExpandedCardInteraction()
        advanceTimeBy(3000L)
        runCurrent()
        assertEquals(IslandDisplayState.EXPANDED, engine.snapshot.value.displayState)

        // Past idle autoHideSeconds -> card collapses automatically!
        advanceTimeBy(1200L)
        runCurrent()
        assertFalse(engine.snapshot.value.displayState == IslandDisplayState.EXPANDED)
    }

    @Test
    fun quickReplyEchoMatchesSentMessageAndExpiresCleanly() = runTest {
        var now = 50_000L
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope,
            currentTimeProvider = { now }
        )
        runCurrent()

        engine.recordQuickReplySent("k_wa", "com.whatsapp.w4b", "ايوه كان فاهم")
        assertTrue(
            engine.isQuickReplyEcho(
                notificationKey = "k_wa",
                packageName = "com.whatsapp.w4b",
                body = "7amd: اهلا\nايوه كان فاهم",
                lastMessageText = "ايوه كان فاهم"
            )
        )
        assertFalse(
            engine.isQuickReplyEcho(
                notificationKey = "k_wa",
                packageName = "com.whatsapp.w4b",
                body = "تمام اشوفك بكره",
                lastMessageText = "تمام اشوفك بكره"
            )
        )
    }

    @Test
    fun unseenNotificationsActivateBellPendantAndClearWhenViewingNotifications() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope
        )
        runCurrent()

        assertFalse(engine.settings.value.enableChargingPopup)
        assertFalse(engine.snapshot.value.hasUnseenNotifications)

        // Notification arrives while screen is off/locked
        engine.onScreenOff()
        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "n_unseen",
                notificationKey = "k_unseen",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Mona",
                message = "وصلت البيت؟"
            )
        )
        runCurrent()
        assertTrue(engine.snapshot.value.hasUnseenNotifications)

        // User wakes/unlocks phone -> unseen pendant flag stays active!
        engine.onScreenWake(isStillLocked = false)
        advanceTimeBy(6000L)
        runCurrent()
        assertTrue(engine.snapshot.value.hasUnseenNotifications)
        assertEquals(1, engine.snapshot.value.recentNotifications.size)

        // User taps the hanging bell -> expands NOTIFICATIONS and marks seen!
        engine.expand(ExpandedPanel.NOTIFICATIONS)
        runCurrent()
        assertEquals(IslandDisplayState.EXPANDED, engine.snapshot.value.displayState)
        assertEquals(ExpandedPanel.NOTIFICATIONS, engine.snapshot.value.expandedPanel)
        assertFalse(engine.snapshot.value.hasUnseenNotifications)
    }

    @Test
    fun swipingUpCompactNotificationRetractsToCameraAndKeepsBellPendant() = runTest {
        val engine = IslandStateEngine(
            settingsStorage = FakeSettingsStorage(),
            scope = backgroundScope
        )
        runCurrent()

        engine.postActivity(
            IslandActivity.IncomingNotification(
                id = "n_swipe_tuck",
                notificationKey = "k_swipe_tuck",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Karim",
                message = "وصلت؟"
            )
        )
        runCurrent()
        assertEquals(IslandDisplayState.COMPACT, engine.snapshot.value.displayState)
        assertTrue(engine.snapshot.value.hasUnseenNotifications)

        // Swiping up the compact pill closes it toward the camera while keeping the alert waiting under the bell pendant
        engine.dismissCurrentOrCollapse()
        runCurrent()

        assertEquals(IslandDisplayState.HIDDEN, engine.snapshot.value.displayState)
        assertEquals(null, engine.snapshot.value.primaryActivity)
        assertTrue(engine.snapshot.value.hasUnseenNotifications)
        assertEquals(1, engine.snapshot.value.recentNotifications.size)
    }
}
