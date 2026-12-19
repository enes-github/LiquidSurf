# LiquidSurf ProGuard / R8 rules.

# WebView: keep any @JavascriptInterface-annotated members (reader mode / future bridges).
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep the application's own entry points.
-keep class com.example.liquidsurf.MainActivity { *; }

# The QR scanner (ML Kit) makes these by name. Its own rule keeps the classes but not their constructors, which the
# shrinker then removes: "Scan a QR Code" crashed in release builds only.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }

# WorkManager (the background update check): its generated Room database is built by reflection, so the
# shrinker must keep its constructor, and the constructor of every worker. Without this the app
# crashed at start in release builds (1.5.1).
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { <init>(); }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
