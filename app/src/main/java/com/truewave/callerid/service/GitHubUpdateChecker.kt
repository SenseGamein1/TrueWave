package com.truewave.callerid.service

import com.truewave.callerid.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GitHubReleaseAssetDto(
    val name: String = "",
    val browser_download_url: String = "",
    val size: Long = 0L
)

@Serializable
data class GitHubReleaseDto(
    val tag_name: String = "",
    val name: String = "",
    val body: String = "",
    val html_url: String = "",
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

data class UpdateCheckResult(
    val latestTag: String,
    val isUpdateAvailable: Boolean,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?
)

@Singleton
class GitHubUpdateChecker @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun checkLatestRelease(): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val apiUrl = "https://api.github.com/repos/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest"
            val req = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TrueWave-Android/${BuildConfig.VERSION_NAME}")
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("GitHub HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val dto = json.decodeFromString<GitHubReleaseDto>(body)
                val cleanLatest = dto.tag_name.removePrefix("v").trim()
                val currentClean = BuildConfig.VERSION_NAME.substringBefore("-").trim()
                val isNewer = isNewerVersion(cleanLatest, currentClean)
                val apkUrl = dto.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }?.browser_download_url
                UpdateCheckResult(
                    latestTag = dto.tag_name,
                    isUpdateAvailable = isNewer,
                    releaseNotes = dto.body.ifBlank { "No release notes provided." },
                    releaseUrl = dto.html_url.ifBlank {
                        "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest"
                    },
                    apkDownloadUrl = apkUrl
                )
            }
        }
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = latest.split(".").mapNotNull { it.toIntOrNull() }
        val currentParts = current.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }
}
