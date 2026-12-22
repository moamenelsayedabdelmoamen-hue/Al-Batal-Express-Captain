# ProGuard / R8 configuration for El-Batal Express Captain
# Using proguard-android-optimize.txt (R8 Full Mode in AGP 9.1.1).
# Keep rules are intentionally minimal and targeted so R8 can shrink, optimize,
# and obfuscate application code effectively without breaking runtime behavior.

# Preserve source file placeholder and line numbers so Play Console can
# deobfuscate stack traces accurately using mapping.txt.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room persistence & TypeConverters (only the enums serialized into Room/Firestore)
-keepclassmembers enum com.example.data.OrderStatus {
    **[] values();
    ** valueOf(java.lang.String);
}

# osmdroid native/reflection configuration hooks if referenced dynamically
-keepclassmembers class org.osmdroid.tileprovider.modules.MapTileSqlCacheProvider { *; }
-dontwarn org.osmdroid.**
-dontwarn org.apache.commons.lang3.**
-dontwarn javax.annotation.**
