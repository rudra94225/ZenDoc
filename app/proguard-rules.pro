# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.zendoc.studio.engine.**$$serializer { *; }
-keepclassmembers class com.zendoc.studio.engine.** {
    *** Companion;
}
-keepclasseswithmembers class com.zendoc.studio.engine.** {
    kotlinx.serialization.KSerializer serializer(...);
}
