package com.nowshowing.tv.ui.settings

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.nowshowing.tv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class GitHubRelease(
    @SerializedName("tag_name") val tagName: String = "",
    @SerializedName("name") val name: String? = null,
    @SerializedName("body") val body: String? = null,
    @SerializedName("html_url") val htmlUrl: String = "",
    @SerializedName("published_at") val publishedAt: String? = null,
    @SerializedName("prerelease") val prerelease: Boolean = false,
    @SerializedName("draft") val draft: Boolean = false
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubRelease, val currentVersion: String) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object UpdateChecker {
    private val RELEASES_API_URL =
        "https://api.github.com/repos/${BuildConfig.REPO_SLUG}/releases?per_page=15"

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val gson = Gson()

    private data class ParsedVersion(
        val core: List<Int>,
        val pre: List<String>
    ) : Comparable<ParsedVersion> {
        override fun compareTo(other: ParsedVersion): Int {
            val maxLen = maxOf(core.size, other.core.size)
            for (i in 0 until maxLen) {
                val a = core.getOrElse(i) { 0 }
                val b = other.core.getOrElse(i) { 0 }
                if (a != b) return a.compareTo(b)
            }
            if (pre.isEmpty() && other.pre.isEmpty()) return 0
            if (pre.isEmpty()) return 1 // Stable release > pre-release with equal core
            if (other.pre.isEmpty()) return -1

            val maxPre = maxOf(pre.size, other.pre.size)
            for (i in 0 until maxPre) {
                val a = pre.getOrNull(i) ?: return -1
                val b = other.pre.getOrNull(i) ?: return 1
                val aInt = a.toIntOrNull()
                val bInt = b.toIntOrNull()
                val cmp = when {
                    aInt != null && bInt != null -> aInt.compareTo(bInt)
                    aInt != null -> -1 // Numeric identifiers have lower precedence than non-numeric
                    bInt != null -> 1
                    else -> a.compareTo(b)
                }
                if (cmp != 0) return cmp
            }
            return 0
        }
    }

    private fun parseVersion(raw: String): ParsedVersion? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("+")
        if (cleaned.isBlank()) return null
        val basePart = cleaned.substringBefore("-")
        val coreStrings = basePart.split(".")
        if (coreStrings.isEmpty()) return null
        val core = coreStrings.map { it.toIntOrNull() ?: return null }
        val prePart = if ("-" in cleaned) cleaned.substringAfter("-") else ""
        val pre = if (prePart.isBlank()) {
            emptyList()
        } else {
            prePart.split(".", "-").filter { it.isNotBlank() }
        }
        return ParsedVersion(core, pre)
    }

    /**
     * Compares remote release tag with local version.
     * Returns true if remoteTag is strictly newer than currentVersion.
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remote = parseVersion(remoteTag) ?: return false
        val current = parseVersion(currentVersion) ?: return false
        return remote > current
    }

    fun parseReleaseJson(json: String, currentVersion: String): UpdateCheckResult {
        val trimmed = json.trim()
        return try {
            if (trimmed.startsWith("[")) {
                val releases = gson.fromJson(trimmed, Array<GitHubRelease>::class.java)
                    ?: return UpdateCheckResult.Error("Invalid release information returned.")
                // Someone on a stable version is only offered stable versions.
                val stableOnly = parseVersion(currentVersion)?.pre?.isEmpty() == true
                val best = releases
                    .asSequence()
                    .filter { !it.draft && it.tagName.isNotBlank() && !(stableOnly && it.prerelease) }
                    .mapNotNull { release -> parseVersion(release.tagName)?.let { ver -> release to ver } }
                    .maxByOrNull { (_, ver) -> ver }
                    ?.first
                if (best != null && isNewerVersion(best.tagName, currentVersion)) {
                    UpdateCheckResult.UpdateAvailable(best, currentVersion)
                } else {
                    UpdateCheckResult.UpToDate(currentVersion)
                }
            } else {
                val release = gson.fromJson(trimmed, GitHubRelease::class.java)
                if (release == null || release.tagName.isBlank()) {
                    UpdateCheckResult.Error("Invalid release information returned.")
                } else if (!release.draft && isNewerVersion(release.tagName, currentVersion)) {
                    UpdateCheckResult.UpdateAvailable(release, currentVersion)
                } else {
                    UpdateCheckResult.UpToDate(currentVersion)
                }
            }
        } catch (_: Exception) {
            UpdateCheckResult.Error("Failed to parse release information.")
        }
    }

    suspend fun checkForUpdate(
        currentVersion: String,
        apiUrl: String = RELEASES_API_URL
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github.v3+json")
                .header("User-Agent", "NowShowing-TV")
                .build()

            val response = httpClient.newCall(request).execute()
            response.use { res ->
                if (res.code == 403 || res.code == 429) {
                    return@withContext UpdateCheckResult.Error(
                        "GitHub rate limit reached. Please try checking again in a few minutes."
                    )
                }
                if (!res.isSuccessful) {
                    return@withContext UpdateCheckResult.Error(
                        "Unable to check for updates (HTTP ${res.code})."
                    )
                }

                val bodyStr = res.body?.string().orEmpty()
                parseReleaseJson(bodyStr, currentVersion)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                if (e is java.net.UnknownHostException || e is java.io.IOException) {
                    "Network error. Please check your internet connection."
                } else {
                    "Unable to check for updates. Please try again later."
                }
            )
        }
    }
}
