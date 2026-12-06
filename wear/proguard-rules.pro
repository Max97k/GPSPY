# Retain line numbers and source file names for readable stack traces
-keepattributes SourceFile,LineNumberTable

# Keep Wear services referenced by manifest
-keep class com.gpsspy.gpstracker.service.** { *; }

# Google Play Services / Wearable
-dontwarn com.google.android.gms.**
