package com.example.ui.dashboard

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.HiddenAppEntity
import com.example.data.db.SecretNoteEntity
import com.example.data.db.VaultMediaEntity
import com.example.data.model.AuthMethodType
import com.example.data.model.VaultMode
import com.example.data.repository.InstalledAppItem
import com.example.data.security.ShieldPermissionsState
import com.example.ui.settings.VaultSettingsDialog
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
import com.example.ui.viewmodel.AegisUiState
import com.example.ui.viewmodel.VaultTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultDashboardScreen(
    state: AegisUiState,
    onSelectTab: (VaultTab) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onLockVault: () -> Unit,
    onPanicSwitch: () -> Unit = {},
    // App actions
    onOpenAppPicker: () -> Unit,
    onDismissAppPicker: () -> Unit,
    onImportApp: (InstalledAppItem) -> Unit,
    onLaunchApp: (HiddenAppEntity) -> Unit,
    onUnhideApp: (HiddenAppEntity) -> Unit,
    onToggleConcealment: (HiddenAppEntity, Boolean) -> Unit,
    onToggleHideInMode2: (HiddenAppEntity, Boolean) -> Unit = { _, _ -> },
    onToggleHideInMode3: (HiddenAppEntity, Boolean) -> Unit = { _, _ -> },
    onOpenConcealmentGuidance: (HiddenAppEntity) -> Unit,
    onDismissConcealmentGuidance: () -> Unit,
    onOpenSystemSettings: (String) -> Unit,
    onOpenSystemUninstall: (String) -> Unit,
    getAppIcon: (String) -> Bitmap?,
    // Note actions
    onOpenNoteEditor: (SecretNoteEntity?) -> Unit,
    onDismissNoteEditor: () -> Unit,
    onSaveNote: (String?, String, String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    // Media actions
    onSelectMedia: (VaultMediaEntity?) -> Unit,
    onAddMedia: (String, String, String, Long) -> Unit,
    onDeleteMedia: (String) -> Unit,
    // Alerts actions
    onDeleteMissedAlert: (String) -> Unit = {},
    onClearAllMissedAlerts: () -> Unit = {},
    onClearFeedback: () -> Unit,
    // Permissions & Launcher actions
    onRequestUsageStats: () -> Unit = {},
    onRequestOverlay: () -> Unit = {},
    onRequestAccessibility: () -> Unit = {},
    onRequestNotificationListener: () -> Unit = {},
    onRequestIgnoreBattery: () -> Unit = {},
    getDefaultLauncherIntent: () -> Intent = { Intent() },
    onOpenHomeLauncherSettings: () -> Unit = {},
    onRefreshPermissions: () -> Unit = {},
    // Settings & 3-Mode actions
    onOpenSettings: () -> Unit = {},
    onDismissSettings: () -> Unit = {},
    onSaveModeCredential: (VaultMode, AuthMethodType, String) -> String? = { _, _, _ -> null },
    onRemoveModeCredential: (VaultMode, AuthMethodType) -> Unit = { _, _ -> },
    onToggleGatewayEnabled: (Boolean) -> Unit = {},
    onSwitchActiveMode: (VaultMode) -> Unit = {},
    onResetAllSecurity: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isSearchExpanded by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val defaultLauncherPrompt = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshPermissions()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAddMedia(
                uri.toString(),
                "Vault Photo ${System.currentTimeMillis() % 10000}",
                "image/jpeg",
                0L
            )
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        containerColor = ObsidianBlack,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(16.dp)
            )
        },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Brand Icon
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(NeonEmerald.copy(alpha = 0.15f))
                            .border(1.dp, NeonEmerald, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = NeonEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AEGIS VAULT",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = when (state.currentTab) {
                                VaultTab.APPS -> "${state.hiddenApps.size} Hidden Apps"
                                VaultTab.MEDIA -> "${state.vaultMedia.size} Private Media"
                                VaultTab.NOTES -> "${state.secretNotes.size} Encrypted Notes"
                                VaultTab.ALERTS -> "${state.missedNotifications.size} Quarantined Alerts"
                            },
                            fontSize = 11.sp,
                            color = CyberCyan
                        )
                    }

                    // Search Toggle
                    IconButton(
                        onClick = {
                            isSearchExpanded = !isSearchExpanded
                            if (!isSearchExpanded) {
                                onSearchQueryChanged("")
                            }
                        },
                        modifier = Modifier.testTag("search_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isSearchExpanded) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Search",
                            tint = if (isSearchExpanded) NeonEmerald else TextSecondary
                        )
                    }

                    // 1-Tap Panic Safe Mode Switch
                    IconButton(
                        onClick = onPanicSwitch,
                        modifier = Modifier.testTag("panic_mode_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ObsidianSurfaceVariant)
                                .border(1.dp, ElectricAmber.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FlashOn,
                                contentDescription = "Instant Panic Safe Mode",
                                tint = ElectricAmber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Vault Settings Button
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("vault_settings_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ObsidianSurfaceVariant)
                                .border(1.dp, CyberCyan.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Vault Settings",
                                tint = CyberCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Quick Re-Lock Button
                    IconButton(
                        onClick = onLockVault,
                        modifier = Modifier.testTag("lock_vault_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ObsidianSurfaceVariant)
                                .border(1.dp, CrimsonAlert.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Lock Vault",
                                tint = CrimsonAlert,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Expandable Search Bar
                AnimatedVisibility(
                    visible = isSearchExpanded,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChanged,
                            placeholder = { Text("Filter items in vault...", color = TextTertiary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonEmerald,
                                unfocusedBorderColor = ObsidianBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedContainerColor = ObsidianSurfaceVariant,
                                unfocusedContainerColor = ObsidianSurfaceVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_search_input"),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = ObsidianSurface,
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = ObsidianBorder,
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    )
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .navigationBarsPadding()
                    .testTag("dashboard_nav_bar")
            ) {
                // Apps Tab
                NavigationBarItem(
                    selected = state.currentTab == VaultTab.APPS,
                    onClick = { onSelectTab(VaultTab.APPS) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (state.hiddenApps.isNotEmpty()) {
                                    Badge(
                                        containerColor = NeonEmerald,
                                        contentColor = ObsidianBlack
                                    ) {
                                        Text("${state.hiddenApps.size}")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Apps, contentDescription = "Hidden Apps")
                        }
                    },
                    label = { Text("Apps", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ObsidianBlack,
                        selectedTextColor = NeonEmerald,
                        indicatorColor = NeonEmerald,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("tab_apps")
                )

                // Media Tab
                NavigationBarItem(
                    selected = state.currentTab == VaultTab.MEDIA,
                    onClick = { onSelectTab(VaultTab.MEDIA) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (state.vaultMedia.isNotEmpty()) {
                                    Badge(
                                        containerColor = ElectricAmber,
                                        contentColor = ObsidianBlack
                                    ) {
                                        Text("${state.vaultMedia.size}")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Private Media")
                        }
                    },
                    label = { Text("Media", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ObsidianBlack,
                        selectedTextColor = ElectricAmber,
                        indicatorColor = ElectricAmber,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("tab_media")
                )

                // Notes Tab
                NavigationBarItem(
                    selected = state.currentTab == VaultTab.NOTES,
                    onClick = { onSelectTab(VaultTab.NOTES) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (state.secretNotes.isNotEmpty()) {
                                    Badge(
                                        containerColor = CyberCyan,
                                        contentColor = ObsidianBlack
                                    ) {
                                        Text("${state.secretNotes.size}")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Description, contentDescription = "Secret Notes")
                        }
                    },
                    label = { Text("Notes", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ObsidianBlack,
                        selectedTextColor = CyberCyan,
                        indicatorColor = CyberCyan,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("tab_notes")
                )

                // Alerts Quarantine Tab
                NavigationBarItem(
                    selected = state.currentTab == VaultTab.ALERTS,
                    onClick = { onSelectTab(VaultTab.ALERTS) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (state.missedNotifications.isNotEmpty()) {
                                    Badge(
                                        containerColor = CrimsonAlert,
                                        contentColor = TextPrimary
                                    ) {
                                        Text("${state.missedNotifications.size}")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = "Quarantined Alerts")
                        }
                    },
                    label = { Text("Alerts", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ObsidianBlack,
                        selectedTextColor = CrimsonAlert,
                        indicatorColor = CrimsonAlert,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("tab_alerts")
                )
            }
        },
        floatingActionButton = {
            if (state.currentTab != VaultTab.ALERTS) {
                FloatingActionButton(
                    onClick = {
                        when (state.currentTab) {
                            VaultTab.APPS -> onOpenAppPicker()
                            VaultTab.MEDIA -> {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                            VaultTab.NOTES -> onOpenNoteEditor(null)
                            VaultTab.ALERTS -> {}
                        }
                    },
                    containerColor = when (state.currentTab) {
                        VaultTab.APPS -> NeonEmerald
                        VaultTab.MEDIA -> ElectricAmber
                        VaultTab.NOTES -> CyberCyan
                        VaultTab.ALERTS -> CrimsonAlert
                    },
                    contentColor = ObsidianBlack,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(60.dp)
                        .testTag("add_app_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Item",
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.currentTab) {
                VaultTab.APPS -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        StealthLauncherBanner(
                            isDefaultLauncher = state.shieldPermissions.isDefaultLauncher,
                            onActivateLauncher = {
                                defaultLauncherPrompt.launch(getDefaultLauncherIntent())
                            },
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                        )
                        ThreeModeStatusBanner(
                            hasMode2 = state.securityConfig.mode2.hasAnyCredential,
                            hasMode3 = state.securityConfig.mode3.hasAnyCredential,
                            isGatewayEnabled = state.securityConfig.isGatewayEnabled,
                            onOpenSettings = onOpenSettings,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                        )
                        ShieldPermissionsBanner(
                            permissionsState = state.shieldPermissions,
                            onRequestAccessibility = onRequestAccessibility,
                            onRequestOverlay = onRequestOverlay,
                            onRequestNotificationListener = onRequestNotificationListener,
                            onRequestIgnoreBattery = onRequestIgnoreBattery,
                            onRequestUsageStats = onRequestUsageStats,
                            onRequestPostNotifications = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        HiddenAppsView(
                            hiddenApps = state.hiddenApps,
                            searchQuery = state.searchQuery,
                            isDefaultLauncher = state.shieldPermissions.isDefaultLauncher,
                            getAppIcon = getAppIcon,
                            onLaunchApp = onLaunchApp,
                            onOpenConcealmentGuidance = onOpenConcealmentGuidance,
                            onUnhideApp = onUnhideApp,
                            onToggleHideInMode2 = onToggleHideInMode2,
                            onToggleHideInMode3 = onToggleHideInMode3,
                            onOpenAppPicker = onOpenAppPicker,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                VaultTab.MEDIA -> {
                    PrivateMediaView(
                        mediaList = state.vaultMedia,
                        selectedMedia = state.selectedMedia,
                        onSelectMedia = onSelectMedia,
                        onAddMedia = onAddMedia,
                        onDeleteMedia = onDeleteMedia
                    )
                }
                VaultTab.NOTES -> {
                    SecretNotesView(
                        notes = state.secretNotes,
                        searchQuery = state.searchQuery,
                        onOpenEditor = onOpenNoteEditor,
                        onDeleteNote = onDeleteNote
                    )
                }
                VaultTab.ALERTS -> {
                    MissedAlertsView(
                        alerts = state.missedNotifications,
                        searchQuery = state.searchQuery,
                        isNotificationGuardEnabled = state.shieldPermissions.hasNotificationListener,
                        onRequestNotificationListener = onRequestNotificationListener,
                        onDeleteAlert = onDeleteMissedAlert,
                        onClearAllAlerts = onClearAllMissedAlerts
                    )
                }
            }
        }

        // App Picker Bottom Sheet
        if (state.isAppPickerOpen) {
            val hiddenSet = remember(state.hiddenApps) {
                state.hiddenApps.map { it.packageName }.toSet()
            }
            AppPickerSheet(
                installedApps = state.installedApps,
                hiddenPackageNames = hiddenSet,
                isLoading = state.isScanningApps,
                onImportApp = onImportApp,
                onDismiss = onDismissAppPicker
            )
        }

        // Concealment Guidance Dialog
        if (state.selectedAppForConcealment != null) {
            ConcealmentGuidanceDialog(
                app = state.selectedAppForConcealment,
                isDefaultLauncher = state.shieldPermissions.isDefaultLauncher,
                onActivateStealthLauncher = {
                    defaultLauncherPrompt.launch(getDefaultLauncherIntent())
                },
                onOpenSystemSettings = onOpenSystemSettings,
                onOpenUninstall = onOpenSystemUninstall,
                onToggleConcealment = { isConcealed ->
                    onToggleConcealment(state.selectedAppForConcealment, isConcealed)
                },
                onDismiss = onDismissConcealmentGuidance
            )
        }

        // Note Editor Dialog
        if (state.isNoteEditorOpen) {
            NoteEditorDialog(
                note = state.editingNote,
                onSave = onSaveNote,
                onDismiss = onDismissNoteEditor
            )
        }

        // Vault Security Settings Dialog
        if (state.isSettingsOpen) {
            VaultSettingsDialog(
                securityConfig = state.securityConfig,
                isDefaultLauncher = state.shieldPermissions.isDefaultLauncher,
                onRequestDefaultLauncher = {
                    defaultLauncherPrompt.launch(getDefaultLauncherIntent())
                },
                onOpenHomeLauncherSettings = onOpenHomeLauncherSettings,
                onSaveModeCredential = onSaveModeCredential,
                onRemoveModeCredential = onRemoveModeCredential,
                onToggleGatewayEnabled = onToggleGatewayEnabled,
                onSwitchActiveMode = onSwitchActiveMode,
                onResetAllSecurity = onResetAllSecurity,
                onDismiss = onDismissSettings
            )
        }
    }
}

@Composable
fun ThreeModeStatusBanner(
    hasMode2: Boolean,
    hasMode3: Boolean,
    isGatewayEnabled: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuredCount = 1 + (if (hasMode2) 1 else 0) + (if (hasMode3) 1 else 0)
    val isAllReady = hasMode2 && hasMode3 && isGatewayEnabled

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isAllReady) NeonEmerald.copy(alpha = 0.1f) else ObsidianSurface)
            .border(
                1.dp,
                if (isAllReady) NeonEmerald.copy(alpha = 0.45f) else ElectricAmber.copy(alpha = 0.55f),
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("three_mode_status_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "3-MODE GATEWAY • $configuredCount/3 CODES SET",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isAllReady) NeonEmerald else ElectricAmber,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = if (isAllReady) {
                        "Double-tap clock or tap ⚡ above for instant Panic Mode 2"
                    } else {
                        "Configure Mode 2 & Mode 3 codes in Settings to unlock 3 environments"
                    },
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            }

            if (!isAllReady) {
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricAmber,
                        contentColor = ObsidianBlack
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("btn_setup_3_modes")
                ) {
                    Text("Set Codes", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StealthLauncherBanner(
    isDefaultLauncher: Boolean,
    onActivateLauncher: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isDefaultLauncher) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CyberCyan.copy(alpha = 0.12f))
                .border(1.dp, CyberCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("stealth_launcher_active_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = null,
                    tint = CyberCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "STEALTH LAUNCHER ACTIVE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CyberCyan,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Icons hidden from Home",
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            }
        }
    } else {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, CyberCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .testTag("stealth_launcher_prompt_card"),
            colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(CyberCyan.copy(alpha = 0.15f))
                        .border(1.dp, CyberCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null,
                        tint = CyberCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hide Icons From Home Screen",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Set Aegis Home as default launcher to remove hidden apps completely.",
                        fontSize = 11.sp,
                        color = TextSecondary,
                        lineHeight = 14.sp
                    )
                }

                Button(
                    onClick = onActivateLauncher,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberCyan,
                        contentColor = ObsidianBlack
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("btn_set_default_launcher")
                ) {
                    Text(
                        text = "Enable",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun ShieldPermissionsBanner(
    permissionsState: ShieldPermissionsState,
    onRequestAccessibility: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotificationListener: () -> Unit,
    onRequestIgnoreBattery: () -> Unit,
    onRequestUsageStats: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allDeepShieldsReady = permissionsState.hasAccessibility &&
        permissionsState.hasOverlay &&
        permissionsState.hasNotificationListener &&
        permissionsState.isBatteryUnrestricted &&
        permissionsState.hasPostNotifications

    var isExpanded by remember(allDeepShieldsReady) { mutableStateOf(!allDeepShieldsReady) }

    val readyCount = listOf(
        permissionsState.hasAccessibility || permissionsState.hasUsageStats,
        permissionsState.hasOverlay,
        permissionsState.hasNotificationListener,
        permissionsState.isBatteryUnrestricted,
        permissionsState.hasPostNotifications
    ).count { it }

    if (allDeepShieldsReady) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(NeonEmerald.copy(alpha = 0.12f))
                .border(1.dp, NeonEmerald.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("shield_active_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NeonEmerald)
                )
                Text(
                    text = "DEEP PRIVACY SHIELD ARMED",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeonEmerald,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "0ms Lock • Notif Guard • Reboot Auto",
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            }
        }
    } else {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, ElectricAmber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                .testTag("shield_permission_prompt_card"),
            colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isExpanded = !isExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = ElectricAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Deep Privacy Shield ($readyCount/5 Ready)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = TextSecondary
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Enable 0ms Accessibility Shield, Notification Guard & Unrestricted Battery for instant lock & reliable reboot auto-start.",
                            fontSize = 11.sp,
                            color = TextSecondary,
                            lineHeight = 15.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShieldActionButton(
                                label = if (permissionsState.hasAccessibility) "✓ 0ms Shield" else "1. 0ms Shield",
                                granted = permissionsState.hasAccessibility,
                                onClick = onRequestAccessibility,
                                testTag = "btn_grant_accessibility",
                                modifier = Modifier.weight(1f)
                            )
                            ShieldActionButton(
                                label = if (permissionsState.hasNotificationListener) "✓ Notif Guard" else "2. Notif Guard",
                                granted = permissionsState.hasNotificationListener,
                                onClick = onRequestNotificationListener,
                                testTag = "btn_grant_notification_listener",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShieldActionButton(
                                label = if (permissionsState.isBatteryUnrestricted) "✓ Battery Free" else "3. Battery Free",
                                granted = permissionsState.isBatteryUnrestricted,
                                onClick = onRequestIgnoreBattery,
                                testTag = "btn_grant_battery_unrestricted",
                                modifier = Modifier.weight(1f)
                            )
                            ShieldActionButton(
                                label = if (permissionsState.hasOverlay) "✓ Overlay On" else "4. Overlay",
                                granted = permissionsState.hasOverlay,
                                onClick = onRequestOverlay,
                                testTag = "btn_grant_overlay",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!permissionsState.hasUsageStats || !permissionsState.hasPostNotifications) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!permissionsState.hasUsageStats) {
                                    ShieldActionButton(
                                        label = "Usage Backup",
                                        granted = false,
                                        onClick = onRequestUsageStats,
                                        testTag = "btn_grant_usage_stats",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (!permissionsState.hasPostNotifications) {
                                    ShieldActionButton(
                                        label = "Allow Alerts",
                                        granted = false,
                                        onClick = onRequestPostNotifications,
                                        testTag = "btn_grant_post_notifications",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShieldActionButton(
    label: String,
    granted: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = !granted,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (granted) ObsidianSurfaceVariant else CyberCyan,
            contentColor = if (granted) NeonEmerald else ObsidianBlack,
            disabledContainerColor = ObsidianSurfaceVariant,
            disabledContentColor = NeonEmerald
        ),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .height(40.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
