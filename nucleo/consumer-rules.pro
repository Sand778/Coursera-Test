# kotlinx.serialization genera serializadores que se buscan por nombre
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.rutamall.** { *** Companion; }
-keepclasseswithmembers class com.rutamall.** { kotlinx.serialization.KSerializer serializer(...); }
-dontwarn org.slf4j.**
