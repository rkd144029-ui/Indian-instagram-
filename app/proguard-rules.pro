# Production ProGuard / R8 rules for Indian Instagram

# Preserve source file & line numbers for clear crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Preserve @Keep annotated classes and members
-keep @androidx.annotation.Keep class * {*;}
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <methods>;
}
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <fields>;
}

# Preserve Firestore POJOs / data models (reflection deserialization)
-keep class com.example.data.model.** { *; }
-keep class com.example.data.local.ProfileHighlight { *; }
-keep class com.example.data.auth.LocalAccount { *; }
-keep class com.example.data.auth.AccountSession { *; }

# Firebase Firestore / Auth / Storage
-keepclassmembers class com.google.firebase.firestore.** { *; }
-keepattributes Exceptions,InnerClasses,Signature,Deprecated,SourceFile,LineNumberTable,*Annotation*,EnclosingMethod

# Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
