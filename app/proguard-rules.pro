# ProGuard / R8 rules for Armax (com.promyth74.armax)
-keepattributes *Annotation*, InnerClasses, Signature
-keep class com.promyth74.armax.** { *; }
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
-keep class kotlinx.serialization.** { *; }
