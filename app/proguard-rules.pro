# kotlinx.serialization and Room ship their own consumer rules.
# Keep backup model names stable so old encrypted backups stay readable.
-keep class io.github.abolfazlrwm.hesab.backup.** { *; }
-keepattributes *Annotation*, InnerClasses
