-keep class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

-keep class com.saiesh.tele.domain.model.MediaItem { *; }
-keep class com.saiesh.tele.domain.model.VideoChatItem { *; }

-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
}
