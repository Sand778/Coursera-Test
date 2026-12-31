# kotlinx.serialization genera serializadores que se buscan por nombre
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.rutamall.app.** { *** Companion; }
-keepclasseswithmembers class com.rutamall.app.** { kotlinx.serialization.KSerializer serializer(...); }
-dontwarn org.slf4j.**
