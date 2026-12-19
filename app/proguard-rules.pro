# Add project specific ProGuard rules here.
# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.senabar.pos.**$$serializer { *; }
-keepclassmembers class com.senabar.pos.** {
    *** Companion;
}
-keepclasseswithmembers class com.senabar.pos.** {
    kotlinx.serialization.KSerializer serializer(...);
}
