package com.example.update

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.update.GitHubAppUpdater
import com.example.update.ReleaseUpdateInfo

@Composable
fun UpdateCheckerHost() {
    val context = LocalContext.current

    val currentVersionName = remember {
        try {
            val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pInfo.versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    var releaseInfo by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentVersionName) {
        try {
            releaseInfo = GitHubAppUpdater.checkForUpdate(currentVersionName)
        } catch (_: Exception) {
            // Offline ya rate-limit par silently ignore karein
        }
    }

    val info = releaseInfo
    if (info != null) {
        AlertDialog(
            onDismissRequest = {
                if (!isDownloading) releaseInfo = null
            },
            title = {
                Text(
                    text = "Naya Update Uplabdh (${info.latestTag})",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = when {
                        !errorMessage.isNullOrBlank() -> errorMessage!!
                        isDownloading -> "CMFE.apk download ho raha hai... Kripya pratiksha karein."
                        else -> "Current version: $currentVersionName\n\n${info.releaseNotes}"
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !isDownloading,
                    onClick = {
                        errorMessage = null
                        GitHubAppUpdater.downloadAndInstallApk(
                            context = context,
                            apkUrl = info.apkDownloadUrl,
                            onDownloadingChange = { downloading -> isDownloading = downloading },
                            onError = { err -> errorMessage = err }
                        )
                    }
                ) {
                    if (isDownloading) {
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
                    enabled = !isDownloading,
                    onClick = { releaseInfo = null }
                ) {
                    Text("Baad Mein")
                }
            }
        )
    }
}
