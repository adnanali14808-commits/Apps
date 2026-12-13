package com.example.ui.launcher

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.GatewayActivity
import com.example.MainActivity
import com.example.data.db.AegisDatabase
import com.example.data.model.AuthMethodType
import com.example.data.model.SecurityConfig
import com.example.data.model.VaultMode
import com.example.data.repository.InstalledAppItem
import com.example.data.repository.PackageManagerRepository
import com.example.data.security.PermissionManager
import com.example.data.security.SecurityRepository
import com.example.service.VaultShieldService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LauncherUiState(
    val activeMode: VaultMode = VaultMode.MODE_1_FULL,
    val securityConfig: SecurityConfig = SecurityConfig(),
    val visibleApps: List<InstalledAppItem> = emptyList(),
    val dockApps: List<InstalledAppItem> = emptyList(),
    val hiddenCount: Int = 0,
    val searchQuery: String = "",
    val isLoading: Boolean = true
) {
    val shouldShowInlineGateway: Boolean
        get() = securityConfig.isSetupComplete &&
            securityConfig.isGatewayEnabled &&
            securityConfig.isGatewayLocked
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val packageManagerRepository = PackageManagerRepository(application)
    private val securityRepository = SecurityRepository.getInstance(application)
    private val permissionManager = PermissionManager(application)
    private val hiddenAppsFlow = AegisDatabase.getInstance(application).hiddenAppDao().getAllHiddenApps()

    private val installedAppsFlow = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    init {
        ensureBootProtectionActive()
        observeAppsAndMode()
        refreshInstalledApps()
    }

    private fun ensureBootProtectionActive() {
        val context = getApplication<Application>()
        securityRepository.ensureLockedOnNewBoot(context)
        val config = securityRepository.securityConfig.value
        if (config.isSetupComplete && (
                config.isGatewayEnabled ||
                    permissionManager.hasUsageStatsPermission() ||
                    permissionManager.isAccessibilityServiceEnabled()
                )
        ) {
            VaultShieldService.startService(context)
        }
    }

    fun onLauncherResumed() {
        ensureBootProtectionActive()
        refreshInstalledApps()
    }

    private fun observeAppsAndMode() {
        viewModelScope.launch {
            combine(
                installedAppsFlow,
                hiddenAppsFlow,
                securityRepository.securityConfig
            ) { installed, hidden, secConfig ->
                val selfPackage = getApplication<Application>().packageName
                val mode = secConfig.activeMode

                val hiddenPackagesForMode = when (mode) {
                    VaultMode.MODE_1_FULL -> emptySet()
                    VaultMode.MODE_2_GUEST -> {
                        hidden.filter { it.hideInMode2 }.map { it.packageName }.toSet() + selfPackage
                    }
                    VaultMode.MODE_3_PRIVACY -> {
                        hidden.filter { it.hideInMode3 }.map { it.packageName }.toSet() + selfPackage
                    }
                }

                val visible = installed.filter { !hiddenPackagesForMode.contains(it.packageName) }
                val dock = selectDockApps(visible)
                Triple(secConfig, visible, dock) to hiddenPackagesForMode.size
            }.collect { (triple, hiddenCount) ->
                val (secConfig, visible, dock) = triple
                _uiState.update { current ->
                    current.copy(
                        activeMode = secConfig.activeMode,
                        securityConfig = secConfig,
                        visibleApps = visible,
                        dockApps = dock,
                        hiddenCount = hiddenCount,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val apps = packageManagerRepository.getInstalledLaunchableApps(includeSelf = true)
            installedAppsFlow.value = apps
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearSearch() {
        _uiState.update { it.copy(searchQuery = "") }
    }

    fun verifyGatewayCredential(
        method: AuthMethodType,
        input: String
    ): SecurityRepository.GatewayVerifyResult {
        val result = securityRepository.verifyGatewayCredential(method, input)
        if (result is SecurityRepository.GatewayVerifyResult.Success) {
            if (result.mode != VaultMode.MODE_1_FULL) {
                VaultShieldService.clearAllowedSessions(getApplication())
            }
            clearSearch()
        }
        return result
    }

    fun launchApp(packageName: String) {
        val context = getApplication<Application>()
        if (packageName == context.packageName) {
            openVault()
        } else {
            packageManagerRepository.launchApp(packageName)
        }
    }

    fun openAppInfo(packageName: String) {
        packageManagerRepository.openAppSystemSettings(packageName)
    }

    fun openVault() {
        val context = getApplication<Application>()
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(intent)
    }

    fun openModeSwitchGateway() {
        val context = getApplication<Application>()
        val config = securityRepository.securityConfig.value
        if (!config.isSetupComplete) {
            openVault()
            return
        }
        val intent = Intent(context, GatewayActivity::class.java).apply {
            putExtra(GatewayActivity.EXTRA_FROM_LAUNCHER, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(intent)
    }

    fun onPanicSwitch() {
        val config = securityRepository.securityConfig.value
        if (!config.isSetupComplete || config.activeMode != VaultMode.MODE_1_FULL) return
        VaultShieldService.clearAllowedSessions(getApplication())
        securityRepository.activatePanicSafeMode()
        clearSearch()
    }

    private fun selectDockApps(visibleApps: List<InstalledAppItem>): List<InstalledAppItem> {
        val selfPackage = getApplication<Application>().packageName
        val preferredKeywords = listOf(
            listOf("dialer", "phone", "contacts"),
            listOf("messaging", "messages", "mms", "sms"),
            listOf("camera"),
            listOf("settings")
        )

        val picked = mutableListOf<InstalledAppItem>()
        for (keywords in preferredKeywords) {
            val match = visibleApps.firstOrNull { app ->
                app.packageName != selfPackage &&
                    !picked.any { it.packageName == app.packageName } &&
                    keywords.any { kw ->
                        app.packageName.contains(kw, ignoreCase = true) ||
                            app.appName.contains(kw, ignoreCase = true)
                    }
            }
            if (match != null) {
                picked.add(match)
            }
        }

        if (picked.size < 4) {
            for (app in visibleApps) {
                if (picked.size >= 4) break
                if (app.packageName != selfPackage && !picked.any { it.packageName == app.packageName }) {
                    picked.add(app)
                }
            }
        }
        return picked
    }
}
