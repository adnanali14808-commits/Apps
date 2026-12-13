package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AuthMethodType
import com.example.data.model.SecurityConfig
import com.example.data.model.VaultMode
import com.example.data.security.SecurityRepository
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Clean, zero-hint Silent Gateway Lock Screen.
 * Shows no mention of Mode 1/2/3 — silently routes to the environment matching the entered code.
 */
@Composable
fun SilentGatewayScreen(
    securityConfig: SecurityConfig,
    onVerifyCredential: (AuthMethodType, String) -> SecurityRepository.GatewayVerifyResult,
    onUnlockedMode: (VaultMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val configuredMethods = securityConfig.configuredMethods
    var currentMethod by remember(configuredMethods) {
        mutableStateOf(
            if (configuredMethods.contains(securityConfig.activeMethod)) securityConfig.activeMethod
            else configuredMethods.firstOrNull() ?: AuthMethodType.PIN
        )
    }
    var lockInput by remember { mutableStateOf("") }
    var lockError by remember { mutableStateOf<String?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var passwordVisible by remember { mutableStateOf(false) }

    var lockoutSeconds by remember(securityConfig.lockoutUntilMs) {
        val remaining = ((securityConfig.lockoutUntilMs - System.currentTimeMillis()) / 1000).toInt()
        mutableIntStateOf(if (remaining > 0) remaining + 1 else 0)
    }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000L)
            lockoutSeconds -= 1
            if (lockoutSeconds <= 0) {
                lockError = null
            }
        }
    }

    val currentTime = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val currentDate = remember {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
    }

    fun submit(input: String) {
        if (input.isBlank() || lockoutSeconds > 0) return
        when (val result = onVerifyCredential(currentMethod, input)) {
            is SecurityRepository.GatewayVerifyResult.Success -> {
                lockInput = ""
                lockError = null
                onUnlockedMode(result.mode)
            }
            is SecurityRepository.GatewayVerifyResult.Failed -> {
                lockInput = ""
                lockError = "Incorrect ${currentMethod.label}. ${result.attemptsLeft} attempts left."
                shakeTrigger += 1
            }
            is SecurityRepository.GatewayVerifyResult.LockedOut -> {
                lockInput = ""
                lockError = "Too many attempts. Try again later."
                lockoutSeconds = result.remainingSeconds
                shakeTrigger += 1
            }
        }
    }

    val shakeOffset = rememberShakeOffset(shakeTrigger)
    val isLockedOut = lockoutSeconds > 0

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .offset { IntOffset(shakeOffset.roundToInt(), 0) }
            .testTag("silent_gateway_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Minimal System-like Clock & Lock Header (zero suspicious branding)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Text(
                text = currentTime,
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                letterSpacing = 1.sp
            )
            Text(
                text = currentDate.uppercase(Locale.getDefault()),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CyberCyan,
                letterSpacing = 1.5.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(ObsidianSurface)
                    .border(1.5.dp, if (isLockedOut) CrimsonAlert else NeonEmerald, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Device Locked",
                    tint = if (isLockedOut) CrimsonAlert else NeonEmerald,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isLockedOut) {
                    "Wait ${lockoutSeconds}s before trying again"
                } else if (lockError != null) {
                    lockError!!
                } else {
                    "Enter ${currentMethod.label} to unlock"
                },
                fontSize = 14.sp,
                color = if (isLockedOut || lockError != null) CrimsonAlert else TextSecondary,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )

            // Silent Method Switcher (only shown if multiple methods are configured)
            if (configuredMethods.size > 1 && !isLockedOut) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianSurface)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    configuredMethods.forEach { method ->
                        val isSelected = method == currentMethod
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) CyberCyan.copy(alpha = 0.2f) else Color.Transparent)
                                .border(1.dp, if (isSelected) CyberCyan else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable {
                                    currentMethod = method
                                    lockInput = ""
                                    lockError = null
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("gateway_switch_${method.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (method) {
                                    AuthMethodType.PIN -> "PIN"
                                    AuthMethodType.PATTERN -> "Pattern"
                                    AuthMethodType.PASSWORD -> "Password"
                                },
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) CyberCyan else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Interactive Unlock Control
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentAlignment = Alignment.Center
        ) {
            when (currentMethod) {
                AuthMethodType.PIN -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PinDotIndicator(
                            pinLength = lockInput.length,
                            maxDigits = 8,
                            isError = lockError != null || isLockedOut
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        SecurityKeypad(
                            showConfirmButton = lockInput.length >= 4,
                            onDigitClick = { digit ->
                                if (!isLockedOut && lockInput.length < 8) {
                                    val updated = lockInput + digit
                                    lockInput = updated
                                    lockError = null
                                    if (updated.length == 8) {
                                        submit(updated)
                                    }
                                }
                            },
                            onBackspaceClick = {
                                if (lockInput.isNotEmpty()) {
                                    lockInput = lockInput.dropLast(1)
                                    lockError = null
                                }
                            },
                            onConfirmClick = { submit(lockInput) }
                        )
                    }
                }

                AuthMethodType.PATTERN -> {
                    PatternLockCanvas(
                        isError = lockError != null || isLockedOut,
                        onPatternComplete = { pattern -> submit(pattern) }
                    )
                }

                AuthMethodType.PASSWORD -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OutlinedTextField(
                            value = lockInput,
                            onValueChange = {
                                lockInput = it
                                lockError = null
                            },
                            label = { Text("Password") },
                            singleLine = true,
                            enabled = !isLockedOut,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submit(lockInput) }
                            ),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle visibility",
                                        tint = TextSecondary
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonEmerald,
                                unfocusedBorderColor = ObsidianBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedContainerColor = ObsidianSurface,
                                unfocusedContainerColor = ObsidianSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gateway_password_input")
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = { submit(lockInput) },
                            enabled = lockInput.isNotEmpty() && !isLockedOut,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonEmerald,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("gateway_unlock_btn")
                        ) {
                            Text("Unlock", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Protected Device Access",
                fontSize = 11.sp,
                color = TextSecondary
            )
        }
    }
}
