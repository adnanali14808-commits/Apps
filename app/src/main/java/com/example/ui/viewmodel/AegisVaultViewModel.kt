package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LauncherActivity
import com.example.data.db.AegisDatabase
import com.example.data.db.HiddenAppEntity
import com.example.data.db.MissedNotificationEntity
import com.example.data.db.SecretNoteEntity
import com.example.data.db.VaultMediaEntity
import com.example.data.model.AuthMethodType
import com.example.data.model.SecurityConfig
import com.example.data.model.VaultMode
import com.example.data.repository.InstalledAppItem
import com.example.data.repository.PackageManagerRepository
import com.example.data.repository.VaultRepository
import com.example.data.security.PermissionManager
import com.example.data.security.SecurityRepository
import com.example.data.security.ShieldPermissionsState
import com.example.service.VaultShieldService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class VaultTab {
    APPS, MEDIA, NOTES, ALERTS
}

enum class SetupStep {
    SELECT_METHOD,
    INPUT_CREDENTIAL,
    CONFIRM_CREDENTIAL
}

sealed interface AuthState {
    data object SetupRequired : AuthState
    data object Locked : AuthState
    data object Unlocked : AuthState
}

data class AegisUiState(
    val authState: AuthState = AuthState.Locked,
    val authMethod: AuthMethodType = AuthMethodType.PIN,
    val configuredAuthMethods: List<AuthMethodType> = listOf(AuthMethodType.PIN),
    val securityConfig: SecurityConfig = SecurityConfig(),
    // Setup state
    val setupStep: SetupStep = SetupStep.SELECT_METHOD,
    val pendingSetupMethod: AuthMethodType = AuthMethodType.PIN,
    val pendingCredential: String = "",
    val setupError: String? = null,
    // Lock state
    val lockInput: String = "",
    val lockError: String? = null,
    val shakeErrorTrigger: Int = 0,
    val lockoutSeconds: Int = 0,
    val interceptedPackage: String? = null,
    val interceptedAppName: String? = null,
    // Permissions & Real-time Shield
    val shieldPermissions: ShieldPermissionsState = ShieldPermissionsState(false, false, false),
    // Dashboard state
    val currentTab: VaultTab = VaultTab.APPS,
    val hiddenApps: List<HiddenAppEntity> = emptyList(),
    val secretNotes: List<SecretNoteEntity> = emptyList(),
    val vaultMedia: List<VaultMediaEntity> = emptyList(),
    val missedNotifications: List<MissedNotificationEntity> = emptyList(),
    val installedApps: List<InstalledAppItem> = emptyList(),
    val isScanningApps: Boolean = false,
    val isAppPickerOpen: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val selectedAppForConcealment: HiddenAppEntity? = null,
    val editingNote: SecretNoteEntity? = null,
    val isNoteEditorOpen: Boolean = false,
    val selectedMedia: VaultMediaEntity? = null,
    val searchQuery: String = "",
    val feedbackMessage: String? = null
)

class AegisVaultViewModel(application: Application) : AndroidViewModel(application) {
    private val securityRepository = SecurityRepository.getInstance(application)
    private val packageManagerRepository = PackageManagerRepository(application)
    private val vaultRepository = VaultRepository(AegisDatabase.getInstance(application))
    private val permissionManager = PermissionManager(application)

    private val _uiState = MutableStateFlow(AegisUiState())
    val uiState: StateFlow<AegisUiState> = _uiState.asStateFlow()

    private var lockoutJob: Job? = null

    init {
        checkInitialAuthState()
        observeSecurityConfig()
        observeVaultData()
        refreshPermissions()
    }

    private fun observeSecurityConfig() {
        viewModelScope.launch {
            securityRepository.securityConfig.collect { config ->
                _uiState.update { current ->
                    val configured = config.configuredMethods
                    val currentMethodValid = configured.contains(current.authMethod)
                    current.copy(
                        securityConfig = config,
                        configuredAuthMethods = configured,
                        authMethod = if (currentMethodValid) current.authMethod else config.activeMethod
                    )
                }
            }
        }
    }

