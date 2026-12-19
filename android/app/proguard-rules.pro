# DigiRoom release (R8) keep rules.
# Most libraries ship consumer rules (Compose, Coil, WorkManager, DataStore,
# ML Kit/GMS, ONNX Runtime); the explicit keeps below cover the parts that
# are reached by reflection / JNI / class-name lookup in THIS app, where a
# rename would break at runtime rather than at build time.

# Crash logs (AppLog) print class names — keep source info readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# WorkManager instantiates workers by stored class name (reflection).
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.digitalroom.app.RecipeWorker { *; }
-keep class com.digitalroom.app.ExpiryWorker { *; }

# ONNX Runtime: JNI entry points + native method registration.
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# PdfBox-Android: loads font/CMap resources by name from assets and uses
# reflection in places; keep the whole port (it is already the size it is,
# and a missing class here only fails when a PDF tool is opened).
-keep class com.tom_roush.** { *; }
-dontwarn com.tom_roush.**
# PdfBox optional desktop deps that are not on Android.
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn org.apache.commons.logging.**
-dontwarn org.bouncycastle.**

# ML Kit subject segmentation (Play services model download + JNI).
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# ZXing is pure Java and R8-safe; no keep needed. org.json is platform.
# No kotlinx.serialization / Gson / Moshi in the app (manual org.json in
# Store.kt), so no serialization keeps are required.
