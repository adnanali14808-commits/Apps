package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AuthMethodType
import com.example.data.model.SecurityConfig
import com.example.data.model.VaultMode
import com.example.ui.auth.PatternLockCanvas
import com.example.ui.auth.PinDotIndicator
import com.example.ui.auth.SecurityKeypad
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultSettingsDialog(
    securityConfig: SecurityConfig,
    isDefaultLauncher: Boolean = false,
    onRequestDefaultLauncher: () -> Unit = {},
    onOpenHomeLauncherSettings: () -> Unit = {},
    onSaveModeCredential: (VaultMode, AuthMethodType, String) -> String?,
    onRemoveModeCredential: (VaultMode, AuthMethodType) -> Unit,
    onToggleGatewayEnabled: (Boolean) -> Unit = {},
    onSwitchActiveMode: (VaultMode) -> Unit = {},
    onResetAllSecurity: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMode by remember { mutableStateOf(VaultMode.MODE_1_FULL) }
    var configuringTarget by remember { mutableStateOf<Pair<VaultMode, AuthMethodType>?>(null) }
    var showResetAllConfirm by remember { mutableStateOf(false) }

    val selectedProfile = securityConfig.profileFor(selectedMode)
    val selectedModeAccent = when (selectedMode) {
        VaultMode.MODE_1_FULL -> NeonEmerald
        VaultMode.MODE_2_GUEST -> CyberCyan
        VaultMode.MODE_3_PRIVACY -> ElectricAmber
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianBlack,
        dragHandle = null,
        modifier = Modifier.testTag("vault_settings_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(CyberCyan.copy(alpha = 0.15f))
                            .border(1.dp, CyberCyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = CyberCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "3-Mode Security Settings",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Passwords, Screen-Wake Gateway & Launcher",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ObsidianSurface)
                        .testTag("close_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Screen-Wake 3-Mode Gateway Toggle Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        1.dp,
                        if (securityConfig.isGatewayEnabled) NeonEmerald.copy(alpha = 0.5f) else ObsidianBorder,
                        RoundedCornerShape(14.dp)
                    ),
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Screen-Wake 3-Mode Gateway",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Locks into silent 3-mode gateway whenever screen turns off. Requires Overlay permission for instant wake trigger.",
                            fontSize = 11.sp,
                            color = TextSecondary,
                            lineHeight = 15.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = securityConfig.isGatewayEnabled,
                        onCheckedChange = onToggleGatewayEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = NeonEmerald,
                            checkedTrackColor = NeonEmerald.copy(alpha = 0.3f),
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = ObsidianBorder
                        ),
                        modifier = Modifier.testTag("switch_gateway_enabled")
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "3-MODE PASSWORDS (SILENT ROUTER)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = CyberCyan
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Mode Selector Tabs (Mode 1, Mode 2, Mode 3)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VaultMode.entries.forEach { mode ->
                    val isSelected = selectedMode == mode
                    val hasCode = securityConfig.profileFor(mode).hasAnyCredential
                    val tabColor = when (mode) {
                        VaultMode.MODE_1_FULL -> NeonEmerald
                        VaultMode.MODE_2_GUEST -> CyberCyan
                        VaultMode.MODE_3_PRIVACY -> ElectricAmber
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) tabColor.copy(alpha = 0.18f) else Color.Transparent)
                            .border(
                                1.dp,
                                if (isSelected) tabColor else Color.Transparent,
                                RoundedCornerShape(9.dp)
                            )
                            .clickable { selectedMode = mode }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("settings_mode_tab_${mode.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Mode ${mode.id}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) tabColor else TextPrimary
                            )
                            Text(
                                text = if (hasCode) mode.shortLabel else "Not Set",
                                fontSize = 10.sp,
                                color = if (hasCode) tabColor.copy(alpha = 0.85f) else TextTertiary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Selected Mode Description Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurfaceVariant)
                    .border(1.dp, selectedModeAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedMode.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = selectedModeAccent
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = selectedMode.description,
                            fontSize = 11.sp,
                            color = TextSecondary,
                            lineHeight = 15.sp
                        )
                    }

                    if (selectedMode != VaultMode.MODE_1_FULL && selectedProfile.hasAnyCredential) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onSwitchActiveMode(selectedMode) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = selectedModeAccent,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("btn_enter_mode_${selectedMode.id}")
                        ) {
                            Text("Enter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Method 1: PIN
            MethodConfigRow(
                method = AuthMethodType.PIN,
                icon = Icons.Default.Dialpad,
                isConfigured = selectedProfile.pin.isConfigured,
                canRemove = selectedProfile.pin.isConfigured &&
                    (selectedMode != VaultMode.MODE_1_FULL || selectedProfile.configuredMethods.size > 1),
                accentColor = selectedModeAccent,
                onConfigure = { configuringTarget = selectedMode to AuthMethodType.PIN },
                onRemove = { onRemoveModeCredential(selectedMode, AuthMethodType.PIN) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Method 2: Pattern Lock
            MethodConfigRow(
                method = AuthMethodType.PATTERN,
                icon = Icons.Default.Gesture,
                isConfigured = selectedProfile.pattern.isConfigured,
                canRemove = selectedProfile.pattern.isConfigured &&
                    (selectedMode != VaultMode.MODE_1_FULL || selectedProfile.configuredMethods.size > 1),
                accentColor = selectedModeAccent,
                onConfigure = { configuringTarget = selectedMode to AuthMethodType.PATTERN },
                onRemove = { onRemoveModeCredential(selectedMode, AuthMethodType.PATTERN) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Method 3: Password
            MethodConfigRow(
                method = AuthMethodType.PASSWORD,
                icon = Icons.Default.Password,
                isConfigured = selectedProfile.password.isConfigured,
                canRemove = selectedProfile.password.isConfigured &&
                    (selectedMode != VaultMode.MODE_1_FULL || selectedProfile.configuredMethods.size > 1),
                accentColor = selectedModeAccent,
                onConfigure = { configuringTarget = selectedMode to AuthMethodType.PASSWORD },
                onRemove = { onRemoveModeCredential(selectedMode, AuthMethodType.PASSWORD) }
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "STEALTH HOME LAUNCHER",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = NeonEmerald
            )

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        1.dp,
                        if (isDefaultLauncher) NeonEmerald.copy(alpha = 0.5f) else ObsidianBorder,
                        RoundedCornerShape(14.dp)
                    ),
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isDefaultLauncher) NeonEmerald.copy(alpha = 0.15f) else ObsidianSurfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (isDefaultLauncher) NeonEmerald else ObsidianBorder,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = null,
                                tint = if (isDefaultLauncher) NeonEmerald else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isDefaultLauncher) "Aegis Home Active" else "Use Aegis Home Launcher",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = if (isDefaultLauncher) {
                                    "Mode 2 & 3 hidden apps are completely removed from Home & App Drawer."
                                } else {
                                    "Set as default Home app to genuinely hide app icons in Mode 2 & 3."
                                },
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isDefaultLauncher) {
                                onOpenHomeLauncherSettings()
                            } else {
                                onRequestDefaultLauncher()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDefaultLauncher) ObsidianSurfaceVariant else NeonEmerald,
                            contentColor = if (isDefaultLauncher) CyberCyan else ObsidianBlack
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_settings_default_launcher")
                    ) {
                        Text(
                            text = if (isDefaultLauncher) "Switch Default Home App" else "Enable Stealth Home Launcher",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "DANGER ZONE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = CrimsonAlert
            )

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, CrimsonAlert.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockReset,
                            contentDescription = null,
                            tint = CrimsonAlert,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Reset Master Security",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }

                    Text(
                        text = "Erases all Mode 1, Mode 2, and Mode 3 credentials so you can run the setup wizard fresh.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        lineHeight = 16.sp
                    )

                    Button(
                        onClick = { showResetAllConfirm = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonAlert.copy(alpha = 0.2f),
                            contentColor = CrimsonAlert
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_reset_all_security")
                    ) {
                        Text("Reset & Set Up New Credentials", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }

        // Sub-dialog: Configure specific mode & method
        if (configuringTarget != null) {
            val (targetMode, targetMethod) = configuringTarget!!
            CredentialConfigureModal(
                mode = targetMode,
                method = targetMethod,
                onSave = { credential ->
                    val err = onSaveModeCredential(targetMode, targetMethod, credential)
                    if (err == null) {
                        configuringTarget = null
                    }
                    err
                },
                onDismiss = { configuringTarget = null }
            )
        }

        // Reset Confirmation Dialog
        if (showResetAllConfirm) {
            AlertDialog(
                onDismissRequest = { showResetAllConfirm = false },
                containerColor = ObsidianSurface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp)),
                title = {
                    Text(
                        text = "Reset All Security Credentials?",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                text = {
                    Text(
                        text = "Are you sure? This will clear all Mode 1, 2, and 3 credentials and prompt you to establish new ones.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showResetAllConfirm = false
                            onDismiss()
                            onResetAllSecurity()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonAlert,
                            contentColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Yes, Reset Everything", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetAllConfirm = false }) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun MethodConfigRow(
    method: AuthMethodType,
    icon: ImageVector,
    isConfigured: Boolean,
    canRemove: Boolean,
    accentColor: Color,
    onConfigure: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, if (isConfigured) accentColor.copy(alpha = 0.45f) else ObsidianBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isConfigured) accentColor.copy(alpha = 0.15f) else ObsidianSurfaceVariant)
                    .border(1.dp, if (isConfigured) accentColor else ObsidianBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isConfigured) accentColor else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = method.label,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isConfigured) accentColor.copy(alpha = 0.15f) else ObsidianSurfaceVariant
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isConfigured) "ACTIVE" else "NOT SET",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isConfigured) accentColor else TextTertiary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = method.description,
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove method",
                            tint = CrimsonAlert,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Button(
                    onClick = onConfigure,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isConfigured) ObsidianSurfaceVariant else accentColor,
                        contentColor = if (isConfigured) CyberCyan else ObsidianBlack
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(
                        text = if (isConfigured) "Change" else "Set Up",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun CredentialConfigureModal(
    mode: VaultMode,
    method: AuthMethodType,
    onSave: (String) -> String?,
    onDismiss: () -> Unit
) {
    var step by remember { mutableStateOf(1) } // 1: input, 2: confirm
    var firstInput by remember { mutableStateOf("") }
    var secondInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp))
            .testTag("credential_configure_modal"),
        title = {
            Column {
                Text(
                    text = "${mode.shortLabel}: ${if (step == 1) "Set" else "Confirm"} ${method.label}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = if (step == 1) {
                        when (method) {
                            AuthMethodType.PIN -> "Enter 4 to 8 unique digits for ${mode.title}"
                            AuthMethodType.PATTERN -> "Draw a unique 3x3 pattern for ${mode.title}"
                            AuthMethodType.PASSWORD -> "Enter at least 6 unique characters"
                        }
                    } else "Re-enter to verify",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        fontSize = 12.sp,
                        color = CrimsonAlert,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                when (method) {
                    AuthMethodType.PIN -> {
                        val currentText = if (step == 1) firstInput else secondInput
                        PinDotIndicator(
                            pinLength = currentText.length,
                            maxDigits = 8,
                            isError = errorMessage != null
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SecurityKeypad(
                            showConfirmButton = currentText.length >= 4,
                            onDigitClick = { digit ->
                                if (currentText.length < 8) {
                                    if (step == 1) firstInput += digit else secondInput += digit
                                    errorMessage = null
                                }
                            },
                            onBackspaceClick = {
                                if (step == 1) {
                                    if (firstInput.isNotEmpty()) firstInput = firstInput.dropLast(1)
                                } else {
                                    if (secondInput.isNotEmpty()) secondInput = secondInput.dropLast(1)
                                }
                                errorMessage = null
                            },
                            onConfirmClick = {
                                if (step == 1) {
                                    if (firstInput.length < 4) {
                                        errorMessage = "PIN must be 4 to 8 digits"
                                    } else {
                                        step = 2
                                        errorMessage = null
                                    }
                                } else {
                                    if (firstInput == secondInput) {
                                        val collisionErr = onSave(firstInput)
                                        if (collisionErr != null) {
                                            errorMessage = collisionErr
                                            firstInput = ""
                                            secondInput = ""
                                            step = 1
                                        }
                                    } else {
                                        errorMessage = "PINs do not match. Try again."
                                        secondInput = ""
                                    }
                                }
                            }
                        )
                    }

                    AuthMethodType.PATTERN -> {
                        PatternLockCanvas(
                            isError = errorMessage != null,
                            onPatternComplete = { pattern ->
                                if (step == 1) {
                                    if (pattern.split("-").filter { it.isNotBlank() }.size < 4) {
                                        errorMessage = "Connect at least 4 dots"
                                    } else {
                                        firstInput = pattern
                                        step = 2
                                        errorMessage = null
                                    }
                                } else {
                                    if (firstInput == pattern) {
                                        val collisionErr = onSave(firstInput)
                                        if (collisionErr != null) {
                                            errorMessage = collisionErr
                                            firstInput = ""
                                            step = 1
                                        }
                                    } else {
                                        errorMessage = "Patterns do not match. Try again."
                                    }
                                }
                            }
                        )
                    }

                    AuthMethodType.PASSWORD -> {
                        val currentVal = if (step == 1) firstInput else secondInput
                        OutlinedTextField(
                            value = currentVal,
                            onValueChange = {
                                if (step == 1) firstInput = it else secondInput = it
                                errorMessage = null
                            },
                            label = { Text(if (step == 1) "Enter Password" else "Confirm Password") },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = TextSecondary
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonEmerald,
                                unfocusedBorderColor = ObsidianBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedContainerColor = ObsidianSurfaceVariant,
                                unfocusedContainerColor = ObsidianSurfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                if (step == 1) {
                                    if (firstInput.length < 6) {
                                        errorMessage = "Password must be at least 6 characters"
                                    } else {
                                        step = 2
                                        errorMessage = null
                                    }
                                } else {
                                    if (firstInput == secondInput) {
                                        val collisionErr = onSave(firstInput)
                                        if (collisionErr != null) {
                                            errorMessage = collisionErr
                                            firstInput = ""
                                            secondInput = ""
                                            step = 1
                                        }
                                    } else {
                                        errorMessage = "Passwords do not match. Try again."
                                    }
                                }
                            },
                            enabled = currentVal.length >= 6,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonEmerald,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (step == 1) "Next: Confirm" else "Save Password", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