    fun refreshPermissions() {
        val permState = permissionManager.getPermissionsState(isServiceRunning = true)
        _uiState.update { it.copy(shieldPermissions = permState) }

        val config = securityRepository.securityConfig.value
        if (config.isSetupComplete && (
                permState.hasUsageStats ||
                    permState.hasAccessibility ||
                    config.isGatewayEnabled
                )
        ) {
            VaultShieldService.startService(getApplication())
        }
    }

    fun onRequestUsageStatsPermission() {
        permissionManager.requestUsageStatsPermission()
    }

    fun onRequestOverlayPermission() {
        permissionManager.requestOverlayPermission()
    }

    fun onRequestAccessibilityPermission() {
        permissionManager.requestAccessibilityPermission()
    }

    fun onRequestNotificationListenerPermission() {
        permissionManager.requestNotificationListenerPermission()
    }

    fun onRequestIgnoreBatteryOptimization() {
        permissionManager.requestIgnoreBatteryOptimization()
    }

    fun getDefaultLauncherRequestIntent() = permissionManager.createDefaultLauncherRequestIntent()

    fun onOpenHomeLauncherSettings() {
        permissionManager.openHomeLauncherSettings()
    }

    fun onInterceptPackage(packageName: String) {
        val app = _uiState.value.hiddenApps.find { it.packageName == packageName }
        val appName = app?.appName ?: packageName
        _uiState.update {
            it.copy(
                authState = AuthState.Locked,
                interceptedPackage = packageName,
                interceptedAppName = appName,
                lockInput = "",
                lockError = "Locked Application: $appName"
            )
        }
    }

    private fun checkInitialAuthState() {
        securityRepository.ensureLockedOnNewBoot(getApplication())
        val isSetup = securityRepository.isSetupComplete()
        val config = securityRepository.securityConfig.value

        if (!isSetup) {
            _uiState.update {
                it.copy(
                    authState = AuthState.SetupRequired,
                    setupStep = SetupStep.SELECT_METHOD,
                    securityConfig = config,
                    configuredAuthMethods = config.configuredMethods
                )
            }
        } else {
            val now = System.currentTimeMillis()
            val remainingLockout = if (config.lockoutUntilMs > now) {
                ((config.lockoutUntilMs - now) / 1000).toInt() + 1
            } else 0

            _uiState.update {
                it.copy(
                    authState = AuthState.Locked,
                    authMethod = config.activeMethod,
                    configuredAuthMethods = config.configuredMethods,
                    securityConfig = config,
                    lockoutSeconds = remainingLockout
                )
            }

            if (remainingLockout > 0) {
                startLockoutCountdown(remainingLockout)
            }
        }
    }

    private fun observeVaultData() {
        viewModelScope.launch {
            vaultRepository.hiddenApps.collect { apps ->
                _uiState.update { it.copy(hiddenApps = apps) }
                if (apps.isNotEmpty() && (
                        permissionManager.hasUsageStatsPermission() ||
                            permissionManager.isAccessibilityServiceEnabled()
                        )
                ) {
                    VaultShieldService.startService(getApplication())
                }
            }
        }
        viewModelScope.launch {
            vaultRepository.secretNotes.collect { notes ->
                _uiState.update { it.copy(secretNotes = notes) }
            }
        }
        viewModelScope.launch {
            vaultRepository.vaultMedia.collect { media ->
                _uiState.update { it.copy(vaultMedia = media) }
            }
        }
        viewModelScope.launch {
            vaultRepository.missedNotifications.collect { alerts ->
                _uiState.update { it.copy(missedNotifications = alerts) }
            }
        }
    }

    // --- SETUP FLOW ---

    fun onSelectSetupMethod(method: AuthMethodType) {
        _uiState.update {
            it.copy(
                pendingSetupMethod = method,
                setupStep = SetupStep.INPUT_CREDENTIAL,
                pendingCredential = "",
                setupError = null
            )
        }
    }

