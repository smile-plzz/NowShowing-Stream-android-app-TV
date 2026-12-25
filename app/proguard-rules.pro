# Libraries bring their own rules (Compose, Media3, Retrofit, OkHttp, Gson, Coil, coroutines).
# Only classes that Gson reads or writes by field name need keeping here.

-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
# Readable crash reports in Settings > About.
-keepattributes SourceFile,LineNumberTable

# OMDb responses, and the metadata cache stored from them.
-keep class com.nowshowing.tv.data.model.** { *; }

# Field names are the keys of exported library backups. Renaming them breaks restoring an older backup.
-keep class com.nowshowing.tv.data.db.** { *; }

# The last health report is stored on the TV and read again after an update.
-keep class com.nowshowing.tv.ui.settings.HealthReport { *; }
-keep class com.nowshowing.tv.ui.settings.HealthPage { *; }

-keep class com.nowshowing.tv.ui.settings.GitHubRelease { *; }

# Optional TLS providers that OkHttp looks for.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
