package com.falcon.notch.util

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.palette.graphics.Palette
import com.falcon.notch.services.IslandAccessibilityService
import com.falcon.notch.services.IslandNotificationListener
import kotlin.math.roundToInt

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Bitmap?
)

object PermissionUtils {

    @Volatile
    private var cachedApps: List<InstalledAppInfo>? = null

    @Volatile
    private var cachedAppsTimestampMs: Long = 0L

    fun isTranssionXosDevice(): Boolean {
        val m = Build.MANUFACTURER.orEmpty().lowercase()
        val b = Build.BRAND.orEmpty().lowercase()
        return m.contains("infinix") || m.contains("tecno") || m.contains("itel") || m.contains("transsion") ||
            b.contains("infinix") || b.contains("tecno") || b.contains("itel")
    }

    fun isAccessibilityBound(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        val expectedId = "${context.packageName}/${IslandAccessibilityService::class.java.name}"
        val shortId = "${context.packageName}/.services.IslandAccessibilityService"
        return enabled.any { info ->
            info.id.equals(expectedId, ignoreCase = true) ||
                info.id.equals(shortId, ignoreCase = true) ||
                info.resolveInfo?.serviceInfo?.name == IslandAccessibilityService::class.java.name
        }
    }

    fun isAccessibilityListedInSettings(context: Context): Boolean {
        return runCatching {
            val accEnabled = Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0
            ) != 0
            if (!accEnabled) return@runCatching false
            val cn = ComponentName(context, IslandAccessibilityService::class.java)
            val full = cn.flattenToString()
            val short = cn.flattenToShortString()
            val flat = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            flat.split(':').any { token ->
                token.equals(full, ignoreCase = true) || token.equals(short, ignoreCase = true)
            }
        }.getOrDefault(false)
    }

    fun isAccessibilityEnabled(context: Context): Boolean =
        isAccessibilityBound(context) || isAccessibilityListedInSettings(context)

    internal fun computeUpdatedAccessibilityServicesList(
        currentList: String,
        fullComponent: String,
        shortComponent: String,
        enabled: Boolean
    ): String {
        val parts = currentList.split(':').filter { it.isNotBlank() }.toMutableList()
        val has = parts.any { it.equals(fullComponent, true) || it.equals(shortComponent, true) }
        if (enabled && !has) {
            parts.add(fullComponent)
        } else if (!enabled && has) {
            parts.removeAll { it.equals(fullComponent, true) || it.equals(shortComponent, true) }
        }
        return parts.joinToString(":")
    }

    fun setAccessibilityServiceEnabled(context: Context, enabled: Boolean): Boolean {
        if (!hasSecureSettingsPermission(context)) return false
        return runCatching {
            val cn = ComponentName(context, IslandAccessibilityService::class.java)
            val full = cn.flattenToString()
            val short = cn.flattenToShortString()
            val cr = context.contentResolver
            val current = Settings.Secure.getString(
                cr,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            val updated = computeUpdatedAccessibilityServicesList(current, full, short, enabled)
            if (updated != current) {
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated)
            }
            if (enabled) {
                Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            }
            true
        }.getOrDefault(false)
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        if (enabledPackages.contains(context.packageName)) return true
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val expectedFull = ComponentName(context, IslandNotificationListener::class.java).flattenToString()
        val expectedShort = ComponentName(context, IslandNotificationListener::class.java).flattenToShortString()
        return flat.split(':').any { token ->
            token.equals(expectedFull, ignoreCase = true) ||
                token.equals(expectedShort, ignoreCase = true)
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    fun hasSecureSettingsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            "android.permission.WRITE_SECURE_SETTINGS"
        ) == PackageManager.PERMISSION_GRANTED

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_USAGE_ACCESS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun canWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun isBluetoothConnectGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getDeviceMaxBrightness(context: Context): Int {
        val sysRes = Resources.getSystem()
        val resId = sysRes.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
        val fromRes = if (resId != 0) runCatching { sysRes.getInteger(resId) }.getOrNull() else null
        val currentRaw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128)

        val inferredFromCurrent = when {
            currentRaw > 2047 -> 4095
            currentRaw > 1023 -> 2047
            currentRaw > 255 -> 1023
            else -> 255
        }
        return maxOf(fromRes ?: 255, inferredFromCurrent).coerceAtLeast(255)
    }

    fun getAppLabel(context: Context, packageName: String): String {
        if (packageName.isBlank()) return ""
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }

    fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    fun openWriteSettings(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openXosAutoStartOrSettings(context: Context) {
        val candidates = listOf(
            ComponentName("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"),
            ComponentName("com.transsion.phonemanager", "com.cyin.himgr.autostart.AutoStartActivity"),
            ComponentName("com.transsion.phonemaster", "com.transsion.phonemaster.MainActivity")
        )
        for (cn in candidates) {
            val intent = Intent().apply {
                component = cn
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        openAppDetailsSettings(context)
    }

    fun openXosBannerNotificationSettings(context: Context) {
        val intents = listOf(
            Intent("com.transsion.settings.notification.FLOAT").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent().apply {
                component = ComponentName(
                    "com.android.settings",
                    "com.transsion.settings.notification.BannerNotificationSettings"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent("com.transsion.settings.notification.CENTER").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in intents) {
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    fun openXosDynamicBarSettings(context: Context) {
        val intents = listOf(
            Intent().apply {
                component = ComponentName(
                    "com.transsion.atomiccore",
                    "com.transsion.atomiccore.settings.impl.activity.AtomicSettingsActivity"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent("com.transsion.settings.FEATURE_ZONE").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent().apply {
                component = ComponentName(
                    "com.android.settings",
                    "com.android.settings.Settings\$FeatureZoneActivity"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in intents) {
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    fun loadInstalledLauncherApps(context: Context, forceRefresh: Boolean = false): List<InstalledAppInfo> {
        val now = System.currentTimeMillis()
        val cached = cachedApps
        if (!forceRefresh && cached != null && (now - cachedAppsTimestampMs) < 120_000L) {
            return cached
        }
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = runCatching {
            pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        }.getOrDefault(emptyList())

        val seen = hashSetOf<String>()
        val result = resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching { drawableToBitmap(info.loadIcon(pm), 72) }.getOrNull()
            InstalledAppInfo(pkg, label, icon)
        }.sortedBy { it.label.lowercase() }

        cachedApps = result
        cachedAppsTimestampMs = now
        return result
    }

    fun clearInstalledAppsCache() {
        cachedApps = null
        cachedAppsTimestampMs = 0L
    }

    fun scaleBitmapPreservingAspect(bmp: Bitmap?, maxSizePx: Int = 144): Bitmap? {
        if (bmp == null || bmp.isRecycled) return null
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return null
        if (w <= maxSizePx && h <= maxSizePx) return bmp
        val ratio = minOf(maxSizePx.toFloat() / w.toFloat(), maxSizePx.toFloat() / h.toFloat())
        val targetW = (w * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (h * ratio).roundToInt().coerceAtLeast(1)
        return runCatching { Bitmap.createScaledBitmap(bmp, targetW, targetH, true) }.getOrDefault(bmp)
    }

    fun drawableToBitmap(drawable: Drawable?, maxSizePx: Int = 96): Bitmap? {
        if (drawable == null) return null
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return scaleBitmapPreservingAspect(drawable.bitmap, maxSizePx)
        }
        val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxSizePx
        val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxSizePx
        val ratio = minOf(1f, minOf(maxSizePx.toFloat() / intrinsicW, maxSizePx.toFloat() / intrinsicH))
        val w = (intrinsicW * ratio).roundToInt().coerceAtLeast(1)
        val h = (intrinsicH * ratio).roundToInt().coerceAtLeast(1)
        return runCatching {
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }

    fun extractAccentColor(bitmap: Bitmap?, fallback: Int = 0xFF38BDF8.toInt()): Int {
        if (bitmap == null || bitmap.isRecycled) return fallback
        val small = scaleBitmapPreservingAspect(bitmap, 72) ?: return fallback
        return runCatching {
            val palette = Palette.from(small).generate()
            palette.getVibrantColor(
                palette.getLightVibrantColor(
                    palette.getDominantColor(fallback)
                )
            )
        }.getOrDefault(fallback)
    }
}
