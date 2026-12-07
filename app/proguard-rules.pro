# Keep kotlinx serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.xiaoman.campus.**$$serializer { *; }
-keepclassmembers class com.xiaoman.campus.** { *** Companion; }
