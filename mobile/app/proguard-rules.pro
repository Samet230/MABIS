# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in C:\Users\smt1s\AppData\Local\Android\Sdk/tools/proguard/proguard-android.txt

# WebView @JavascriptInterface metotlarını R8 küçültmesinde koru
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# OpenStreetMap (osmdroid) harita ve tile katmanı sınıflarını koru
-dontwarn org.osmdroid.**
-keep class org.osmdroid.** { *; }
