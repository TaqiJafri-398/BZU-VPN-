# Keep WireGuard tunnel library and its JNI entry points intact.
-keep class com.wireguard.** { *; }
-keepclassmembers class com.wireguard.** { *; }

# Keep org.json (bundled in the platform, but referenced by name).
-keep class org.json.** { *; }
