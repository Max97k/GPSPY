# Retain line numbers and source file names for readable stack traces
-keepattributes SourceFile,LineNumberTable

# Room entities and DAOs
-keep class com.gpsspy.gpstracker.data.database.** { *; }

# Keep BroadcastReceiver and Services referenced by reflection/manifest
-keep class com.gpsspy.gpstracker.service.** { *; }

# Google Play Services / Wearable
-dontwarn com.google.android.gms.**
