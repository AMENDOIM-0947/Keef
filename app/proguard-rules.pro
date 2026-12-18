-keepclassmembers class **$$serializer { *; }
-keepclassmembers class com.soundpad.studio.data.** { *** Companion; }
-keep,includedescriptorclasses class com.soundpad.studio.data.**$$serializer { *; }
-keepclassmembers class com.soundpad.studio.music.** { *** Companion; }
-keep,includedescriptorclasses class com.soundpad.studio.music.**$$serializer { *; }

## NewPipeExtractor (README oficial)
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
-dontwarn java.beans.**
-dontwarn javax.script.**
-keep class org.schabi.newpipe.extractor.** { *; }
