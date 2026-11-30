# ArshX R8 / ProGuard rules (v2.4.0)

# --- Native llama.cpp engine: C++ finds these by name, so they must not be renamed or removed ---
-keepclasseswithmembernames class * { native <methods>; }
-keep class com.arshx.assistant.engine.LlamaEngine { *; }
-keep interface com.arshx.assistant.engine.LlamaEngine$TokenCallback { *; }
-keep interface com.arshx.assistant.engine.LlamaEngine$LoadProgress { *; }
-keepclassmembers class * implements com.arshx.assistant.engine.LlamaEngine$TokenCallback { *; }
-keepclassmembers class * implements com.arshx.assistant.engine.LlamaEngine$LoadProgress { *; }

# --- SQLCipher (its native code calls back into these Java classes) ---
-keep class net.zetetic.database.** { *; }
-keep interface net.zetetic.database.** { *; }
-dontwarn net.zetetic.database.**

# --- Room (database, DAOs and entities) ---
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-dontwarn androidx.room.paging.**

# --- Keep readable crash reports (file names and line numbers) ---
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile
