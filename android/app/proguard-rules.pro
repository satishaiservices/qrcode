# ====================================================================
# Sanket - R8 / ProGuard Release Hardening Rules
# Keep rules scoped for Room, CameraX, bundled ML Kit, and ZXing.
# ====================================================================

# Preserve line numbers & source info for local crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# ====================================================================
# 1. Room Database
# ====================================================================
-keepclassmembers,allowobfuscation class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class in.satishyadav.sanket.data.HistoryEntry { *; }
-keep interface in.satishyadav.sanket.data.HistoryDao { *; }
-dontwarn androidx.room.paging.**

# ====================================================================
# 2. CameraX
# ====================================================================
-keep class androidx.camera.camera2.Camera2Config$DefaultProvider { *; }
-keep class androidx.camera.core.impl.** { *; }
-keepclassmembers class * implements androidx.camera.core.CameraXConfig$Provider {
    public androidx.camera.core.CameraXConfig getCameraXConfig();
}
-dontwarn androidx.camera.**

# ====================================================================
# 3. Bundled ML Kit Barcode Scanning (com.google.mlkit:barcode-scanning)
# ====================================================================
-keep class com.google.mlkit.common.** { *; }
-keep class com.google.mlkit.vision.common.** { *; }
-keep class com.google.mlkit.vision.barcode.** { *; }
-keep class com.google.android.libraries.barhopper.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode_bundled.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keepclassmembers class * extends com.google.mlkit.common.sdkinternal.ModelManager { *; }
-keepnames class * implements com.google.firebase.components.ComponentRegistrar
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_vision_barcode.**
-dontwarn com.google.android.gms.internal.mlkit_vision_barcode_bundled.**
-dontwarn com.google.android.libraries.barhopper.**

# ====================================================================
# 4. ZXing Core (QR & 1D barcode encoding)
# ====================================================================
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# ====================================================================
# 5. AndroidX DataStore & Kotlin Coroutines
# ====================================================================
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn kotlinx.coroutines.**
