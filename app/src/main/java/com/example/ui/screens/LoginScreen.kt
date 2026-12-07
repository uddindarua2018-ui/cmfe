package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.FeedbackMessage
import com.example.model.SupabaseConfigState
import com.example.ui.components.FeedbackBanner
import com.example.ui.theme.ChristmasGoldBright
import com.example.ui.theme.ChristmasGoldLight
import com.example.ui.theme.ChristmasRed
import com.example.ui.theme.ChristmasRedDark
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PineGreen
import com.example.ui.theme.PineGreenDark
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import kotlin.math.PI
import kotlin.math.sin

private data class SnowFlakeSpec(
    val xFrac: Float,
    val yOffset: Float,
    val radiusDp: Float,
    val speed: Float,
    val alpha: Float,
    val isGoldStar: Boolean = false
)

private val LOGIN_SNOWFLAKES = listOf(
    SnowFlakeSpec(0.08f, 0.05f, 2.2f, 1.0f, 0.45f),
    SnowFlakeSpec(0.16f, 0.38f, 3.0f, 0.8f, 0.35f, isGoldStar = true),
    SnowFlakeSpec(0.24f, 0.72f, 1.8f, 1.2f, 0.40f),
    SnowFlakeSpec(0.35f, 0.19f, 2.5f, 0.9f, 0.35f),
    SnowFlakeSpec(0.47f, 0.56f, 2.0f, 1.1f, 0.32f, isGoldStar = true),
    SnowFlakeSpec(0.58f, 0.12f, 2.8f, 0.75f, 0.42f),
    SnowFlakeSpec(0.67f, 0.83f, 2.1f, 1.15f, 0.36f),
    SnowFlakeSpec(0.76f, 0.28f, 3.2f, 0.85f, 0.38f, isGoldStar = true),
    SnowFlakeSpec(0.84f, 0.61f, 2.0f, 1.05f, 0.45f),
    SnowFlakeSpec(0.92f, 0.15f, 2.6f, 0.95f, 0.40f),
    SnowFlakeSpec(0.12f, 0.88f, 2.4f, 0.9f, 0.30f),
    SnowFlakeSpec(0.41f, 0.91f, 1.9f, 1.25f, 0.38f),
    SnowFlakeSpec(0.63f, 0.44f, 2.3f, 0.8f, 0.28f),
    SnowFlakeSpec(0.89f, 0.78f, 2.7f, 1.0f, 0.35f, isGoldStar = true)
)

