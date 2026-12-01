package com.falcon.notch.services

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService
import com.falcon.notch.util.PermissionUtils

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            NotchKeepAliveHelper.ensureRunningIfEligible(context)
            if (PermissionUtils.isNotificationListenerEnabled(context)) {
                runCatching {
                    NotificationListenerService.requestRebind(
                        ComponentName(context, IslandNotificationListener::class.java)
                    )
                }
            }
        }
    }
}
