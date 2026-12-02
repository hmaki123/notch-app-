package com.falcon.notch.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.falcon.notch.FalconNotchApp
import com.falcon.notch.data.AppLanguage
import com.falcon.notch.data.AppThemeMode
import com.falcon.notch.data.NotchSettings
import com.falcon.notch.services.IslandNotificationListener
import com.falcon.notch.services.NotchKeepAliveHelper
import com.falcon.notch.ui.i18n.LocalStrings
import com.falcon.notch.ui.i18n.stringsFor
import com.falcon.notch.ui.screens.DesignCalibrationScreen
import com.falcon.notch.ui.screens.HomeScreen
import com.falcon.notch.ui.screens.ModulesScreen
import com.falcon.notch.ui.screens.XosSetupScreen
import com.falcon.notch.ui.theme.FalconAmbientBackground
import com.falcon.notch.ui.theme.FalconTheme
import com.falcon.notch.ui.theme.LocalFalconPalette
import com.falcon.notch.ui.theme.rememberEditorialBuzz
import com.falcon.notch.util.PermissionUtils

class MainActivity : ComponentActivity() {

    private var onBluetoothResult: ((Boolean) -> Unit)? = null

    private val bluetoothPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onBluetoothResult?.invoke(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FalconNotchAppRoot(
                onRequestBluetoothPermission = { callback ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        onBluetoothResult = callback
                        bluetoothPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    } else {
                        callback(true)
                    }
                }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        NotchKeepAliveHelper.cancelPostBackgroundSanityCheck(this)
    }

    override fun onPause() {
        super.onPause()
        FalconNotchApp.instance.stateEngine.setCalibrationPreview(false)
    }

    override fun onStop() {
        super.onStop()
        val engine = FalconNotchApp.instance.stateEngine
        engine.setCalibrationPreview(false)
        engine.clearAllDemoActivities(collapseIfShowingDemo = true)
        if (!isChangingConfigurations) {
            NotchKeepAliveHelper.schedulePostBackgroundSanityCheck(this)
        }
    }
}

private data class PermissionSnapshot(
    val canDrawOverlays: Boolean,
    val isAccessibilityReady: Boolean,
    val isNotifReady: Boolean,
    val isBatteryIgnored: Boolean,
    val canWriteSettings: Boolean,
    val isBluetoothGranted: Boolean,
    val isUsageAccessGranted: Boolean,
    val isSecureSettingsGranted: Boolean
)

private data class ServiceConnState(
    val overlayConnected: Boolean,
    val notifConnected: Boolean,
    val accessibilityConnected: Boolean
)

