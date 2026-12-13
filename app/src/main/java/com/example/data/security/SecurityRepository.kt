package com.example.data.security

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import com.example.data.model.AuthMethodType
import com.example.data.model.CredentialSlot
import com.example.data.model.ModeSecurityProfile
import com.example.data.model.SecurityConfig
import com.example.data.model.SecurityCrypto
import com.example.data.model.VaultMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SecurityRepository private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("aegis_security_store", Context.MODE_PRIVATE)

    private val _securityConfig = MutableStateFlow(loadConfig())
    val securityConfig: StateFlow<SecurityConfig> = _securityConfig.asStateFlow()

    private fun loadSlot(prefix: String, method: AuthMethodType): CredentialSlot {
        val configured = prefs.getBoolean("${prefix}_${method.name}_configured", false)
        val salt = prefs.getString("${prefix}_${method.name}_salt", "") ?: ""
        val hash = prefs.getString("${prefix}_${method.name}_hash", "") ?: ""
        return CredentialSlot(
            isConfigured = configured && salt.isNotEmpty() && hash.isNotEmpty(),
            salt = salt,
            hash = hash
        )
    }

    private fun loadLegacyMode1Slot(method: AuthMethodType): CredentialSlot {
        val (cfgKey, saltKey, hashKey) = when (method) {
            AuthMethodType.PIN -> Triple(KEY_PIN_CONFIGURED, KEY_PIN_SALT, KEY_PIN_HASH)
            AuthMethodType.PATTERN -> Triple(KEY_PATTERN_CONFIGURED, KEY_PATTERN_SALT, KEY_PATTERN_HASH)
            AuthMethodType.PASSWORD -> Triple(KEY_PASSWORD_CONFIGURED, KEY_PASSWORD_SALT, KEY_PASSWORD_HASH)
        }
        val configured = prefs.getBoolean(cfgKey, false)
        val salt = prefs.getString(saltKey, "") ?: ""
        val hash = prefs.getString(hashKey, "") ?: ""
        if (configured && salt.isNotEmpty() && hash.isNotEmpty()) {
            return CredentialSlot(true, salt, hash)
        }

        val legacyMethod = prefs.getString(KEY_AUTH_METHOD, null)
        val legacySalt = prefs.getString(KEY_SALT, "") ?: ""
        val legacyHash = prefs.getString(KEY_HASH, "") ?: ""
        return if (legacyMethod == method.name && legacySalt.isNotEmpty() && legacyHash.isNotEmpty()) {
            CredentialSlot(true, legacySalt, legacyHash)
        } else {
            CredentialSlot()
        }
    }

    private fun loadProfile(mode: VaultMode): ModeSecurityProfile {
        val prefix = "mode_${mode.id}"
        var pin = loadSlot(prefix, AuthMethodType.PIN)
        var pattern = loadSlot(prefix, AuthMethodType.PATTERN)
        var password = loadSlot(prefix, AuthMethodType.PASSWORD)

        if (mode == VaultMode.MODE_1_FULL) {
            if (!pin.isConfigured) pin = loadLegacyMode1Slot(AuthMethodType.PIN)
            if (!pattern.isConfigured) pattern = loadLegacyMode1Slot(AuthMethodType.PATTERN)
            if (!password.isConfigured) password = loadLegacyMode1Slot(AuthMethodType.PASSWORD)
        }

        return ModeSecurityProfile(
            mode = mode,
            pin = pin,
            pattern = pattern,
            password = password
        )
    }

    private fun loadConfig(): SecurityConfig {
        val isSetup = prefs.getBoolean(KEY_IS_SETUP, false)
        val activeMethodStr =
            prefs.getString(KEY_ACTIVE_METHOD, AuthMethodType.PIN.name) ?: AuthMethodType.PIN.name
        val activeMethod = try {
            AuthMethodType.valueOf(activeMethodStr)
        } catch (_: Exception) {
            AuthMethodType.PIN
        }

        val activeModeId = prefs.getInt(KEY_ACTIVE_MODE, VaultMode.MODE_1_FULL.id)
        val activeMode = VaultMode.fromId(activeModeId)
        val isGatewayEnabled = prefs.getBoolean(KEY_GATEWAY_ENABLED, true)
        val isGatewayLocked = prefs.getBoolean(KEY_GATEWAY_LOCKED, false)

        val mode1 = loadProfile(VaultMode.MODE_1_FULL)
        val mode2 = loadProfile(VaultMode.MODE_2_GUEST)
        val mode3 = loadProfile(VaultMode.MODE_3_PRIVACY)

        val failedAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)

        return SecurityConfig(
            isSetupComplete = isSetup && mode1.hasAnyCredential,
            activeMethod = activeMethod,
            activeMode = activeMode,
            isGatewayEnabled = isGatewayEnabled,
            isGatewayLocked = isGatewayLocked,
            mode1 = mode1,
            mode2 = mode2,
            mode3 = mode3,
            failedAttempts = failedAttempts,
            lockoutUntilMs = lockoutUntil
        )
    }

    fun isSetupComplete(): Boolean = loadConfig().isSetupComplete

    fun saveMasterCredential(method: AuthMethodType, credential: String) {
        saveModeCredential(VaultMode.MODE_1_FULL, method, credential)
    }

    /**
     * Saves a credential for a specific mode (1, 2, or 3).
     * Returns an error message if the credential collides with another mode for the same method.
     */
    fun saveModeCredential(
        mode: VaultMode,
        method: AuthMethodType,
        credential: String
    ): String? {
        val current = _securityConfig.value

        // Check collision against the other modes for this method
        for (otherMode in VaultMode.entries) {
            if (otherMode == mode) continue
            val otherSlot = current.profileFor(otherMode).slotFor(method)
            if (otherSlot.isConfigured &&
                SecurityCrypto.verifyCredential(credential, otherSlot.salt, otherSlot.hash)
            ) {
                return "This ${method.label} is already assigned to ${otherMode.title}. Choose a unique code."
            }
        }

        val salt = SecurityCrypto.generateSalt()
        val hash = SecurityCrypto.hashCredential(credential, salt)
        val prefix = "mode_${mode.id}"

        val editor = prefs.edit()
            .putBoolean(KEY_IS_SETUP, true)
            .putBoolean("${prefix}_${method.name}_configured", true)
            .putString("${prefix}_${method.name}_salt", salt)
            .putString("${prefix}_${method.name}_hash", hash)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)

        if (mode == VaultMode.MODE_1_FULL) {
            editor.putString(KEY_ACTIVE_METHOD, method.name)
        }

        editor.apply()
        _securityConfig.value = loadConfig()
        return null
    }

    fun removeModeCredential(mode: VaultMode, method: AuthMethodType): Boolean {
        val current = _securityConfig.value
        val profile = current.profileFor(mode)
        if (mode == VaultMode.MODE_1_FULL && profile.configuredMethods.size <= 1) {
            // Cannot remove the only remaining Mode 1 master credential
            return false
        }

        val prefix = "mode_${mode.id}"
        val editor = prefs.edit()
            .remove("${prefix}_${method.name}_configured")
            .remove("${prefix}_${method.name}_salt")
            .remove("${prefix}_${method.name}_hash")

        if (mode == VaultMode.MODE_1_FULL) {
            // Also clear legacy keys if removing that method from Mode 1
            when (method) {
                AuthMethodType.PIN -> editor.remove(KEY_PIN_CONFIGURED).remove(KEY_PIN_SALT).remove(KEY_PIN_HASH)
                AuthMethodType.PATTERN -> editor.remove(KEY_PATTERN_CONFIGURED).remove(KEY_PATTERN_SALT).remove(KEY_PATTERN_HASH)
                AuthMethodType.PASSWORD -> editor.remove(KEY_PASSWORD_CONFIGURED).remove(KEY_PASSWORD_SALT).remove(KEY_PASSWORD_HASH)
            }
            val remaining = profile.configuredMethods.filter { it != method }
            if (current.activeMethod == method && remaining.isNotEmpty()) {
                editor.putString(KEY_ACTIVE_METHOD, remaining.first().name)
            }
        }

        editor.apply()
        _securityConfig.value = loadConfig()
        return true
    }

    fun removeCredential(method: AuthMethodType): Boolean {
        return removeModeCredential(VaultMode.MODE_1_FULL, method)
    }

    fun setActiveMethod(method: AuthMethodType) {
        prefs.edit().putString(KEY_ACTIVE_METHOD, method.name).apply()
        _securityConfig.value = loadConfig()
    }

    fun setActiveMode(mode: VaultMode) {
        prefs.edit().putInt(KEY_ACTIVE_MODE, mode.id).apply()
        _securityConfig.value = loadConfig()
    }

    fun setGatewayEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_GATEWAY_ENABLED, enabled)
            .apply()
        if (!enabled) {
            prefs.edit().putBoolean(KEY_GATEWAY_LOCKED, false).apply()
        }
        _securityConfig.value = loadConfig()
    }

    fun setGatewayLocked(locked: Boolean) {
        val current = _securityConfig.value
        if (locked && (!current.isSetupComplete || !current.isGatewayEnabled)) return
        prefs.edit().putBoolean(KEY_GATEWAY_LOCKED, locked).apply()
        _securityConfig.value = loadConfig()
    }

    /**
     * Detects if the device rebooted since the app was last active using BOOT_COUNT & elapsedRealtime,
     * ensuring the 3-Mode Gateway automatically locks after every restart even on strict OEM ROMs.
     */
    @Synchronized
    fun ensureLockedOnNewBoot(context: Context) {
        val currentElapsed = try {
            SystemClock.elapsedRealtime()
        } catch (_: Throwable) {
            0L
        }
        val currentBootCount = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        } catch (_: Throwable) {
            -1
        }

        val lastBootCount = prefs.getInt(KEY_LAST_BOOT_COUNT, -1)
        val lastElapsed = prefs.getLong(KEY_LAST_ELAPSED_REALTIME, -1L)

        val rebootDetected = when {
            lastBootCount == -1 && lastElapsed == -1L -> false
            currentBootCount != -1 && lastBootCount != -1 -> currentBootCount != lastBootCount
            lastElapsed > 0L && currentElapsed > 0L -> currentElapsed < lastElapsed
            else -> false
        }

        val editor = prefs.edit()
        if (currentBootCount != -1) {
            editor.putInt(KEY_LAST_BOOT_COUNT, currentBootCount)
        }
        if (currentElapsed > 0L) {
            editor.putLong(KEY_LAST_ELAPSED_REALTIME, currentElapsed)
        }

        if (rebootDetected) {
            val current = _securityConfig.value
            if (current.isSetupComplete && current.isGatewayEnabled) {
                editor.putBoolean(KEY_GATEWAY_LOCKED, true)
            }
        }
        editor.apply()

        if (rebootDetected) {
            _securityConfig.value = loadConfig()
        }
    }

    /**
     * Instantly switches into Clean Guest (Mode 2) or Max Privacy (Mode 3) for 1-tap panic escape.
     * Falls back to locking the Gateway if neither Mode 2 nor Mode 3 credential is configured yet.
     */
    fun activatePanicSafeMode(): VaultMode? {
        val current = _securityConfig.value
        if (!current.isSetupComplete) return null

        val targetSafeMode = when {
            current.mode2.hasAnyCredential -> VaultMode.MODE_2_GUEST
            current.mode3.hasAnyCredential -> VaultMode.MODE_3_PRIVACY
            else -> null
        }

        if (targetSafeMode != null) {
            prefs.edit()
                .putInt(KEY_ACTIVE_MODE, targetSafeMode.id)
                .putBoolean(KEY_GATEWAY_LOCKED, false)
                .apply()
            _securityConfig.value = loadConfig()
        } else if (current.isGatewayEnabled) {
            setGatewayLocked(true)
        }
        return targetSafeMode
    }

    /**
     * Verifies input silently across Mode 1, Mode 2, and Mode 3 for the selected auth method.
     */
    fun verifyGatewayCredential(method: AuthMethodType, input: String): GatewayVerifyResult {
        val current = _securityConfig.value
        val now = System.currentTimeMillis()

        if (current.lockoutUntilMs > now) {
            val remainingSec = ((current.lockoutUntilMs - now) / 1000).toInt() + 1
            return GatewayVerifyResult.LockedOut(remainingSec)
        }

        val matchedMode = VaultMode.entries.firstOrNull { mode ->
            val slot = current.profileFor(mode).slotFor(method)
            slot.isConfigured && SecurityCrypto.verifyCredential(input, slot.salt, slot.hash)
        }

        return if (matchedMode != null) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .putInt(KEY_ACTIVE_MODE, matchedMode.id)
                .putBoolean(KEY_GATEWAY_LOCKED, false)
                .apply()
            _securityConfig.value = loadConfig()
            GatewayVerifyResult.Success(matchedMode)
        } else {
            val newFailed = current.failedAttempts + 1
            val lockout = if (newFailed >= MAX_FAILED_ATTEMPTS) {
                now + LOCKOUT_DURATION_MS
            } else {
                0L
            }
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, newFailed)
                .putLong(KEY_LOCKOUT_UNTIL, lockout)
                .apply()
            _securityConfig.value = loadConfig()

            if (lockout > 0) {
                GatewayVerifyResult.LockedOut((LOCKOUT_DURATION_MS / 1000).toInt())
            } else {
                GatewayVerifyResult.Failed(attemptsLeft = MAX_FAILED_ATTEMPTS - newFailed)
            }
        }
    }

    fun resetSecurity() {
        prefs.edit().clear().apply()
        _securityConfig.value = loadConfig()
    }

    sealed interface GatewayVerifyResult {
        data class Success(val mode: VaultMode) : GatewayVerifyResult
        data class Failed(val attemptsLeft: Int) : GatewayVerifyResult
        data class LockedOut(val remainingSeconds: Int) : GatewayVerifyResult
    }

    companion object {
        @Volatile
        private var INSTANCE: SecurityRepository? = null

        fun getInstance(context: Context): SecurityRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SecurityRepository(context).also { INSTANCE = it }
            }
        }

        private const val KEY_IS_SETUP = "key_is_setup"
        private const val KEY_ACTIVE_METHOD = "key_active_method"
        private const val KEY_ACTIVE_MODE = "key_active_mode"
        private const val KEY_GATEWAY_ENABLED = "key_gateway_enabled"
        private const val KEY_GATEWAY_LOCKED = "key_gateway_locked"

        // Legacy single-mode keys
        private const val KEY_PIN_CONFIGURED = "key_pin_configured"
        private const val KEY_PIN_SALT = "key_pin_salt"
        private const val KEY_PIN_HASH = "key_pin_hash"

        private const val KEY_PATTERN_CONFIGURED = "key_pattern_configured"
        private const val KEY_PATTERN_SALT = "key_pattern_salt"
        private const val KEY_PATTERN_HASH = "key_pattern_hash"

        private const val KEY_PASSWORD_CONFIGURED = "key_password_configured"
        private const val KEY_PASSWORD_SALT = "key_password_salt"
        private const val KEY_PASSWORD_HASH = "key_password_hash"

        private const val KEY_AUTH_METHOD = "key_auth_method"
        private const val KEY_SALT = "key_salt"
        private const val KEY_HASH = "key_hash"

        private const val KEY_FAILED_ATTEMPTS = "key_failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "key_lockout_until"
        private const val KEY_LAST_BOOT_COUNT = "key_last_boot_count"
        private const val KEY_LAST_ELAPSED_REALTIME = "key_last_elapsed_realtime"

        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 30_000L // 30 seconds
    }
}
