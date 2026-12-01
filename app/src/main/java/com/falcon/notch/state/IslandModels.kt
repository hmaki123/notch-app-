package com.falcon.notch.state

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.falcon.notch.data.CalibrationPreviewMode

enum class IslandDisplayState {
    HIDDEN,
    COMPACT,
    SPLIT,
    EXPANDED
}

enum class ExpandedPanel {
    ACTIVE_CONTENT,
    NOTIFICATIONS,
    POCKET,
    TIMER_LAUNCHER
}

enum class SystemPopupKind {
    CHARGING,
    LOW_BATTERY,
    BLUETOOTH,
    HEADSET,
    RINGER_MODE,
    VOLUME,
    BRIGHTNESS,
    FLASHLIGHT,
    INFO
}

enum class NavDirection {
    STRAIGHT,
    LEFT,
    RIGHT,
    U_TURN,
    DESTINATION
}

@Immutable
data class ReplyActionData(
    val actionIntent: PendingIntent,
    val remoteInput: RemoteInput,
    val label: String
)

@Immutable
data class NotificationActionData(
    val title: String,
    val actionIntent: PendingIntent
)

@Stable
sealed class IslandActivity {
    abstract val id: String
    abstract val priority: Int
    abstract val isOngoing: Boolean
    abstract val accentColor: Int

    data class ActiveCall(
        override val id: String = "call",
        val notificationKey: String,
        val callerName: String,
        val subtitle: String,
        val isIncoming: Boolean,
        val icon: Bitmap? = null,
        val appIcon: Bitmap? = null,
        val answerIntent: PendingIntent? = null,
        val declineIntent: PendingIntent? = null,
        val contentIntent: PendingIntent? = null,
        val startedAtMs: Long = System.currentTimeMillis(),
        override val accentColor: Int = 0xFF60A5FA.toInt()
    ) : IslandActivity() {
        override val priority: Int = 100
        override val isOngoing: Boolean = true
    }

    data class IncomingNotification(
        override val id: String,
        val notificationKey: String,
        val packageName: String,
        val appName: String,
        val title: String,
        val message: String,
        val icon: Bitmap? = null,
        val appIcon: Bitmap? = null,
        val hasContactAvatar: Boolean = false,
        val contentIntent: PendingIntent? = null,
        val replyAction: ReplyActionData? = null,
        val extraActions: List<NotificationActionData> = emptyList(),
        val timestampMs: Long = System.currentTimeMillis(),
        override val accentColor: Int = 0xFF38BDF8.toInt()
    ) : IslandActivity() {
        override val priority: Int = 80
        override val isOngoing: Boolean = false
    }

    data class SystemPopup(
        override val id: String = "system_popup",
        val kind: SystemPopupKind,
        val title: String,
        val subtitle: String = "",
        val progress: Float? = null,
        override val accentColor: Int = 0xFF38BDF8.toInt()
    ) : IslandActivity() {
        override val priority: Int = 75
        override val isOngoing: Boolean = false
    }

    data class NavigationActivity(
        override val id: String = "maps_nav",
        val notificationKey: String,
        val instruction: String,
        val distanceText: String,
        val etaText: String,
        val direction: NavDirection = NavDirection.STRAIGHT,
        val contentIntent: PendingIntent? = null,
        override val accentColor: Int = 0xFF38BDF8.toInt()
    ) : IslandActivity() {
        override val priority: Int = 62
        override val isOngoing: Boolean = true
    }

    data class MusicSession(
        override val id: String = "music",
        val packageName: String,
        val title: String,
        val artist: String,
        val albumArt: Bitmap? = null,
        val appIcon: Bitmap? = null,
        val isPlaying: Boolean,
        val durationMs: Long = 0L,
        val positionMs: Long = 0L,
        val lastPositionUpdateMs: Long = System.currentTimeMillis(),
        val isDemo: Boolean = false,
        override val accentColor: Int = 0xFF818CF8.toInt()
    ) : IslandActivity() {
        override val priority: Int = 55
        override val isOngoing: Boolean = true
    }

    data class TimerActivity(
        override val id: String = "timer",
        val label: String,
        val totalSeconds: Int,
        val remainingSeconds: Int,
        val isRunning: Boolean,
        val isPomodoro: Boolean = false,
        val endElapsedRealtimeMs: Long = 0L,
        val isDemo: Boolean = false,
        override val accentColor: Int = 0xFFF59E0B.toInt()
    ) : IslandActivity() {
        override val priority: Int = 50
        override val isOngoing: Boolean = true
    }

    data class DownloadActivity(
        override val id: String,
        val notificationKey: String,
        val fileName: String,
        val progress: Int,
        val max: Int,
        val contentIntent: PendingIntent? = null,
        override val accentColor: Int = 0xFF06B6D4.toInt()
    ) : IslandActivity() {
        override val priority: Int = 45
        override val isOngoing: Boolean = true
    }

    data class NetSpeedActivity(
        override val id: String = "net_speed",
        val downloadText: String,
        val uploadText: String,
        override val accentColor: Int = 0xFF38BDF8.toInt()
    ) : IslandActivity() {
        override val priority: Int = 20
        override val isOngoing: Boolean = true
    }
}

@Stable
data class IslandSnapshot(
    val displayState: IslandDisplayState = IslandDisplayState.HIDDEN,
    val primaryActivity: IslandActivity? = null,
    val secondaryActivity: IslandActivity? = null,
    val backgroundMusic: IslandActivity.MusicSession? = null,
    val recentNotifications: List<IslandActivity.IncomingNotification> = emptyList(),
    val expandedPanel: ExpandedPanel = ExpandedPanel.ACTIVE_CONTENT,
    val isGamingModeActive: Boolean = false,
    val isCalibrationPreview: Boolean = false,
    val isPreviewingAmbientDim: Boolean = false,
    val calibrationPreviewMode: CalibrationPreviewMode = CalibrationPreviewMode.PILL_RING,
    /** Fake sample kind shown inside both compact pill & expanded card while in Design Studio preview (0=Music, 1=Alert, 2=Call, 3=Timer, 4=Pocket). */
    val calibrationCardSampleKind: Int = 0,
    val hasUnseenNotifications: Boolean = false,
    val isKeyboardInputActive: Boolean = false,
    val isGestureScrubbing: Boolean = false,
    val isFlashlightOn: Boolean = false,
    val ringerMode: Int = android.media.AudioManager.RINGER_MODE_NORMAL,
    val isAccessibilityConnected: Boolean = false,
    val isNotificationListenerConnected: Boolean = false,
    val isOverlayHostConnected: Boolean = false,
    val isLandscape: Boolean = false,
    val isDeviceLocked: Boolean = false,
    val isScreenInteractive: Boolean = true,
    val suppressOverlayForScreenshot: Boolean = false,
    val cutoutBottomDp: Float = 32f
)
