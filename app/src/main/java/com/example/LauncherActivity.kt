package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.auth.SilentGatewayScreen
import com.example.ui.launcher.LauncherViewModel
import com.example.ui.launcher.StealthHomeScreen
import com.example.ui.theme.AegisVaultTheme

class LauncherActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.refreshInstalledApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        registerPackageReceiver()

        setContent {
            AegisVaultTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(state.shouldShowInlineGateway) {
                    if (state.shouldShowInlineGateway) {
                        window.setFlags(
                            WindowManager.LayoutParams.FLAG_SECURE,
                            WindowManager.LayoutParams.FLAG_SECURE
                        )
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }

                BackHandler {
                    if (!state.shouldShowInlineGateway && state.searchQuery.isNotEmpty()) {
                        viewModel.clearSearch()
                    }
                    // Home launchers and locked gateways do not exit on Back press
                }

                if (state.shouldShowInlineGateway) {
                    SilentGatewayScreen(
                        securityConfig = state.securityConfig,
                        onVerifyCredential = viewModel::verifyGatewayCredential,
                        onUnlockedMode = { /* UI automatically transitions via reactive state */ }
                    )
                } else {
                    StealthHomeScreen(
                        state = state,
                        onSearchQueryChanged = viewModel::onSearchQueryChanged,
                        onClearSearch = viewModel::clearSearch,
                        onLaunchApp = viewModel::launchApp,
                        onOpenAppInfo = viewModel::openAppInfo,
                        onOpenVault = viewModel::openVault,
                        onOpenModeSwitch = viewModel::openModeSwitchGateway,
                        onPanicSwitch = viewModel::onPanicSwitch
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onLauncherResumed()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(packageChangeReceiver)
        } catch (_: Exception) {}
    }

    private fun registerPackageReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageChangeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(packageChangeReceiver, filter)
        }
    }
}
