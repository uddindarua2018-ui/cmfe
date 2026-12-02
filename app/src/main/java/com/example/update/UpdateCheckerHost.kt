package com.example.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class UpdateCheckStatus(
    val message: String,
    val isError: Boolean
)

@Stable
class UpdateCheckerController(
    private val appContext: Context,
    val currentVersionName: String,
    val currentVersionCode: Long
) {
    var releaseInfo by mutableStateOf<ReleaseUpdateInfo?>(null)
    var isChecking by mutableStateOf(false)
        private set
    var isDownloading by mutableStateOf(false)
    var downloadErrorMessage by mutableStateOf<String?>(null)
    var manualStatus by mutableStateOf<UpdateCheckStatus?>(null)
        private set

    private var startupChecked = false

    suspend fun runStartupCheckIfNeeded() {
        if (startupChecked) return
        startupChecked = true
        try {
            val info = GitHubAppUpdater.checkForUpdate(currentVersionName)
            if (info != null) {
                downloadErrorMessage = null
                releaseInfo = info
            }
        } catch (_: Exception) {
            // Silently ignore automatic startup failures when offline or rate-limited
        }
    }

    fun checkManually(scope: CoroutineScope) {
        if (isChecking || isDownloading) return
        scope.launch {
            isChecking = true
            manualStatus = null
            downloadErrorMessage = null
            try {
                val info = GitHubAppUpdater.checkForUpdate(currentVersionName)
                if (info != null) {
                    releaseInfo = info
                    manualStatus = UpdateCheckStatus(
                        message = "New version ${info.latestTag} is available.",
                        isError = false
                    )
                } else {
                    val upToDateMsg = "You are already using the latest version (v$currentVersionName)."
                    manualStatus = UpdateCheckStatus(message = upToDateMsg, isError = false)
                    Toast.makeText(appContext, upToDateMsg, Toast.LENGTH_SHORT).show()
                }
            } catch (err: Exception) {
                val friendlyMsg = when (err) {
                    is UnknownHostException ->
                        "No internet connection. Unable to reach GitHub releases."
                    is SocketTimeoutException ->
                        "GitHub connection timed out. Please try again."
                    is IOException ->
                        "Network error while checking for updates: ${err.localizedMessage ?: "Please check your connection."}"
                    else ->
                        err.message?.takeIf { it.isNotBlank() }
                            ?: "Could not check for updates. Please try again."
                }
                manualStatus = UpdateCheckStatus(message = friendlyMsg, isError = true)
                Toast.makeText(appContext, friendlyMsg, Toast.LENGTH_LONG).show()
            } finally {
                isChecking = false
            }
        }
    }

    fun clearManualStatus() {
        manualStatus = null
    }
}

@Composable
fun rememberUpdateCheckerController(): UpdateCheckerController {
    val context = LocalContext.current
    val appContext = context.applicationContext
    return remember(appContext) {
        val (versionName, versionCode) = try {
            val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.packageManager.getPackageInfo(
                    appContext.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.getPackageInfo(appContext.packageName, 0)
            }
            (pInfo.versionName ?: "1.0") to PackageInfoCompat.getLongVersionCode(pInfo)
        } catch (_: Exception) {
            "1.0" to 1L
        }
        UpdateCheckerController(
            appContext = appContext,
            currentVersionName = versionName,
            currentVersionCode = versionCode
        )
    }
}

@Composable
fun UpdateCheckerHost(
    controller: UpdateCheckerController = rememberUpdateCheckerController()
) {
    val context = LocalContext.current

    LaunchedEffect(controller) {
        controller.runStartupCheckIfNeeded()
    }

    val info = controller.releaseInfo
    if (info != null) {
        AlertDialog(
            onDismissRequest = {
                if (!controller.isDownloading) {
                    controller.releaseInfo = null
                }
            },
            title = {
                Text(
                    text = "New Update Available (${info.latestTag})",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                val err = controller.downloadErrorMessage
                Text(
                    text = when {
                        !err.isNullOrBlank() -> err
                        controller.isDownloading -> "Downloading CMFE.apk... Please wait."
                        else -> "Current version: v${controller.currentVersionName} (Build ${controller.currentVersionCode})\n\n${info.releaseNotes}"
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !controller.isDownloading,
                    onClick = {
                        controller.downloadErrorMessage = null
                        GitHubAppUpdater.downloadAndInstallApk(
                            context = context,
                            apkUrl = info.apkDownloadUrl,
                            onDownloadingChange = { downloading -> controller.isDownloading = downloading },
                            onError = { err -> controller.downloadErrorMessage = err }
                        )
                    }
                ) {
                    if (controller.isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Update Now")
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    enabled = !controller.isDownloading,
                    onClick = { controller.releaseInfo = null }
                ) {
                    Text("Later")
                }
            }
        )
    }
}
