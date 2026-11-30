# NowShowing TV — Production ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# ── Kotlin ──────────────────────────────────────────────────────────────────
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**
-keepclassmembers class **$WhenMappings { <fields>; }

# ── App Data Models & Serialization DTOs ──────────────────────────────────────
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
-keep class com.nowshowing.tv.data.model.** { *; }
-keep class com.nowshowing.tv.data.db.LibraryBackup { *; }
-keep class com.nowshowing.tv.data.db.WatchlistItem { *; }
-keep class com.nowshowing.tv.data.db.RecentItem { *; }
-keep class com.nowshowing.tv.data.db.WatchedEpisodeItem { *; }
-keep class com.nowshowing.tv.ui.settings.GitHubRelease { *; }

# ── AndroidX Media3 / ExoPlayer (narrowed after DECISION-1 if kept) ───────────
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.decoder.** { *; }
-dontwarn androidx.media3.**

# ── Retrofit & OkHttp (consumer rules are bundled by AARs/JARs) ───────────────
-keep interface com.nowshowing.tv.data.api.OmdbApiService { *; }
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

# ── Gson ─────────────────────────────────────────────────────────────────────
-keep class * implements com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonDeserializer
-keep class * implements com.google.gson.JsonSerializer
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# ── Coil & Jetpack Compose (consumer rules are bundled by AARs) ───────────────
-dontwarn coil.**
-dontwarn androidx.compose.**

# ── Coroutines ────────────────────────────────────────────────────────────────
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# ── Suppress common warnings ──────────────────────────────────────────────────
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
