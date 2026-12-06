# LiquidSurf ProGuard / R8 rules.

# WebView: keep any @JavascriptInterface-annotated members (reader mode / future bridges).
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep the application's own entry points.
-keep class com.example.liquidsurf.MainActivity { *; }