@Composable
private fun FalconNotchAppRoot(
    onRequestBluetoothPermission: ((Boolean) -> Unit) -> Unit
) {
    val app = FalconNotchApp.instance
    val settings by app.stateEngine.settings.collectAsState()
    val connStateFlow = remember(app.stateEngine) {
        app.stateEngine.snapshot
            .map {
                ServiceConnState(
                    overlayConnected = it.isOverlayHostConnected,
                    notifConnected = it.isNotificationListenerConnected,
                    accessibilityConnected = it.isAccessibilityConnected
                )
            }
            .distinctUntilChanged()
    }
    val connState by connStateFlow.collectAsState(
        initial = app.stateEngine.snapshot.value.let {
            ServiceConnState(it.isOverlayHostConnected, it.isNotificationListenerConnected, it.isAccessibilityConnected)
        }
    )
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var perms by remember {
        mutableStateOf(
            PermissionSnapshot(
                canDrawOverlays = PermissionUtils.canDrawOverlays(context),
                isAccessibilityReady = PermissionUtils.isAccessibilityEnabled(context),
                isNotifReady = PermissionUtils.isNotificationListenerEnabled(context),
                isBatteryIgnored = PermissionUtils.isIgnoringBatteryOptimizations(context),
                canWriteSettings = PermissionUtils.canWriteSettings(context),
                isBluetoothGranted = PermissionUtils.isBluetoothConnectGranted(context),
                isUsageAccessGranted = PermissionUtils.hasUsageStatsPermission(context),
                isSecureSettingsGranted = PermissionUtils.hasSecureSettingsPermission(context)
            )
        )
    }

    val refreshAllPermissions: (Boolean) -> Unit = remember(context, app, scope) {
        { rebindIfNeeded ->
            scope.launch {
                val fresh = withContext(Dispatchers.IO) {
                    PermissionSnapshot(
                        canDrawOverlays = PermissionUtils.canDrawOverlays(context),
                        isAccessibilityReady = PermissionUtils.isAccessibilityEnabled(context),
                        isNotifReady = PermissionUtils.isNotificationListenerEnabled(context),
                        isBatteryIgnored = PermissionUtils.isIgnoringBatteryOptimizations(context),
                        canWriteSettings = PermissionUtils.canWriteSettings(context),
                        isBluetoothGranted = PermissionUtils.isBluetoothConnectGranted(context),
                        isUsageAccessGranted = PermissionUtils.hasUsageStatsPermission(context),
                        isSecureSettingsGranted = PermissionUtils.hasSecureSettingsPermission(context)
                    )
                }
                val prev = perms
                if (fresh != prev) {
                    perms = fresh
                }
                if (rebindIfNeeded ||
                    prev.canDrawOverlays != fresh.canDrawOverlays ||
                    prev.isAccessibilityReady != fresh.isAccessibilityReady ||
                    prev.isNotifReady != fresh.isNotifReady
                ) {
                    app.stateEngine.notifyOverlayPermissionChanged()
                }
                if (rebindIfNeeded) {
                    NotchKeepAliveHelper.ensureRunningIfEligible(context)
                    if (fresh.isNotifReady && !app.stateEngine.snapshot.value.isNotificationListenerConnected) {
                        runCatching {
                            NotificationListenerService.requestRebind(
                                ComponentName(context, IslandNotificationListener::class.java)
                            )
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                app.stateEngine.onScreenWake(isStillLocked = false)
                refreshAllPermissions(true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val a11yListener = AccessibilityManager.AccessibilityStateChangeListener {
            refreshAllPermissions(true)
        }
        am?.addAccessibilityStateChangeListener(a11yListener)

        val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refreshAllPermissions(true)
            }
        }
        val cr = context.contentResolver
        runCatching {
            cr.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
                false,
                settingsObserver
            )
            cr.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED),
                false,
                settingsObserver
            )
            cr.registerContentObserver(
                Settings.Secure.getUriFor("enabled_notification_listeners"),
                false,
                settingsObserver
            )
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            am?.removeAccessibilityStateChangeListener(a11yListener)
            runCatching { cr.unregisterContentObserver(settingsObserver) }
        }
    }

    // Two-way continuous sync + auto-healing whenever services or permissions change in system or app!
    LaunchedEffect(
        perms.canDrawOverlays,
        perms.isAccessibilityReady,
        perms.isNotifReady,
        connState.overlayConnected,
        connState.notifConnected,
        connState.accessibilityConnected,
        settings.masterEnabled
    ) {
        if (!settings.masterEnabled) {
            NotchKeepAliveHelper.stopAll(context)
            return@LaunchedEffect
        }
        if (perms.isAccessibilityReady && !connState.accessibilityConnected) {
            NotchKeepAliveHelper.ensureServicesHealthyAsync(context)
        }
        if (perms.isNotifReady && !connState.notifConnected) {
            val cn = ComponentName(context, IslandNotificationListener::class.java)
            repeat(5) { attempt ->
                if (app.stateEngine.snapshot.value.isNotificationListenerConnected) return@LaunchedEffect
                if (attempt == 1) {
                    NotchKeepAliveHelper.healNotificationListenerIfStuck(context, forceImmediate = true)
                } else {
                    runCatching { NotificationListenerService.requestRebind(cn) }
                }
                delay(1200L * (attempt + 1))
            }
        } else if (perms.canDrawOverlays && connState.notifConnected && !connState.overlayConnected) {
            app.stateEngine.notifyOverlayPermissionChanged()
        }
    }

    val strings = remember(settings.language) { stringsFor(settings.language) }
    val layoutDir = if (settings.language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val homeListState = rememberLazyListState()
    val modulesListState = rememberLazyListState()
    val designListState = rememberLazyListState()
    val setupListState = rememberLazyListState()

    val onUpdate = remember(app.stateEngine) {
        { transform: (NotchSettings) -> NotchSettings ->
            app.stateEngine.updateSettings(transform)
        }
    }

    FalconTheme(themeMode = settings.themeMode, hapticsEnabled = settings.enableHaptics) {
        CompositionLocalProvider(
            LocalStrings provides strings,
            LocalLayoutDirection provides layoutDir
        ) {
            val p = LocalFalconPalette.current
            val buzz = rememberEditorialBuzz()

            FalconAmbientBackground {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        // Minimal Top Action Bar matching 3-Finger Shot: ONLY Pause + Theme + Language!
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.bg)
                                .statusBarsPadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Single Pause / Resume pill: shows "Pause"/"إيقاف" when active, "Resume"/"تشغيل" in red when paused!
                                val isPaused = !settings.masterEnabled
                                val pauseBg = if (isPaused) p.pausedFillRed else Color.Transparent
                                val pauseStroke = if (isPaused) p.pausedStrokeRed else p.border
                                val pauseText = if (isPaused) p.pausedTextRed else p.textPrimary

                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 82.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(pauseBg)
                                        .border(1.2.dp, pauseStroke, RoundedCornerShape(999.dp))
                                        .clickable {
                                            buzz()
                                            val nextEnabled = !settings.masterEnabled
                                            onUpdate { it.copy(masterEnabled = nextEnabled) }
                                            if (nextEnabled) {
                                                NotchKeepAliveHelper.ensureRunningIfEligible(context)
                                            } else {
                                                NotchKeepAliveHelper.stopAll(context)
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isPaused) strings.resumeBtn else strings.pauseBtn,
                                        color = pauseText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }

                                Spacer(Modifier.weight(1f))

                                // Dark / Light / System 1-tap outlined toggle button (crisp vector icon, zero emojis!)
                                val themeIcon = when (settings.themeMode) {
                                    AppThemeMode.DARK -> Icons.Rounded.DarkMode
                                    AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                }
                                val themeLabel = when (settings.themeMode) {
                                    AppThemeMode.DARK -> strings.themeDark
                                    AppThemeMode.LIGHT -> strings.themeLight
                                    AppThemeMode.SYSTEM -> strings.themeSystem
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.Transparent)
                                        .border(1.2.dp, p.border, RoundedCornerShape(999.dp))
                                        .clickable {
                                            buzz()
                                            val next = when (settings.themeMode) {
                                                AppThemeMode.DARK -> AppThemeMode.LIGHT
                                                AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
                                                AppThemeMode.SYSTEM -> AppThemeMode.DARK
                                            }
                                            onUpdate { it.copy(themeMode = next) }
                                        }
                                        .padding(horizontal = 13.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = themeIcon,
                                            contentDescription = null,
                                            tint = p.textPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = themeLabel,
                                            color = p.textPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Spacer(Modifier.size(8.dp))

                                // Arabic / English 1-tap outlined toggle button (transparent interior)
                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 58.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.Transparent)
                                        .border(1.2.dp, p.border, RoundedCornerShape(999.dp))
                                        .clickable {
                                            buzz()
                                            val next = if (settings.language == AppLanguage.ARABIC) {
                                                AppLanguage.ENGLISH
                                            } else {
                                                AppLanguage.ARABIC
                                            }
                                            onUpdate { it.copy(language = next) }
                                        }
                                        .padding(horizontal = 13.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (settings.language == AppLanguage.ARABIC) "EN" else "عربي",
                                        color = p.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 1.dp, color = p.divider)
                        }
                    },
                    bottomBar = {
                        // Flat pure-black / pure-white bottom bar with crisp outlined active pill
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.navBarBg)
                                .navigationBarsPadding()
                        ) {
                            HorizontalDivider(thickness = 1.dp, color = p.divider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val tabs = listOf(
                                    Triple(0, strings.navHome, Icons.Rounded.Home),
                                    Triple(1, strings.navModules, Icons.Rounded.Tune),
                                    Triple(2, strings.navDesign, Icons.Rounded.Palette),
                                    Triple(3, strings.navSetup, Icons.Rounded.Shield)
                                )
                                tabs.forEach { (idx, label, icon) ->
                                    val selected = selectedTab == idx
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.Transparent)
                                            .then(
                                                if (selected) {
                                                    Modifier.border(1.2.dp, p.border, RoundedCornerShape(14.dp))
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable {
                                                if (selectedTab != idx) {
                                                    buzz()
                                                    selectedTab = idx
                                                }
                                            }
                                            .padding(vertical = 7.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (selected) p.textPrimary else p.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = label,
                                            color = if (selected) p.textPrimary else p.textSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        // Instant 0ms tab switch (zero double-screen composition overhead!) + scoped snapshot collection
                        ActiveTabContent(
                            selectedTab = selectedTab,
                            settings = settings,
                            perms = perms,
                            connState = connState,
                            homeListState = homeListState,
                            modulesListState = modulesListState,
                            designListState = designListState,
                            setupListState = setupListState,
                            onUpdate = onUpdate,
                            onNavigateSetup = { selectedTab = 3 },
                            onRequestBluetoothPermission = {
                                onRequestBluetoothPermission { granted ->
                                    perms = perms.copy(isBluetoothGranted = granted)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveTabContent(
    selectedTab: Int,
    settings: NotchSettings,
    perms: PermissionSnapshot,
    connState: ServiceConnState,
    homeListState: LazyListState,
    modulesListState: LazyListState,
    designListState: LazyListState,
    setupListState: LazyListState,
    onUpdate: ((NotchSettings) -> NotchSettings) -> Unit,
    onNavigateSetup: () -> Unit,
    onRequestBluetoothPermission: () -> Unit
) {
    val app = FalconNotchApp.instance
    when (selectedTab) {
        0 -> {
            val snapshot by app.stateEngine.snapshot.collectAsState()
            HomeScreen(
                listState = homeListState,
                settings = settings,
                snapshot = snapshot,
                canDrawOverlays = perms.canDrawOverlays,
                isAccessibilityReady = perms.isAccessibilityReady,
                isNotifReady = perms.isNotifReady,
                engine = app.stateEngine,
                onUpdateSettings = onUpdate,
                onNavigateSetup = onNavigateSetup
            )
        }

        1 -> ModulesScreen(
            listState = modulesListState,
            settings = settings,
            pocketRepository = app.pocketRepository,
            onUpdateSettings = onUpdate
        )

        2 -> {
            val snapshot by app.stateEngine.snapshot.collectAsState()
            DesignCalibrationScreen(
                listState = designListState,
                settings = settings,
                snapshot = snapshot,
                canDrawOverlays = perms.canDrawOverlays,
                isAccessibilityReady = perms.isAccessibilityReady,
                engine = app.stateEngine,
                onUpdateSettings = onUpdate,
                onResetCalibration = { app.stateEngine.resetCalibration() }
            )
        }

        3 -> XosSetupScreen(
            listState = setupListState,
            canDrawOverlays = perms.canDrawOverlays,
            isOverlayHostConnected = connState.overlayConnected,
            isAccessibilityReady = perms.isAccessibilityReady,
            isAccessibilityConnected = connState.accessibilityConnected,
            isNotifReady = perms.isNotifReady,
            isNotifConnected = connState.notifConnected,
            isBatteryIgnored = perms.isBatteryIgnored,
            canWriteSettings = perms.canWriteSettings,
            isBluetoothGranted = perms.isBluetoothGranted,
            isUsageAccessGranted = perms.isUsageAccessGranted,
            isSecureSettingsGranted = perms.isSecureSettingsGranted,
            onRequestBluetoothPermission = onRequestBluetoothPermission
        )
    }
}
