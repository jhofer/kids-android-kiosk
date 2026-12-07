# Spotify App Remote uses Gson + reflection on its protocol types
-keep class com.spotify.protocol.** { *; }
-keep class com.spotify.android.appremote.** { *; }
-dontwarn com.spotify.base.annotations.**
# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class ch.kidsplayer.**$$serializer { *; }
-keepclassmembers class ch.kidsplayer.** { *** Companion; }
# Spotify App Remote: the optional Jackson mapper is not used (Gson is included)
-dontwarn com.fasterxml.jackson.**
