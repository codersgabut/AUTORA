# Preserve line numbers for readable crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Room database, DAO, and entity constructors/fields required by generated SQLite code
-keep class * extends androidx.room.RoomDatabase
-keep class com.sarama.autora.data.WifiMotorDatabase { *; }
-keep class com.sarama.autora.data.WifiMotorDao { *; }
-keep class com.sarama.autora.data.MotorEntity { *; }

# Keep Android entrypoints (Application, Activity, Services, Tile, Widget)
-keep class com.sarama.autora.WifiMotorApp { *; }
-keep class com.sarama.autora.MainActivity { *; }
-keep class com.sarama.autora.service.FloatingControlService { *; }
-keep class com.sarama.autora.service.MotorDiscoveryService { *; }
-keep class com.sarama.autora.service.WarmUpTimerService { *; }
-keep class com.sarama.autora.service.MotorQuickTileService { *; }
-keep class com.sarama.autora.widget.MotorWidgetProvider { *; }
-keep class com.sarama.autora.widget.MotorWidgetActionReceiver { *; }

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
