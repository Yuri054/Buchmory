# Keep Room-generated code
-keep class * extends androidx.room.RoomDatabase

# On-device text recognition (ML Kit through Play services): keep it intact and its
# error names readable, so a failure on the phone says what went wrong.
-keep class com.google.mlkit.vision.text.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-keepnames class com.google.mlkit.** { *; }
-keepnames class com.google.android.gms.common.moduleinstall.** { *; }
