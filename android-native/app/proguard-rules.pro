# Forma Studio R8 / ProGuard optimization rules
-keep class com.formastudio.poster.MainActivity { *; }
-keep class androidx.core.content.FileProvider { *; }
-keepclassmembers class com.formastudio.poster.model.** { *; }
-keepclassmembers enum com.formastudio.poster.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-dontwarn kotlin.annotations.jvm.**
-dontwarn org.jetbrains.annotations.**
