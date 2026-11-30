# SQLCipher
-keep class net.zetetic.database.** { *; }
-keep class net.zetetic.database.sqlcipher.** { *; }
# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class com.honeyday.app.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.honeyday.app.**$$serializer { *; }
-keepclassmembers class com.honeyday.app.** { *** Companion; }
