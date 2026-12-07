package com.example.update

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String? = null,
    val hasNewerVersion: Boolean = false
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val release: AppReleaseInfo) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

@Serializable
private data class GithubAssetDto(
    val name: String? = null,
    @SerialName("browser_download_url") val browserDownloadUrl: String? = null
)

@Serializable
private data class GithubReleaseDto(
    @SerialName("tag_name") val tagName: String? = null,
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    val assets: List<GithubAssetDto> = emptyList()
)

object GitHubAppUpdater {
    const val GITHUB_REPO = BuildConfig.GITHUB_REPO

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun compareSemver(remote: String, local: String): Int {
        fun clean(v: String): List<Int> = v.trim()
            .removePrefix("v")
            .removePrefix("V")
            .split(".")
            .map { seg -> seg.replace(Regex("[^\\d]"), "").toIntOrNull() ?: 0 }

        val a = clean(remote)
        val b = clean(local)
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (diff != 0) return diff
        }
        return 0
    }

    suspend fun checkForUpdate(currentVersionName: String = BuildConfig.VERSION_NAME): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://api.github.com/repos/$GITHUB_REPO/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "CMFE-Android/${BuildConfig.VERSION_NAME}")
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val code = resp.code
                    val bodyText = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val hint = when (code) {
                            404 -> "No published release found or repository is private (HTTP 404)."
                            403 -> "GitHub API rate limit exceeded (HTTP 403). Please try again shortly."
                            else -> "GitHub update check failed (HTTP $code)."
                        }
                        return@withContext UpdateCheckResult.Error(hint)
                    }

                    val dto = json.decodeFromString<GithubReleaseDto>(bodyText)
                    val tagName = dto.tagName?.takeIf { it.isNotBlank() } ?: "v$currentVersionName"
                    val remoteVer = tagName.removePrefix("v").removePrefix("V")
                    val apkAsset = dto.assets.firstOrNull {
                        it.name?.endsWith(".apk", ignoreCase = true) == true
                    }
                    val info = AppReleaseInfo(
                        tagName = tagName,
                        versionName = remoteVer,
                        releaseName = dto.name?.takeIf { it.isNotBlank() } ?: tagName,
                        releaseNotes = dto.body?.trim()?.takeIf { it.isNotBlank() }
                            ?: "Latest Contai Marine release notes available on GitHub.",
                        htmlUrl = dto.htmlUrl ?: "https://github.com/$GITHUB_REPO/releases/latest",
                        apkDownloadUrl = apkAsset?.browserDownloadUrl,
                        hasNewerVersion = compareSemver(remoteVer, currentVersionName) > 0
                    )
                    if (info.hasNewerVersion) {
                        UpdateCheckResult.UpdateAvailable(info)
                    } else {
                        UpdateCheckResult.UpToDate(info)
                    }
                }
            }.getOrElse { err ->
                UpdateCheckResult.Error(err.message ?: "Unable to connect to GitHub releases.")
            }
        }
}