    fun onSubmitSetupCredential(credential: String) {
        val method = _uiState.value.pendingSetupMethod
        val error = validateCredentialFormat(method, credential)
        if (error != null) {
            _uiState.update { it.copy(setupError = error) }
            return
        }

        _uiState.update {
            it.copy(
                pendingCredential = credential,
                setupStep = SetupStep.CONFIRM_CREDENTIAL,
                setupError = null
            )
        }
    }

    fun onConfirmSetupCredential(confirmation: String) {
        val original = _uiState.value.pendingCredential
        if (original != confirmation) {
            _uiState.update {
                it.copy(
                    setupError = "Credentials do not match. Please try again.",
                    shakeErrorTrigger = it.shakeErrorTrigger + 1
                )
            }
            return
        }

        val method = _uiState.value.pendingSetupMethod
        securityRepository.saveMasterCredential(method, original)
        VaultShieldService.startService(getApplication())

        _uiState.update {
            it.copy(
                authState = AuthState.Unlocked,
                authMethod = method,
                pendingCredential = "",
                setupError = null,
                feedbackMessage = "Aegis Mode 1 Master Shield configured successfully"
            )
        }
    }

    fun onCancelSetupStep() {
        _uiState.update {
            when (it.setupStep) {
                SetupStep.CONFIRM_CREDENTIAL -> it.copy(
                    setupStep = SetupStep.INPUT_CREDENTIAL,
                    setupError = null
                )
                SetupStep.INPUT_CREDENTIAL -> it.copy(
                    setupStep = SetupStep.SELECT_METHOD,
                    setupError = null
                )
                SetupStep.SELECT_METHOD -> it
            }
        }
    }

    private fun validateCredentialFormat(method: AuthMethodType, credential: String): String? {
        return when (method) {
            AuthMethodType.PIN -> {
                if (credential.length < 4) "PIN must be at least 4 digits"
                else if (credential.length > 8) "PIN cannot exceed 8 digits"
                else null
            }
            AuthMethodType.PATTERN -> {
                if (credential.split("-").filter { it.isNotBlank() }.size < 4) {
                    "Connect at least 4 dots for pattern security"
                } else null
            }
            AuthMethodType.PASSWORD -> {
                if (credential.length < 6) "Password must be at least 6 characters"
                else null
            }
        }
    }

    // --- LOCK SCREEN FLOW ---

    fun onSwitchLockMethod(method: AuthMethodType) {
        _uiState.update {
            it.copy(
                authMethod = method,
                lockInput = "",
                lockError = null
            )
        }
    }

    fun onKeypadDigit(digit: String) {
        if (_uiState.value.lockoutSeconds > 0) return
        val current = _uiState.value.lockInput
        if (current.length < 8) {
            val updated = current + digit
            _uiState.update { it.copy(lockInput = updated, lockError = null) }
            // Only auto-submit when reaching the maximum 8 digits
            if (updated.length == 8) {
                tryUnlock(updated)
            }
        }
    }

    fun onKeypadBackspace() {
        val current = _uiState.value.lockInput
        if (current.isNotEmpty()) {
            _uiState.update { it.copy(lockInput = current.dropLast(1), lockError = null) }
        }
    }

    fun onPatternDrawn(patternString: String) {
        if (_uiState.value.lockoutSeconds > 0) return
        tryUnlock(patternString)
    }

    fun onPasswordInputChanged(password: String) {
        _uiState.update { it.copy(lockInput = password, lockError = null) }
    }

    fun onUnlockSubmitted() {
        tryUnlock(_uiState.value.lockInput)
    }

