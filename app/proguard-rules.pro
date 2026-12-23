# Preserve Kotlin/Java metadata, generic signatures, and stack-trace line numbers for R8 deobfuscation
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata required by Room, Firebase AI Logic, and Compose reflection hooks
-keep class kotlin.Metadata { *; }

# Preserve @Keep classes and members (e.g., Firestore data models)
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve Firestore PropertyName-annotated fields/methods and model classes used by toObject()/toObjects()
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
}
-keep class com.example.data.model.** { *; }

# Preserve Room entities, DAOs, and generated database implementations
-keep class com.example.data.local.** { *; }

# Preserve Firebase App Check & AI Logic provider factories
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.firebase.ai.** { *; }

# Keep AndroidX Credentials, Google ID, & Play Services Identity reflection hooks
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.android.gms.auth.api.identity.** { *; }

# Keep ML Kit OCR & Translation entry points
-keep class com.google.mlkit.** { *; }

# Strip verbose debug logs in R8 release builds (keep Log.w and Log.e for diagnostics)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# Silence harmless optional compile-time annotation warnings during R8 shrinking
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn sun.misc.Unsafe
