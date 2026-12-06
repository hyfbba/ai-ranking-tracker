# Keep Room entities / DAOs and serialization models
-keep class com.hyfbba.airanking.data.** { *; }
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes Exceptions
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class **$$serializer { *; }
-keepclassmembers class kotlinx.serialization.json.** { *; }
# WorkManager
-keep class * extends androidx.work.Worker
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context,androidx.work.WorkerParameters);
}
# Backdrop / Kyant
-keep class com.kyant.** { *; }
# Widget
-keep class com.hyfbba.airanking.widget.** { *; }
