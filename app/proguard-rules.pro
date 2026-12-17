# Preserve Kotlin/Java metadata and annotations needed by Firebase, Firestore, and Room
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Preserve @Keep classes and members (e.g., Firestore data models)
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve Firestore and Room model/entity classes used via reflection or generated code
-keep class com.example.data.model.** { *; }
-keep class com.example.data.local.** { *; }

# Keep AndroidX Credentials & Google ID reflection hooks
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Silence harmless optional compile-time annotation warnings during R8 shrinking
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn sun.misc.Unsafe