    private fun tryUnlock(input: String) {
        if (input.isBlank()) return
        val currentMethod = _uiState.value.authMethod
        val result = securityRepository.verifyGatewayCredential(currentMethod, input)
        when (result) {
            is SecurityRepository.GatewayVerifyResult.Success -> {
                val intercepted = _uiState.value.interceptedPackage
                if (intercepted != null) {
                    if (result.mode == VaultMode.MODE_1_FULL) {
                        VaultShieldService.allowSessionForPackage(getApplication(), intercepted)
                        packageManagerRepository.launchApp(intercepted)
                        _uiState.update {
                            it.copy(
                                authState = AuthState.Unlocked,
                                interceptedPackage = null,
                                interceptedAppName = null,
                                lockInput = "",
                                lockError = null
                            )
                        }
                    } else {
                        // Entering Mode 2 or 3 code on an intercepted hidden app does NOT open the app
                        VaultShieldService.clearAllowedSessions(getApplication())
                        _uiState.update {
                            it.copy(
                                lockInput = "",
                                lockError = "Master Mode 1 credential required to open restricted app",
                                shakeErrorTrigger = it.shakeErrorTrigger + 1
                            )
                        }
                    }
                } else {
                    if (result.mode == VaultMode.MODE_1_FULL) {
                        _uiState.update {
                            it.copy(
                                authState = AuthState.Unlocked,
                                lockInput = "",
                                lockError = null,
                                lockoutSeconds = 0
                            )
                        }
                    } else {
                        // Mode 2 or Mode 3 code switches mode and exits straight to Stealth Home without opening Vault!
                        VaultShieldService.clearAllowedSessions(getApplication())
                        _uiState.update {
                            it.copy(
                                authState = AuthState.Locked,
                                lockInput = "",
                                lockError = null,
                                lockoutSeconds = 0
                            )
                        }
                        launchStealthHome()
                    }
                }
            }
            is SecurityRepository.GatewayVerifyResult.Failed -> {
                _uiState.update {
                    it.copy(
                        lockInput = "",
                        lockError = "Incorrect ${currentMethod.label}. ${result.attemptsLeft} attempts remaining.",
                        shakeErrorTrigger = it.shakeErrorTrigger + 1
                    )
                }
            }
            is SecurityRepository.GatewayVerifyResult.LockedOut -> {
                _uiState.update {
                    it.copy(
                        lockInput = "",
                        lockError = "Security lockout active. Try again later.",
                        lockoutSeconds = result.remainingSeconds,
                        shakeErrorTrigger = it.shakeErrorTrigger + 1
                    )
                }
                startLockoutCountdown(result.remainingSeconds)
            }
        }
    }

