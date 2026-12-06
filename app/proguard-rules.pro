# FishTank R8 / ProGuard keep rules

# Keep Liquid Glass backdrop library (RuntimeShader / AGSL renderers)
-keep class com.kyant.backdrop.** { *; }

# Keep Glance widgets & receivers
-keep class com.example.fishtank.widget.** { *; }
-keep class com.example.fishtank.receiver.** { *; }

# Keep AndroidViewModel constructors used by ViewModelProvider reflection
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Preserve readable stack traces
-keepattributes SourceFile,LineNumberTable
