package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.SupabaseConfigState
import com.example.theme.ChristmasCranberry
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.RedDanger
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateSurfaceAlt
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextSecondary
import com.example.update.AppUpdateUiState

@Composable
fun ConnectionSettingsDialog(
    config: SupabaseConfigState,
    onSave: (String, String) -> String,
    onReset: () -> String,
    onDismiss: () -> Unit
) {
    var urlInput by remember(config.url) { mutableStateOf(config.url) }
    var keyInput by remember(config.key) { mutableStateOf(config.key) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Connection Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Supabase REST & Realtime Endpoint",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Supabase Project URL") },
                    placeholder = { Text("https://your-project.supabase.co") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("Publishable / Anon Key") },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                FeedbackBanner(feedback = feedback)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (urlInput.isBlank() || keyInput.isBlank()) {
                        feedback = FeedbackMessage(
                            "Both Supabase URL and Publishable/Anon key are required.",
                            isError = true
                        )
                    } else {
                        feedback = FeedbackMessage(onSave(urlInput, keyInput), isError = false)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                modifier = Modifier.testTag("save_supabase_config_button")
            ) {
                Text("Save Config")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        val msg = onReset()
                        feedback = FeedbackMessage(msg, isError = false)
                    },
                    modifier = Modifier.testTag("reset_supabase_config_button")
                ) {
                    Text("Reset Default")
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

@Composable
fun AppUpdateSettingsCard(
    updateState: AppUpdateUiState,
    onCheckForUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SlateSurfaceAlt),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = MarineTealPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "CMFE App Release",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Installed: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = SlateTextMuted
                    )
                }

                Button(
                    onClick = onCheckForUpdate,
                    enabled = !updateState.checking,
                    colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("check_for_update_button")
                ) {
                    if (updateState.checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = SlateSurface
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Checking...")
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Check for Update")
                    }
                }
            }

            if (!updateState.statusBanner.isNullOrBlank()) {
                FeedbackBanner(
                    feedback = FeedbackMessage(
                        text = updateState.statusBanner,
                        isError = updateState.isStatusError
                    )
                )
            }
        }
    }
}

@Composable
fun AppProfileAboutDialog(
    employee: Employee?,
    supabaseConfig: SupabaseConfigState,
    updateState: AppUpdateUiState,
    christmasThemeEnabled: Boolean,
    onToggleChristmasTheme: (Boolean) -> Unit,
    onCheckForUpdate: () -> Unit,
    onSaveSupabaseConfig: (String, String) -> String,
    onResetSupabaseConfig: () -> String,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var showConnectionEdit by remember { mutableStateOf(false) }

    if (showConnectionEdit) {
        ConnectionSettingsDialog(
            config = supabaseConfig,
            onSave = onSaveSupabaseConfig,
            onReset = onResetSupabaseConfig,
            onDismiss = { showConnectionEdit = false }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Staff Profile & About",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Contai Marine Employee Attendance",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (employee != null) {
                    val initials = employee.fullName
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercaseChar().toString() }
                        .ifEmpty { "CM" }
                    Surface(
                        color = MarineTealSoft,
                        border = BorderStroke(1.dp, MarineTealLight),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MarineTealPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    color = SlateSurface,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = employee.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${employee.employeeCode} · ${
                                        if (employee.isAdmin) employee.role.replace("_", " ").uppercase()
                                        else "EMPLOYEE"
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MarineTealDark
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MarineTealPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                AppUpdateSettingsCard(
                    updateState = updateState,
                    onCheckForUpdate = onCheckForUpdate
                )

                Surface(
                    color = SlateSurfaceAlt,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AcUnit,
                                contentDescription = null,
                                tint = if (christmasThemeEnabled) ChristmasCranberry else MarineTealPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Christmas Festive Vibe",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Gentle snowfall & holiday lights",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateTextMuted
                                )
                            }
                        }
                        Switch(
                            checked = christmasThemeEnabled,
                            onCheckedChange = onToggleChristmasTheme,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SlateSurface,
                                checkedTrackColor = MarineTealPrimary
                            ),
                            modifier = Modifier.testTag("christmas_theme_toggle")
                        )
                    }
                }

                Surface(
                    color = SlateSurfaceAlt,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.Cloud, contentDescription = null, modifier = Modifier.size(16.dp), tint = SlateTextSecondary)
                                Text("Backend Mode", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                            }
                            Text(
                                text = if (supabaseConfig.isCustom) "Custom Supabase" else "Contai Marine Cloud",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(16.dp), tint = SlateTextSecondary)
                                Text("Version", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                            }
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        TextButton(
                            onClick = { showConnectionEdit = true },
                            modifier = Modifier.testTag("open_connection_settings_button")
                        ) {
                            Text("Configure Supabase Connection")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onSignOut()
                },
                colors = ButtonDefaults.buttonColors(containerColor = RedDanger),
                modifier = Modifier.testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Sign Out")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
