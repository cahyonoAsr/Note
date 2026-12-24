# ==============================================================================
# CatatanAI — Advanced R8 Optimization, Shrinking & Obfuscation Rules
# ==============================================================================

# 1. Aggressive R8 optimization & compact package obfuscation
-repackageclasses 'o'
-allowaccessmodification
-mergeinterfacesaggressively

# 2. Preserve minimal attributes required for Kotlin/Compose, generic types, and R8 deobfuscation
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# 3. Preserve @Keep classes/members (Firestore DTOs and explicit reflection entry points)
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# 4. Preserve Firestore annotated fields/models (tightened to annotated DTOs only, not UI models)
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
}
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * {
    <init>(...);
    <fields>;
    <methods>;
}

# 5. Preserve Room Database generated implementations & entities (tightened from wildcard package keep)
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# 6. Preserve Credential Manager & Google Sign-In reflection hooks required on Play Services
-keep class androidx.credentials.playservices.CredentialProviderPlayServicesImpl { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.android.gms.auth.api.identity.** { *; }

# 7. Preserve Firebase App Check provider factories invoked dynamically
-keep class com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory { *; }
-keep class com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory { *; }

# 8. Strip non-critical verbose/debug/info logs in R8 release builds (keep Log.w and Log.e)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# 9. Strip Kotlin parameter-name null-check string allocations for smaller DEX bytecode
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
}

# 10. Silence harmless optional compile-time annotation warnings during R8 shrinking
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn sun.misc.Unsafe
