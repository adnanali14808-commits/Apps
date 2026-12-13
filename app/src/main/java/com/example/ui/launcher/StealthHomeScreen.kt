package com.example.ui.launcher

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.VaultMode
import com.example.data.repository.InstalledAppItem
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
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StealthHomeScreen(
    state: LauncherUiState,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onOpenVault: () -> Unit,
    onOpenModeSwitch: () -> Unit,
    onPanicSwitch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var currentTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val timeString = remember(currentTimeMs / 60_000L) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(currentTimeMs))
    }
    val dateString = remember(currentTimeMs / 60_000L) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(currentTimeMs))
    }

    val filteredApps = remember(state.visibleApps, state.searchQuery) {
        if (state.searchQuery.isBlank()) {
            state.visibleApps
        } else {
            state.visibleApps.filter {
                it.appName.contains(state.searchQuery, ignoreCase = true)
            }
        }
    }

    // Subtle visual "Mahool" accent color per mode — completely inconspicuous to outsiders
    val modeAccent = when (state.activeMode) {
        VaultMode.MODE_1_FULL -> NeonEmerald
        VaultMode.MODE_2_GUEST -> CyberCyan
        VaultMode.MODE_3_PRIVACY -> ElectricAmber
    }
    val isFullOwnerMode = state.activeMode == VaultMode.MODE_1_FULL

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            modeAccent.copy(alpha = 0.09f),
                            CyberCyan.copy(alpha = 0.03f),
                            ObsidianBlack
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.12f),
                        radius = size.maxDimension * 0.65f
                    )
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("stealth_home_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
        ) {
            // Top Clock (Long-press clock in any mode opens 3-Mode Gateway silently)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {},
                            onDoubleClick = {
                                if (isFullOwnerMode) {
                                    onPanicSwitch()
                                }
                            },
                            onLongClick = onOpenModeSwitch
                        )
                        .padding(vertical = 2.dp, horizontal = 4.dp)
                        .testTag("launcher_clock_trigger")
                ) {
                    Text(
                        text = timeString,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        letterSpacing = 1.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(modeAccent)
                        )
                        Text(
                            text = dateString.uppercase(Locale.getDefault()),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = modeAccent,
                            letterSpacing = 1.5.sp
                        )
                    }
                }

                // In Mode 1 (Full Owner), show convenient Vault trigger button.
                // In Mode 2 & Mode 3, hide the Vault trigger completely for zero trace!
                if (isFullOwnerMode) {
                    IconButton(
                        onClick = onOpenVault,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ObsidianSurface.copy(alpha = 0.85f))
                            .border(1.dp, NeonEmerald.copy(alpha = 0.45f), CircleShape)
                            .testTag("launcher_vault_trigger")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = "Open Aegis Vault",
                            tint = NeonEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Quick App Search Bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = {
                    Text(
                        text = "Search apps...",
                        color = TextTertiary,
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = onClearSearch) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = modeAccent,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = ObsidianSurface.copy(alpha = 0.9f),
                    unfocusedContainerColor = ObsidianSurface.copy(alpha = 0.75f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .testTag("launcher_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Main Visible Apps Grid
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    state.isLoading -> {
                        CircularProgressIndicator(
                            color = modeAccent,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    filteredApps.isEmpty() -> {
                        Text(
                            text = if (state.searchQuery.isNotBlank()) {
                                "No apps matching '${state.searchQuery}'"
                            } else {
                                "No visible apps installed"
                            },
                            color = TextSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 84.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("launcher_apps_grid")
                        ) {
                            items(filteredApps, key = { it.packageName }) { app ->
                                LauncherAppTile(
                                    app = app,
                                    onLaunch = { onLaunchApp(app.packageName) },
                                    onOpenInfo = { onOpenAppInfo(app.packageName) }
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Dock Bar
            if (state.dockApps.isNotEmpty() || isFullOwnerMode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(ObsidianSurface.copy(alpha = 0.92f))
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.dockApps.forEach { app ->
                            DockAppItem(
                                app = app,
                                onClick = { onLaunchApp(app.packageName) }
                            )
                        }

                        // Dedicated Vault Lock Dock Shortcut ONLY in Mode 1 (Full Owner)
                        if (isFullOwnerMode) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onOpenVault)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("dock_vault_shortcut")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(NeonEmerald.copy(alpha = 0.16f))
                                        .border(1.dp, NeonEmerald.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Security,
                                        contentDescription = "Aegis Vault",
                                        tint = NeonEmerald,
                                        modifier = Modifier.size(24.dp)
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LauncherAppTile(
    app: InstalledAppItem,
    onLaunch: () -> Unit,
    onOpenInfo: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Box(contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    onClick = onLaunch,
                    onLongClick = { showMenu = true }
                )
                .padding(vertical = 6.dp, horizontal = 4.dp)
                .testTag("launcher_app_${app.packageName}"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder.copy(alpha = 0.7f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (app.iconBitmap != null) {
                    Image(
                        bitmap = app.iconBitmap.asImageBitmap(),
                        contentDescription = app.appName,
                        modifier = Modifier.size(44.dp)
                    )
                } else {
                    Text(
                        text = app.appName.take(1).uppercase(),
                        color = CyberCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = app.appName,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            modifier = Modifier
                .background(ObsidianSurfaceVariant)
                .border(1.dp, ObsidianBorder)
        ) {
            DropdownMenuItem(
                text = { Text("Open ${app.appName}", color = TextPrimary) },
                leadingIcon = {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = NeonEmerald)
                },
                onClick = {
                    showMenu = false
                    onLaunch()
                }
            )
            DropdownMenuItem(
                text = { Text("App Info", color = TextPrimary) },
                leadingIcon = {
                    Icon(Icons.Default.Info, contentDescription = null, tint = CyberCyan)
                },
                onClick = {
                    showMenu = false
                    onOpenInfo()
                }
            )
        }
    }
}

@Composable
private fun DockAppItem(
    app: InstalledAppItem,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceVariant)
            .border(1.dp, ObsidianBorder.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("dock_app_${app.packageName}"),
        contentAlignment = Alignment.Center
    ) {
        if (app.iconBitmap != null) {
            Image(
                bitmap = app.iconBitmap.asImageBitmap(),
                contentDescription = app.appName,
                modifier = Modifier.size(38.dp)
            )
        } else {
            Text(
                text = app.appName.take(1).uppercase(),
                color = CyberCyan,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        }
    }
}
