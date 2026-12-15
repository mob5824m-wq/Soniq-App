# R8 / resource-shrinker rules for Soniq Music (:app).

# Entry points referenced by name from AndroidManifest.xml.
-keep class com.soniq.app.SoniqMusicApp { *; }
-keep class com.soniq.app.MainActivity { *; }
-keep class com.soniq.app.auto.AppMediaBrowserService { *; }
-keep class com.soniq.app.widget.YTMusicWidgetProvider { *; }
-keep class com.soniq.app.widget.YTMusicCompactWidgetProvider { *; }

# Keep readable class names for crash logs while allowing shrinking.
-keepnames class com.soniq.base.** { *; }
-keepnames class com.soniq.app.** { *; }

# Enum valueOf()/values() and Parcelable CREATOR are looked up reflectively.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
