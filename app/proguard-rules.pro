# Keep DynamicIslandOS entry points, services, models, and crash handler intact under R8
-keep class com.islandos.app.DynamicIslandApp { *; }
-keep class com.islandos.app.ui.MainActivity { *; }
-keep class com.islandos.app.service.** { *; }
-keep class com.islandos.app.model.** { *; }
-keep class com.islandos.app.data.** { *; }
-keep class com.islandos.app.bridge.** { *; }
-keep class com.islandos.app.extras.** { *; }
-keep class com.islandos.app.intelligence.** { *; }

# Keep DataStore Preferences & Protobuf reflection helpers
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Preserve line numbers for readable stack traces in Last Crash Log
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
