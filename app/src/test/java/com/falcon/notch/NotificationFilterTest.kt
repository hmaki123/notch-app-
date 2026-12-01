package com.falcon.notch

import android.app.Notification
import com.falcon.notch.services.IslandNotificationListener
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterTest {

    @Test
    fun blocksWhatsAppBackgroundCheckingStatuses() {
        assertTrue(
            IslandNotificationListener.isBackgroundSyncNoiseNotification(
                category = null,
                channelId = "other_notifications",
                title = "WhatsApp",
                body = "Checking for new calls",
                hasQuickReply = false,
                hasMessagingMessages = false
            )
        )
        assertTrue(
            IslandNotificationListener.isBackgroundSyncNoiseNotification(
                category = null,
                channelId = null,
                title = "WhatsApp Business",
                body = "Checking for new messages...",
                hasQuickReply = false,
                hasMessagingMessages = false
            )
        )
        assertTrue(
            IslandNotificationListener.isBackgroundSyncNoiseNotification(
                category = null,
                channelId = null,
                title = "WhatsApp",
                body = "جاري التحقق من وجود رسائل جديدة",
                hasQuickReply = false,
                hasMessagingMessages = false
            )
        )
        assertTrue(
            IslandNotificationListener.isBackgroundSyncNoiseNotification(
                category = Notification.CATEGORY_SERVICE,
                channelId = "sync",
                title = "Telegram",
                body = "Updating notifications",
                hasQuickReply = false,
                hasMessagingMessages = false
            )
        )
    }

    @Test
    fun allowsRealMessagesAndQuickRepliesThrough() {
        assertFalse(
            IslandNotificationListener.isBackgroundSyncNoiseNotification(
                category = Notification.CATEGORY_MESSAGE,
                channelId = "messages",
                title = "baba",
                body = "Checking for new messages when you arrive?",
                hasQuickReply = true,
                hasMessagingMessages = true
            )
        )
        assertFalse(
            IslandNotificationListener.isBackgroundSyncNoiseNotification(
                category = Notification.CATEGORY_MESSAGE,
                channelId = "messages",
                title = "Ahmed",
                body = "السلام عليكم، عامل إيه؟",
                hasQuickReply = false,
                hasMessagingMessages = true
            )
        )
    }
}
