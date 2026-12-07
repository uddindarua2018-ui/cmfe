package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealPrimary
import com.example.theme.RedDanger
import com.example.theme.SlateTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppUpdateUiState(
    val checking: Boolean = false,
    val lastResult: UpdateCheckResult? = null,
    val dialogRelease: AppReleaseInfo? = null,
    val statusBanner: String? = null,
    val isStatusError: Boolean = false
)

private val downloadClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
}

private suspend fun downloadApkFile(
    context: Context,
    url: String,
    onProgress: (Float) -> Unit
): File = withContext(Dispatchers.IO) {
    val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
    val outFile = File(updatesDir, "cmfe-update.apk")
    val req = Request.Builder()
        .url(url)
        .header("User-Agent", "CMFE-Android/${BuildConfig.VERSION_NAME}")
        .build()
    downloadClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) {
            throw IllegalStateException("APK download failed (HTTP ${resp.code})")
        }
        val body = resp.body ?: throw IllegalStateException("Empty APK download response")
        val total = body.contentLength()
        body.byteStream().use { input ->
            FileOutputStream(outFile).use { output ->
                val buffer = ByteArray(8192)
                var downloaded = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    if (total > 0L) {
                        val fraction = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        withContext(Dispatchers.Main) { onProgress(fraction) }
                    }
                }
            }
        }
    }
    outFile
}

private fun installApkIntent(context: Context, apkFile: File): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        !context.packageManager.canRequestPackageInstalls()
    ) {
        val permIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(permIntent)
        return false
    }

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apkFile
    )
    val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(installIntent)
    return true
}

fun openBrowserUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

@Composable
fun UpdateCheckerHost(
    updateState: AppUpdateUiState,
    onAutoCheckLaunch: () -> Unit,
    onDismissDialog: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onAutoCheckLaunch()
    }

    val release = updateState.dialogRelease ?: return

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismissDialog() },
        icon = {
            Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = "New Update Available",
                tint = MarineTealPrimary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "New Update Available",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Version ${release.tagName} is ready (Installed: v${BuildConfig.VERSION_NAME})",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Monospace,
                    color = MarineTealDark
                )
                Text(
                    text = release.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                if (downloading) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = MarineTealPrimary
                    )
                    Text(
                        text = "Downloading APK... ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateTextSecondary
                    )
                }
                if (!downloadError.isNullOrBlank()) {
                    Text(
                        text = downloadError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = RedDanger
                    )
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!release.apkDownloadUrl.isNullOrBlank()) {
                    Button(
                        onClick = {
                            downloading = true
                            progress = 0f
                            downloadError = null
                            scope.launch {
                                runCatching {
                                    val apkFile = downloadApkFile(context, release.apkDownloadUrl) { p ->
                                        progress = p
                                    }
                                    val launched = installApkIntent(context, apkFile)
                                    if (!launched) {
                                        downloadError = "Allow 'Install unknown apps' for CMFE, then tap Update Now again."
                                    } else {
                                        onDismissDialog()
                                    }
                                }.onFailure { err ->
                                    downloadError = err.message ?: "Download failed."
                                }
                                downloading = false
                            }
                        },
                        enabled = !downloading,
                        colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                        modifier = Modifier.testTag("update_download_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Update Now")
                    }
                } else {
                    Button(
                        onClick = {
                            openBrowserUrl(context, release.htmlUrl)
                            onDismissDialog()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                        modifier = Modifier.testTag("update_open_release_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Open Release")
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!release.apkDownloadUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { openBrowserUrl(context, release.htmlUrl) },
                        enabled = !downloading,
                        modifier = Modifier.padding(end = 2.dp)
                    ) {
                        Text("GitHub")
                    }
                }
                TextButton(
                    onClick = onDismissDialog,
                    enabled = !downloading,
                    modifier = Modifier.testTag("update_later_button")
                ) {
                    Text("Later")
                }
            }
        }
    )
}
