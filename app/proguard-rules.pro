# ProGuard rules for Forge Bridge
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.forge.bridge.data.remote.providers.** { *; }