    private fun launchStealthHome() {
        val context = getApplication<Application>()
        val intent = Intent(context, LauncherActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(intent)
    }

    private fun startLockoutCountdown(seconds: Int) {
        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000)
                remaining--
                _uiState.update { it.copy(lockoutSeconds = remaining) }
            }
            _uiState.update { it.copy(lockError = null) }
        }
    }

    fun onLockVault() {
        _uiState.update {
            it.copy(
                authState = AuthState.Locked,
                lockInput = "",
                lockError = null
            )
        }
    }

    fun onPanicSwitchToSafeMode() {
        val app = getApplication<Application>()
        VaultShieldService.clearAllowedSessions(app)
        val safeMode = securityRepository.activatePanicSafeMode()
        _uiState.update {
            it.copy(
                authState = AuthState.Locked,
                isSettingsOpen = false,
                lockInput = "",
                lockError = null,
                interceptedPackage = null,
                interceptedAppName = null
            )
        }
        if (safeMode != null) {
            launchStealthHome()
        }
    }

    // --- SETTINGS & CREDENTIALS MANAGEMENT ---

    fun onOpenSettings() {
        _uiState.update { it.copy(isSettingsOpen = true) }
    }

    fun onDismissSettings() {
        _uiState.update { it.copy(isSettingsOpen = false) }
    }

    fun onSaveConfiguredCredential(method: AuthMethodType, credential: String) {
        onSaveModeCredential(VaultMode.MODE_1_FULL, method, credential)
    }

    fun onSaveModeCredential(mode: VaultMode, method: AuthMethodType, credential: String): String? {
        val error = securityRepository.saveModeCredential(mode, method, credential)
        if (error == null) {
            _uiState.update {
                it.copy(
                    feedbackMessage = "${mode.title} ${method.label} updated",
                    authMethod = if (mode == VaultMode.MODE_1_FULL) method else it.authMethod
                )
            }
        }
        return error
    }

    fun onRemoveCredential(method: AuthMethodType) {
        onRemoveModeCredential(VaultMode.MODE_1_FULL, method)
    }

    fun onRemoveModeCredential(mode: VaultMode, method: AuthMethodType) {
        val success = securityRepository.removeModeCredential(mode, method)
        if (success) {
            _uiState.update {
                it.copy(feedbackMessage = "${mode.shortLabel} ${method.label} removed")
            }
        } else {
            _uiState.update {
                it.copy(feedbackMessage = "Cannot remove the only configured Mode 1 master method")
            }
        }
    }

    fun onToggleGatewayEnabled(enabled: Boolean) {
        securityRepository.setGatewayEnabled(enabled)
        if (enabled) {
            VaultShieldService.startService(getApplication())
        }
        _uiState.update {
            it.copy(
                feedbackMessage = if (enabled) {
                    "Screen-wake 3-Mode Gateway enabled"
                } else {
                    "Screen-wake 3-Mode Gateway paused"
                }
            )
        }
    }

    fun onSwitchActiveMode(mode: VaultMode) {
        securityRepository.setActiveMode(mode)
        securityRepository.setGatewayLocked(false)
        if (mode != VaultMode.MODE_1_FULL) {
            VaultShieldService.clearAllowedSessions(getApplication())
            _uiState.update {
                it.copy(
                    authState = AuthState.Locked,
                    isSettingsOpen = false,
                    lockInput = "",
                    lockError = null
                )
            }
            launchStealthHome()
        } else {
            _uiState.update {
                it.copy(feedbackMessage = "Switched to Mode 1 • Full Owner")
            }
        }
    }

    fun onResetAllSecurity() {
        securityRepository.resetSecurity()
        _uiState.update {
            it.copy(
                authState = AuthState.SetupRequired,
                setupStep = SetupStep.SELECT_METHOD,
                isSettingsOpen = false,
                lockInput = "",
                lockError = null,
                lockoutSeconds = 0,
                feedbackMessage = "Vault security reset. Please configure master credentials."
            )
        }
    }

    // --- DASHBOARD NAVIGATION & ACTIONS ---

    fun onSelectTab(tab: VaultTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    // --- APP HIDER ENGINE ---

    fun onOpenAppPicker() {
        _uiState.update { it.copy(isAppPickerOpen = true, isScanningApps = true) }
        viewModelScope.launch {
            val apps = packageManagerRepository.getInstalledLaunchableApps()
            _uiState.update { it.copy(installedApps = apps, isScanningApps = false) }
        }
    }

    fun onDismissAppPicker() {
        _uiState.update { it.copy(isAppPickerOpen = false) }
    }

    fun onImportApp(app: InstalledAppItem) {
        viewModelScope.launch {
            vaultRepository.addHiddenApp(
                packageName = app.packageName,
                appName = app.appName,
                launchActivity = app.launchActivity,
                category = if (app.isSystemApp) "System" else "User App"
            )
            if (permissionManager.hasUsageStatsPermission() ||
                permissionManager.isAccessibilityServiceEnabled()
            ) {
                VaultShieldService.startService(getApplication())
            }
            _uiState.update {
                it.copy(
                    isAppPickerOpen = false,
                    feedbackMessage = "${app.appName} added to Hidden Vault & Shield Guard"
                )
            }
        }
    }

    fun onLaunchHiddenApp(app: HiddenAppEntity) {
        viewModelScope.launch {
            VaultShieldService.allowSessionForPackage(getApplication(), app.packageName)
            val success = packageManagerRepository.launchApp(app.packageName)
            if (success) {
                vaultRepository.recordAppLaunch(app.packageName)
            } else {
                _uiState.update {
                    it.copy(
                        feedbackMessage = "Unable to launch ${app.appName}. App may be restricted."
                    )
                }
            }
        }
    }

    fun onUnhideApp(app: HiddenAppEntity) {
        viewModelScope.launch {
            vaultRepository.removeHiddenApp(app.packageName)
            _uiState.update {
                it.copy(feedbackMessage = "${app.appName} removed from vault")
            }
        }
    }

    fun onToggleConcealment(app: HiddenAppEntity, isConcealed: Boolean) {
        viewModelScope.launch {
            vaultRepository.toggleConcealmentStatus(app.packageName, isConcealed)
        }
    }

    fun onToggleHideInMode2(app: HiddenAppEntity, hide: Boolean) {
        viewModelScope.launch {
            vaultRepository.setHideInMode2(app.packageName, hide)
        }
    }

    fun onToggleHideInMode3(app: HiddenAppEntity, hide: Boolean) {
        viewModelScope.launch {
            vaultRepository.setHideInMode3(app.packageName, hide)
        }
    }

    fun onOpenConcealmentGuidance(app: HiddenAppEntity) {
        _uiState.update { it.copy(selectedAppForConcealment = app) }
    }

    fun onDismissConcealmentGuidance() {
        _uiState.update { it.copy(selectedAppForConcealment = null) }
    }

    fun onOpenSystemAppDetails(packageName: String) {
        packageManagerRepository.openAppSystemSettings(packageName)
    }

    fun onOpenSystemUninstall(packageName: String) {
        packageManagerRepository.openAppUninstallPrompt(packageName)
    }

    fun getAppIcon(packageName: String) = packageManagerRepository.getAppIcon(packageName)

    // --- SECRET NOTES ---

    fun onOpenNoteEditor(note: SecretNoteEntity? = null) {
        _uiState.update {
            it.copy(
                editingNote = note,
                isNoteEditorOpen = true
            )
        }
    }

    fun onDismissNoteEditor() {
        _uiState.update {
            it.copy(
                editingNote = null,
                isNoteEditorOpen = false
            )
        }
    }

    fun onSaveNote(id: String?, title: String, content: String, category: String) {
        if (title.isBlank() && content.isBlank()) return
        viewModelScope.launch {
            vaultRepository.saveSecretNote(
                id = id,
                title = if (title.isBlank()) "Untitled Note" else title,
                content = content,
                category = category
            )
            _uiState.update {
                it.copy(
                    editingNote = null,
                    isNoteEditorOpen = false,
                    feedbackMessage = "Secret Note safely encrypted"
                )
            }
        }
    }

    fun onDeleteNote(id: String) {
        viewModelScope.launch {
            vaultRepository.deleteSecretNote(id)
            _uiState.update {
                it.copy(
                    editingNote = null,
                    isNoteEditorOpen = false,
                    feedbackMessage = "Note deleted"
                )
            }
        }
    }

    // --- VAULT MEDIA ---

    fun onAddMedia(uriString: String, title: String, mimeType: String, sizeBytes: Long) {
        viewModelScope.launch {
            vaultRepository.addVaultMedia(
                title = title,
                uriString = uriString,
                mimeType = mimeType,
                fileSizeBytes = sizeBytes
            )
            _uiState.update {
                it.copy(feedbackMessage = "Media imported into Private Vault")
            }
        }
    }

    fun onDeleteMedia(id: String) {
        viewModelScope.launch {
            vaultRepository.deleteVaultMedia(id)
            _uiState.update {
                it.copy(
                    selectedMedia = null,
                    feedbackMessage = "Private media removed"
                )
            }
        }
    }

    fun onSelectMedia(media: VaultMediaEntity?) {
        _uiState.update { it.copy(selectedMedia = media) }
    }

    // --- MISSED ALERTS QUARANTINE ---

    fun onDeleteMissedAlert(id: String) {
        viewModelScope.launch {
            vaultRepository.deleteMissedNotification(id)
        }
    }

    fun onClearAllMissedAlerts() {
        viewModelScope.launch {
            vaultRepository.clearAllMissedNotifications()
            _uiState.update {
                it.copy(feedbackMessage = "Cleared all quarantined alerts")
            }
        }
    }
}
