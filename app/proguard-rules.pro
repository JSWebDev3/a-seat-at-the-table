# R8 rules for release builds.
# Hilt, Compose, kotlinx.serialization, DataStore, WorkManager and Google Maps ship their own rules,
# so nothing extra is needed for them today.

# Keep line numbers in crash reports, but hide the source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
