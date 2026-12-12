# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.wesely.sudoku.** {
    *** Companion;
}
-keepclasseswithmembers class com.wesely.sudoku.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.wesely.sudoku.**$$serializer { *; }
