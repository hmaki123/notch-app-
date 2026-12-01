# Keep only Android framework entry points instantiated via reflection
-keep class com.falcon.notch.FalconNotchApp { <init>(...); }
-keep class com.falcon.notch.ui.MainActivity { <init>(...); }
-keep class com.falcon.notch.ui.ShareToPocketActivity { <init>(...); }
-keep class com.falcon.notch.services.IslandAccessibilityService { <init>(...); }
-keep class com.falcon.notch.services.IslandNotificationListener { <init>(...); }
-keep class com.falcon.notch.services.BootReceiver { <init>(...); }

# Keep enum names persisted in DataStore Preferences
-keepclassmembers enum com.falcon.notch.data.* {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-dontwarn kotlinx.coroutines.**
