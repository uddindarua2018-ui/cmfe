package com.example.update // Apne MainActivity ke package ke hisaab se adjust karein

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
    val latestTag: String,
    val releaseNotes: String,
    val apkDownloadUrl: String
)

object GitHubAppUpdater {
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/uddindarua2018-ui/cmfe/releases/latest"
    private const val APK_FILE_NAME = "CMFE_latest.apk"

    suspend fun checkForUpdate(currentVersionName: String): ReleaseUpdateInfo? =
        withContext(Dispatchers.IO) {
            val connection = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "CMFE-Android-Updater")
                connectTimeout = 15_000
                readTimeout = 15_000
            }

            try {
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    val message = when (code) {
                        HttpURLConnection.HTTP_NOT_FOUND ->
                            "No published GitHub release found (404). Make sure the repository is public and has a published release."
                        HttpURLConnection.HTTP_FORBIDDEN, 429 ->
                            "GitHub API rate limit reached (HTTP $code). Please try again in a few minutes."
                        else ->
                            "Unable to check for updates (GitHub returned HTTP $code)."
                    }
                    throw IllegalStateException(message)
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)

                if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                    throw IllegalStateException("No stable public release is currently published.")
                }

                val tagName = json.optString("tag_name", "").trim()
                val notes = json.optString("body", "").ifBlank { "A new CMFE update is ready to install." }
                val assets = json.optJSONArray("assets")
                    ?: throw IllegalStateException("Latest release ($tagName) has no downloadable APK file.")

                var apkUrl = ""
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.equals("CMFE.apk", ignoreCase = true) || name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = url
                        break
                    }
                }

                if (tagName.isEmpty() || apkUrl.isEmpty()) {
                    throw IllegalStateException("Latest release (${tagName.ifBlank { "unknown" }}) does not include CMFE.apk.")
                }

                if (isNewerVersion(latestTag = tagName, currentVersion = currentVersionName)) {
                    ReleaseUpdateInfo(
                        latestTag = tagName,
                        releaseNotes = notes,
                        apkDownloadUrl = apkUrl
                    )
                } else {
                    null
                }
            } finally {
                connection.disconnect()
            }
        }

    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val numberRegex = Regex("\\d+")
        val latestParts = numberRegex.findAll(latestTag).map { it.value.toIntOrNull() ?: 0 }.toList()
        val currentParts = numberRegex.findAll(currentVersion).map { it.value.toIntOrNull() ?: 0 }.toList()

        if (latestParts.isEmpty()) return false

        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun downloadAndInstallApk(
        context: Context,
        apkUrl: String,
        onDownloadingChange: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val appContext = context.applicationContext

        if (!canRequestPackageInstalls(appContext)) {
            openUnknownSourcesSettings(appContext)
            onError("Pehle 'Install unknown apps' allow karein, phir wapas aakar Update Now par tap karein.")
            return
        }

        val baseDir = appContext.getExternalFilesDir(null)
        if (baseDir == null) {
            onError("Storage access uplabdh nahi hai.")
            return
        }

        val updatesDir = File(baseDir, "updates")
        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            onError("Update folder nahi ban saka.")
            return
        }

        val targetApk = File(updatesDir, APK_FILE_NAME)
        if (targetApk.exists()) {
            targetApk.delete()
        }

        onDownloadingChange(true)

        val downloadManager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(apkUrl))
            .setTitle("CMFE Update")
            .setDescription("Naya CMFE.apk download ho raha hai...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationUri(Uri.fromFile(targetApk))
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val downloadId = try {
            downloadManager.enqueue(request)
        } catch (e: Exception) {
            onDownloadingChange(false)
            onError("Download start nahi ho saka: ${e.localizedMessage ?: "Error"}")
            return
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val receivedId = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                if (receivedId != downloadId) return

                try {
                    appContext.unregisterReceiver(this)
                } catch (_: Exception) {
                }

                onDownloadingChange(false)

                val query = DownloadManager.Query().setFilterById(downloadId)
                downloadManager.query(query)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else -1
                        if (status == DownloadManager.STATUS_SUCCESSFUL && targetApk.exists()) {
                            installApkFile(appContext, targetApk, onError)
                        } else {
                            onError("APK download fail ho gaya. Internet check karke dobara try karein.")
                        }
                    } else {
                        onError("Download cancel ho gaya.")
                    }
                }
            }
        }

        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appContext.registerReceiver(receiver, filter)
        }
    }

    private fun installApkFile(
        context: Context,
        apkFile: File,
        onError: (String) -> Unit
    ) {
        try {
            val authority = "${context.packageName}.fileprovider"
            val apkUri: Uri = FileProvider.getUriForFile(context, authority, apkFile)

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        } catch (e: Exception) {
            onError("Installer open nahi ho saka: ${e.localizedMessage ?: "Unknown error"}")
        }
    }
}