@Composable
fun LoginScreen(
    rememberedEmail: String,
    rememberedPassword: String,
    supabaseConfig: SupabaseConfigState,
    loading: Boolean,
    externalError: String?,
    onSignIn: (email: String, password: String, rememberEmail: Boolean, rememberPassword: Boolean) -> Unit,
    onApplyConfig: (url: String, key: String, onDone: (String) -> Unit) -> Unit,
    onResetConfig: (onDone: (String) -> Unit) -> Unit
) {
    var email by remember { mutableStateOf(rememberedEmail) }
    var rememberEmail by remember { mutableStateOf(rememberedEmail.isNotBlank() || rememberedPassword.isNotBlank()) }
    var password by remember { mutableStateOf(rememberedPassword) }
    var rememberPassword by remember { mutableStateOf(rememberedPassword.isNotBlank()) }
    var showPassword by remember { mutableStateOf(false) }
    var showForgotHelp by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    var showConfig by remember { mutableStateOf(false) }
    var supabaseUrl by remember(supabaseConfig.url) { mutableStateOf(supabaseConfig.url) }
    var supabaseKey by remember(supabaseConfig.key) { mutableStateOf(supabaseConfig.key) }
    var configMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(rememberedEmail) {
        if (email.isBlank() && rememberedEmail.isNotBlank()) {
            email = rememberedEmail
            rememberEmail = true
        }
    }

    LaunchedEffect(rememberedPassword) {
        if (password.isBlank() && rememberedPassword.isNotBlank()) {
            password = rememberedPassword
            rememberPassword = true
            rememberEmail = true
        }
    }

    val displayedError = localError ?: externalError

    val snowTransition = rememberInfiniteTransition(label = "login_snow")
    val snowProgress by snowTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snow_progress"
    )

    fun submitLogin() {
        localError = null
        if (email.trim().isBlank()) {
            localError = "Please enter your registered email address."
            return
        }
        if (password.isBlank()) {
            localError = "Please enter your password."
            return
        }
        onSignIn(email.trim(), password, rememberEmail, rememberPassword)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate900)
    ) {
        Image(
            painter = painterResource(id = R.drawable.marine_bg),
            contentDescription = "Contai Marine Facility",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            PineGreenDark.copy(alpha = 0.78f),
                            Slate950.copy(alpha = 0.72f),
                            ChristmasRedDark.copy(alpha = 0.72f)
                        )
                    )
                )
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            LOGIN_SNOWFLAKES.forEach { flake ->
                val yFrac = (flake.yOffset + snowProgress * flake.speed) % 1f
                val sway = sin((yFrac * 2f * PI).toFloat()) * 10.dp.toPx()
                val cx = (flake.xFrac * w) + sway
                val cy = yFrac * h
                val radius = flake.radiusDp.dp.toPx()
                val color = if (flake.isGoldStar) {
                    ChristmasGoldLight.copy(alpha = flake.alpha)
                } else {
                    Color.White.copy(alpha = flake.alpha)
                }
                drawCircle(color = color, radius = radius, center = Offset(cx, cy))
                if (flake.isGoldStar) {
                    val arm = radius * 1.9f
                    drawLine(
                        color = color,
                        start = Offset(cx - arm, cy),
                        end = Offset(cx + arm, cy),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = color,
                        start = Offset(cx, cy - arm),
                        end = Offset(cx, cy + arm),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0A1610),
                    border = BorderStroke(2.dp, ChristmasGoldBright.copy(alpha = 0.80f)),
                    shadowElevation = 12.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.contai_marine_logo),
                        contentDescription = "Contai Marine Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                }

                Spacer(Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = PineGreenDark.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, ChristmasGoldLight.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AcUnit,
                            contentDescription = null,
                            tint = ChristmasGoldLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.holiday_season_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ChristmasGoldLight
                        )
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = ChristmasGoldBright,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(1.5.dp)
                            .background(ChristmasGoldBright.copy(alpha = 0.85f))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.brand_title),
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        letterSpacing = 3.sp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(1.5.dp)
                            .background(ChristmasGoldBright.copy(alpha = 0.85f))
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.brand_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChristmasGoldLight.copy(alpha = 0.92f)
                )

                Spacer(Modifier.height(22.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.97f)),
                    border = BorderStroke(1.5.dp, ChristmasGoldLight.copy(alpha = 0.85f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(ChristmasRed, ChristmasGoldBright, PineGreen, ChristmasRed)
                                    )
                                )
                        )

                        Column(modifier = Modifier.padding(22.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.sign_in_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Slate900
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.sign_in_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.AcUnit,
                                    contentDescription = null,
                                    tint = ChristmasRed.copy(alpha = 0.75f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(Modifier.height(18.dp))

                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text(stringResource(R.string.email_label)) },
                                placeholder = { Text("name@company.com") },
                                leadingIcon = {
                                    Icon(Icons.Filled.MailOutline, contentDescription = null, tint = PineGreen)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_email_input")
                            )

                            Spacer(Modifier.height(14.dp))

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text(stringResource(R.string.password_label)) },
                                placeholder = { Text("Enter password") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = ChristmasRed)
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPassword = !showPassword },
                                        modifier = Modifier.testTag("toggle_password_visibility")
                                    ) {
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
                                keyboardActions = KeyboardActions(onDone = { submitLogin() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_password_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val next = !rememberPassword
                                                rememberPassword = next
                                                if (next) rememberEmail = true
                                            }
                                            .padding(end = 8.dp)
                                            .testTag("remember_password_row")
                                    ) {
                                        Checkbox(
                                            checked = rememberPassword,
                                            onCheckedChange = { next ->
                                                rememberPassword = next
                                                if (next) rememberEmail = true
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = PineGreen),
                                            modifier = Modifier.testTag("remember_password_checkbox")
                                        )
                                        Text(
                                            text = stringResource(R.string.remember_password),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Slate600
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val next = !rememberEmail
                                                rememberEmail = next
                                                if (!next) rememberPassword = false
                                            }
                                            .padding(end = 8.dp)
                                            .testTag("remember_email_row")
                                    ) {
                                        Checkbox(
                                            checked = rememberEmail,
                                            onCheckedChange = { next ->
                                                rememberEmail = next
                                                if (!next) rememberPassword = false
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = PineGreen),
                                            modifier = Modifier.testTag("remember_email_checkbox")
                                        )
                                        Text(
                                            text = stringResource(R.string.remember_email),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Slate600
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = { showForgotHelp = !showForgotHelp },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = null,
                                        tint = ChristmasRed,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.forgot_password),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChristmasRed
                                    )
                                }
                            }

                            AnimatedVisibility(visible = showForgotHelp) {
                                Surface(
                                    color = Slate50,
                                    border = BorderStroke(1.dp, Slate200),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.forgot_password_help),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate600,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (!displayedError.isNullOrBlank()) {
                                Spacer(Modifier.height(10.dp))
                                FeedbackBanner(FeedbackMessage(displayedError, isError = true))
                            }

                            Spacer(Modifier.height(16.dp))

                            Button(
                                onClick = { submitLogin() },
                                enabled = !loading,
                                colors = ButtonDefaults.buttonColors(containerColor = ChristmasRed),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("login_submit_button")
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(stringResource(R.string.signing_in))
                                } else {
                                    Text(stringResource(R.string.sign_in_button), fontWeight = FontWeight.SemiBold)
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            HorizontalDivider(color = Slate100)
                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = PineGreen,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.authorized_staff),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500
                                    )
                                }

                                TextButton(
                                    onClick = { showConfig = !showConfig },
                                    modifier = Modifier.testTag("toggle_connection_settings")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = null,
                                        tint = Slate600,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (showConfig) stringResource(R.string.hide_connection) else stringResource(R.string.connection_settings),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Slate600
                                    )
                                }
                            }

                            AnimatedVisibility(visible = showConfig) {
                                Surface(
                                    color = Slate50,
                                    border = BorderStroke(1.dp, Slate200),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = supabaseUrl,
                                            onValueChange = { supabaseUrl = it },
                                            label = { Text("Project URL") },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = supabaseKey,
                                            onValueChange = { supabaseKey = it },
                                            label = { Text("Anon / Publishable Key") },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (!configMsg.isNullOrBlank()) {
                                            Text(
                                                text = configMsg!!,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PineGreenDark
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    if (supabaseUrl.isBlank() || supabaseKey.isBlank()) {
                                                        configMsg = "Both URL and Publishable Key are required."
                                                    } else {
                                                        onApplyConfig(supabaseUrl, supabaseKey) { msg -> configMsg = msg }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Slate800),
                                                modifier = Modifier.height(40.dp)
                                            ) {
                                                Text("Apply Config", fontSize = 12.sp)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    onResetConfig { msg -> configMsg = msg }
                                                },
                                                modifier = Modifier.height(40.dp)
                                            ) {
                                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Reset", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
