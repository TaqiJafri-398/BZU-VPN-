# Keep WireGuard tunnel library and its JNI entry points intact.
-keep class com.wireguard.** { *; }
-keepclassmembers class com.wireguard.** { *; }

# Keep org.json (bundled in the platform, but referenced by name).
-keep class org.json.** { *; }

# The WireGuard library references JSR-305 annotations (compileOnly upstream);
# they are not needed at runtime, so silence R8's missing-class check.
-dontwarn javax.annotation.**
-dontwarn javax.annotation.meta.**
