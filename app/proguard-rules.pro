# Keep annotations and Firestore POJOs (deserialized via reflection)
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
-keep class com.example.core.network.** { *; }

# Keep Room entities, database & WorkManager workers
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class * extends android.content.BroadcastReceiver

# Keep Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Keep BiometricPrompt fragments / callbacks
-keep class androidx.biometric.** { *; }

# Strip debug-only logging calls in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
