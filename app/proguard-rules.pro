# Surdoplay ProGuard / R8 Rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Keep JNI native bridge methods
-keepclasseswithmembernames class com.surdoplay.app.audio.OboeAudioEngineBridge {
    native <methods>;
}
-keepclasseswithmembernames class com.surdoplay.app.scanner.ScannerNativeBridge {
    native <methods>;
}

# Keep TensorFlow Lite runtime classes & JNI hooks
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**

# Keep enum names used for DataStore persistence & JSON mapping
-keepclassmembers enum com.surdoplay.app.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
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

# Strip verbose debug logs in Release builds for smaller, faster bytecode
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
