# Keep line numbers useful in crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The app uses no reflection-based serialization. R8's defaults are sufficient;
# this file exists so future additions have a documented home.
