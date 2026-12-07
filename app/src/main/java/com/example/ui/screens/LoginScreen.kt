package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FeedbackMessage
import com.example.model.SupabaseConfigState
import com.example.theme.AmberBorder
import com.example.theme.AmberContainer
import com.example.theme.AmberWarning
import com.example.theme.ChristmasPineDeep
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.SlateBackground
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateTextSecondary
import com.example.ui.components.ConnectionSettingsDialog
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.FestiveHolidayBadge
import com.example.ui.components.FestiveHollyCornerAccent
import com.example.ui.components.SnowfallCanvas

@Composable
fun LoginScreen(
    rememberedEmail: String,
    rememberedPassword: String,
    loginLoading: Boolean,
    authError: String?,
    supabaseConfig: SupabaseConfigState,
    christmasThemeEnabled: Boolean = true,
    onSignIn: (email: String, password: String, rememberEmail: Boolean, rememberPassword: Boolean) -> Unit,
    onClearSavedPassword: () -> Unit,
    onSaveSupabaseConfig: (String, String) -> String,
    onResetSupabaseConfig: () -> String
) {
    var email by remember(rememberedEmail) { mutableStateOf(rememberedEmail) }
    var password by remember(rememberedPassword) { mutableStateOf(rememberedPassword) }
    var rememberEmail by remember {
        mutableStateOf(rememberedEmail.isNotBlank() || rememberedPassword.isNotBlank())
    }
    var rememberPassword by remember { mutableStateOf(rememberedPassword.isNotBlank()) }
    var showPassword by remember { mutableStateOf(false) }
    var showForgotNote by remember { mutableStateOf(false) }
    var showConnectionSettings by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    fun submit() {
        localError = null
        if (email.isBlank() || password.isEmpty()) {
            localError = "Please enter your registered email and password."
            return
        }
        onSignIn(email.trim(), password, rememberEmail, rememberPassword)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        if (christmasThemeEnabled) {
            SnowfallCanvas(
                modifier = Modifier.fillMaxSize(),
                lightOnDark = false,
                flakeCount = 26
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SlateSurface),
                border = BorderStroke(1.dp, SlateBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    if (christmasThemeEnabled) {
                                        listOf(ChristmasPineDeep, MarineTealPrimary)
                                    } else {
                                        listOf(MarineTealPrimary, MarineTealDark)
                                    }
                                )
                            )
                    ) {
                        if (christmasThemeEnabled) {
                            SnowfallCanvas(
                                modifier = Modifier.matchParentSize(),
                                lightOnDark = true,
                                flakeCount = 14
                            )
                            FestiveHollyCornerAccent(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SlateSurface,
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.contai_marine_logo),
                                    contentDescription = "Contai Marine Logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                if (christmasThemeEnabled) {
                                    FestiveHolidayBadge(
                                        label = "Merry Christmas",
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                                Text(
                                    text = "CONTAI MARINE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MarineTealLight
                                )
                                Text(
                                    text = "Employee Attendance System",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SlateSurface
                                )
                                Text(
                                    text = "Staff Sign-In & Attendance Portal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MarineTealLight
                                )
                            }
                        }
                    }

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column {
                        Text(
                            text = "Employee Sign In",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sign in with your registered email and password.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        placeholder = { Text("staff@contaimarine.com") },
                        leadingIcon = { Icon(Icons.Filled.Mail, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_email_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        placeholder = { Text("Enter your password") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_password_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { rememberEmail = !rememberEmail }
                            ) {
                                Checkbox(
                                    checked = rememberEmail,
                                    onCheckedChange = { rememberEmail = it },
                                    colors = CheckboxDefaults.colors(checkedColor = MarineTealPrimary)
                                )
                                Text("Remember email", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable {
                                    val next = !rememberPassword
                                    rememberPassword = next
                                    if (next) rememberEmail = true else onClearSavedPassword()
                                }
                            ) {
                                Checkbox(
                                    checked = rememberPassword,
                                    onCheckedChange = { checked ->
                                        rememberPassword = checked
                                        if (checked) rememberEmail = true else onClearSavedPassword()
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = MarineTealPrimary)
                                )
                                Text("Remember Password", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                            }
                        }

                        TextButton(onClick = { showForgotNote = !showForgotNote }) {
                            Text("Forgot?", color = MarineTealPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (showForgotNote) {
                        Surface(
                            color = AmberContainer,
                            border = BorderStroke(1.dp, AmberBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Password reset ke liye apne HR ya System Administrator se sampark karein.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarning,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    val displayError = localError ?: authError
                    if (!displayError.isNullOrBlank()) {
                        FeedbackBanner(feedback = FeedbackMessage(displayError, isError = true))
                    }

                    Button(
                        onClick = { submit() },
                        enabled = !loginLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("login_submit_button")
                    ) {
                        if (loginLoading) {
                            CircularProgressIndicator(
                                color = SlateSurface,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Signing in...")
                        } else {
                            Text("Sign In", fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = SlateBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Authorized Staff Access",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateTextSecondary
                            )
                        }
                        TextButton(
                            onClick = { showConnectionSettings = true },
                            modifier = Modifier.testTag("login_connection_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Connection")
                        }
                    }
                }
            }
        }
        }
    }

    if (showConnectionSettings) {
        ConnectionSettingsDialog(
            config = supabaseConfig,
            onSave = onSaveSupabaseConfig,
            onReset = onResetSupabaseConfig,
            onDismiss = { showConnectionSettings = false }
        )
    }
}
