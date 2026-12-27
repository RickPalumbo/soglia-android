# Keep serialization models for Navigation 3 and DataStore/Room converters
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.soglia.app.**$$serializer { *; }
-keepclassmembers class com.soglia.app.** { *** Companion; }
-keepclasseswithmembers class com.soglia.app.** { kotlinx.serialization.KSerializer serializer(...); }
