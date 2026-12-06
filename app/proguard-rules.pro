# Spotify App Remote nutzt Gson + Reflection auf seine Protokoll-Typen
-keep class com.spotify.protocol.** { *; }
-keep class com.spotify.android.appremote.** { *; }
-dontwarn com.spotify.base.annotations.**
# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class ch.kidsplayer.**$$serializer { *; }
-keepclassmembers class ch.kidsplayer.** { *** Companion; }
