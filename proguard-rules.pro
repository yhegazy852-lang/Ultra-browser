# Ultra Browser R8 rules

# WebView JS bridges / clients
-keepattributes JavascriptInterface
-keepclassmembers class * extends android.webkit.WebChromeClient { public *; }
-keepclassmembers class * extends android.webkit.WebViewClient { public *; }
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.agon.app.data.**$$serializer { *; }
-keepclassmembers class com.agon.app.data.** { *** Companion; }
-keepclasseswithmembers class com.agon.app.data.** { kotlinx.serialization.KSerializer serializer(...); }

# OkHttp / Conscrypt optional providers
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn okhttp3.internal.platform.**

# ZXing
-dontwarn com.google.zxing.**
