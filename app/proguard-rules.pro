# ==============================================================================
# ProGuard / R8 Keep Rules for Armax (com.promyth74.armax)
# Official Release v1.0.0 — Made by promyth 74
# ==============================================================================

# Preserve annotations, generics, reflection signatures, and line numbers for diagnostics
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature, Exceptions
-keepattributes SourceFile, LineNumberTable

# Native JNI method names must never be renamed
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Enum reflection values()/valueOf() safety (kotlinx.serialization, Room, DataStore)
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ---- Armax Domain, LAN, Economy, Gameplay & DataStore Models ----
-keep class com.promyth74.armax.core.** { *; }
-keep class com.promyth74.armax.network.** { *; }
-keep class com.promyth74.armax.economy.** { *; }
-keep class com.promyth74.armax.gameplay.** { *; }
-keep class com.promyth74.armax.radar.** { *; }
-keep class com.promyth74.armax.render.** { *; }
-keep class com.promyth74.armax.vision.** { *; }

# Keep kotlinx.serialization companions, serializers & @Serializable data classes
-keepclassmembers class * {
    static kotlinx.serialization.KSerializer serializer(...);
}
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**
-keepclassmembers,allowobfuscation,allowshrinking class * {
    @kotlinx.serialization.Serializable <fields>;
}

# ---- Room Database Entities, DAOs & Generated Implementations ----
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class **_Impl { *; }
-dontwarn androidx.room.**

# ---- AndroidX DataStore Preferences ----
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**

# ---- MediaPipe Tasks Vision & Native JNI Bindings ----
-keep class com.google.mediapipe.** { *; }
-keep interface com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.protobuf.**

# ---- Filament, SceneView & Optional ARCore ----
-keep class com.google.android.filament.** { *; }
-dontwarn com.google.android.filament.**
-keep class io.github.sceneview.** { *; }
-dontwarn io.github.sceneview.**
-keep class com.google.ar.core.** { *; }
-dontwarn com.google.ar.core.**
-keep class com.google.ar.core.annotations.** { *; }

# ---- CameraX ----
-keep class androidx.camera.** { *; }
-keep interface androidx.camera.** { *; }
-dontwarn androidx.camera.**

# ---- ZXing & Optional Barcode Scanner ----
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
-keep class com.journeyapps.barcodescanner.** { *; }
-dontwarn com.journeyapps.barcodescanner.**

# ---- Media3 ExoPlayer & ProcessLifecycleOwner ----
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class androidx.lifecycle.ProcessLifecycleOwner { *; }

# ---- Optional Google Play / JVM Annotations Warnings ----
-dontwarn java.lang.management.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**

# ---- Strip Verbose & Debug Logs in Release Builds for Maximum FPS ----
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
