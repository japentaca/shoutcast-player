# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# --- Shoutcast Player: keep rules for when minification is enabled ---
# This file is currently inert (isMinifyEnabled = false in app/build.gradle.kts).
# When minification is turned on, add the consumer rules below.

# Retrofit / Gson: DTOs (StationDto, TagDto, FavoriteStation) use reflection.
# The Retrofit/Gson/Room/Hilt/Media3 libraries ship their own consumer rules,
# which AGP applies automatically once minification is on, so most cases are
# covered. Add custom @Keep or model-specific rules here only as needed.

# Example Hilt rule (Hilt also ships consumer rules, this is a safety net):
#-keep class dagger.hilt.** { *; }
#-keep class * extends dagger.hilt.android.lifecycle.HiltViewModel { *; }
