# Keep BeMe domain models and Kotlinx Serialization classes
-keep class com.ingram.beme.domain.model.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ingram.beme.**$$serializer { *; }
-keepclassmembers class com.ingram.beme.** {
    *** Companion;
}
-keepclasseswithmembers class com.ingram.beme.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve line numbers and source file names for Crashlytics stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Firebase & Firestore
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
