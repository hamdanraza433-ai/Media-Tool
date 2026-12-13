# MediaFlow Downloader - R8 rules

# Keep Android application entry points
-keep class com.mediaflow.downloader.MediaFlowApplication
-keep class com.mediaflow.downloader.MainActivity

# Keep Room database entities and DAOs used through reflection/JVM/Java interop
-keep class * extends androidx.room.RoomDatabase
-keep class com.mediaflow.downloader.data.database.**

# Keep Kotlin serialization generated serializers
-keepattributes *Annotation*, InnerClasses, EnclosingMethod
-keepclassmembers class ** extends java.lang.Exception {
    <init>(...);
}

# AndroidX Media3 and FFmpeg native entry points
-keep class androidx.media3.** { *; }
-keep class com.arthenica.** { *; }
