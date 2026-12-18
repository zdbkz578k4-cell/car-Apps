-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keep,includedescriptorclasses class com.adab.arabic.data.**$$serializer { *; }
-keepclassmembers class com.adab.arabic.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.adab.arabic.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.adab.arabic.audio.AdabMediaLibraryService { *; }

# ملف التحديث الهوائي يُقرأ بـ kotlinx.serialization
-keep,includedescriptorclasses class com.adab.arabic.update.**$$serializer { *; }
-keepclassmembers class com.adab.arabic.update.** {
    *** Companion;
}
-keepclasseswithmembers class com.adab.arabic.update.** {
    kotlinx.serialization.KSerializer serializer(...);
}
