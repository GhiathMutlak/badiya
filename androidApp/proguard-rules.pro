# MapLibre
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class **$$serializer { *; }
-keep,includedescriptorclasses class com.perfecta.badiya.**$$serializer { *; }
-keepclassmembers class com.perfecta.badiya.** { *** Companion; }
# Ktor / OkHttp
-dontwarn org.slf4j.**
-dontwarn io.ktor.**
