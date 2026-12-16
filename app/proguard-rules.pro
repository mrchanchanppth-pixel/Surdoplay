# Surdoplay ProGuard / R8 Rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Keep JNI native bridge methods
-keepclasseswithmembernames class com.surdoplay.app.audio.OboeAudioEngineBridge {
    native <methods>;
}

# Keep Kotlinx Serialization generated classes
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.surdoplay.app.data.model.**$$serializer { *; }
-keepclassmembers class com.surdoplay.app.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.surdoplay.app.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
