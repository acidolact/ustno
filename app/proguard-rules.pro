# Keep native methods
-keepclassmembers class * {
    native <methods>;
}

# Keep classes that are used as a parameter type of methods that are also marked as keep
# to preserve changing those methods' signature.
-keep class helium314.keyboard.latin.dictionary.Dictionary
-keep class helium314.keyboard.latin.NgramContext
-keep class helium314.keyboard.latin.makedict.ProbabilityInfo

# after upgrading to gradle 8, stack traces contain "unknown source"
-keepattributes SourceFile,LineNumberTable
-dontobfuscate

# sherpa-onnx (speech recognition): its native code reads fields of these classes by name
-keep class com.k2fsa.sherpa.onnx.** { *; }

# text scanning (onnxruntime): its native code reads fields and calls methods of these classes by name
-keep class ai.onnxruntime.** { *; }
