# Preserve line numbers for readable crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Room database, DAO, and entity constructors/fields required by generated SQLite code
-keep class * extends androidx.room.RoomDatabase
-keep class id.sarama.autora.data.WifiMotorDatabase { *; }
-keep class id.sarama.autora.data.WifiMotorDao { *; }
-keep class id.sarama.autora.data.MotorEntity { *; }

# Keep Android entrypoints (Application, Activity, Services, Tile, Widget)
-keep class id.sarama.autora.WifiMotorApp { *; }
-keep class id.sarama.autora.MainActivity { *; }
-keep class id.sarama.autora.service.FloatingControlService { *; }
-keep class id.sarama.autora.service.MotorDiscoveryService { *; }
-keep class id.sarama.autora.service.WarmUpTimerService { *; }
-keep class id.sarama.autora.service.MotorQuickTileService { *; }
-keep class id.sarama.autora.widget.MotorWidgetProvider { *; }
-keep class id.sarama.autora.widget.MotorWidgetActionReceiver { *; }

-keep @androidx.annotation.Keep class * {
    <init>(...);
    *;
}

# Strip debug/verbose logging in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Suppress optional desktop/JVM warnings referenced by OkHttp or Coroutines
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
