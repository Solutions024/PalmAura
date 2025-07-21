#################################
# 🔧 General Optimization Settings
#################################

# I want ProGuard to run multiple optimization passes
-optimizationpasses 5

# Avoid mixed-case class names for consistency
-dontusemixedcaseclassnames

# Don’t skip library classes that aren’t public — I want everything optimized
-dontskipnonpubliclibraryclasses

# Avoid pre-verification (not needed for Android)
-dontpreverify

# I want to see detailed output in my build logs
-verbose
-printmapping mapping.txt


#################################
# 🧠 Keep Essential Android Components
#################################

# Keep my custom Application class so it isn't stripped
-keep class com.palm.aura.** extends android.app.Application { *; }

# Keep all my Activities, Services, BroadcastReceivers, and ContentProviders — these are app entry points
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider


#################################
# 🛠 Kotlin-Specific Rules
#################################

# Keep Kotlin metadata used by reflection, serialization, and coroutines
-keep class kotlin.Metadata { *; }

# Keep enum values and valueOf (required at runtime)
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}


#################################
# 🧪 Dependency Injection with Hilt
#################################

# I use Hilt, so I need to keep the generated classes
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.lifecycle.HiltViewModelFactory { *; }
-keep class * extends dagger.hilt.android.internal.managers.** { *; }
-keep class androidx.hilt.** { *; }
-keep class * extends androidx.lifecycle.ViewModel { *; }

# Keep all annotations Hilt needs
-keepattributes *Annotation*


#################################
# 🧱 Jetpack Compose Support
#################################

# Compose relies on reflection — I need to keep everything Compose-related
-keep class androidx.compose.** { *; }
-keep class androidx.ui.** { *; }
-keep class androidx.lifecycle.** { *; }

# I use Compose Previews in development — don’t strip those
-keep @androidx.compose.ui.tooling.preview.Preview class * { *; }


#################################
# 🗃 Room Database
#################################

# I use Room — keep its internals and DAOs
-keep class androidx.room.** { *; }
-keep interface * implements androidx.room.Dao

# Keep Room-annotated methods like @Insert, @Query, etc.
-keepclassmembers class * {
    @androidx.room.* <methods>;
}


#################################
# 🌐 Networking & Serialization
#################################

# I use OkHttp — keep its internal classes, including logging
-dontwarn okhttp3.**
-keep class okhttp3.** { *; }

# Keep everything from kotlinx.serialization to avoid runtime crashes
-keep class kotlinx.serialization.** { *; }


#################################
# 📽 Lottie & ZXing (3rd Party SDKs)
#################################

# Lottie animations use reflection — don't strip its classes
-keep class com.airbnb.lottie.** { *; }

# I use ZXing for QR/barcode scanning — make sure it doesn't break
-keep class com.google.zxing.** { *; }


#################################
# 📵 Remove Debug Logging (Important for Fintech)
#################################

# Remove all Log.* calls to avoid leaking sensitive info in logs
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
}


#################################
# 🧰 My Local Palm SDK
#################################

# If my palm SDK uses reflection, I need to keep its classes
-keep class com.palm.sdk.** { *; }


#################################
# 🔐 General Security Hardening
#################################

# Prevent reverse engineers from seeing original source filenames
-renamesourcefileattribute SourceFile

# Keep only the necessary metadata for annotations and runtime
-keepattributes Exceptions,InnerClasses,Signature,Deprecated,EnclosingMethod


#################################
# 🧪 Test Code & Debug Tools (Strip in Release)
#################################

# Remove all JUnit test classes from release build
-assumenosideeffects class org.junit.** { *; }

# Just in case I left debug-only classes in by accident, don’t include them
-assumenosideeffects class com.palm.aura.debug.** { *; }
