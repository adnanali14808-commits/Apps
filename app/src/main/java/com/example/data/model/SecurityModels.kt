package com.example.data.model

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

enum class AuthMethodType(val label: String, val description: String) {
    PIN("Numeric PIN", "4–8 digit secure numeric code"),
    PATTERN("Pattern Lock", "3x3 graphic tactile connection path"),
    PASSWORD("Alphanumeric Password", "Custom high-entropy text passphrase")
}

enum class VaultMode(
    val id: Int,
    val title: String,
    val shortLabel: String,
    val description: String
) {
    MODE_1_FULL(
        id = 1,
        title = "Mode 1 • Full Owner",
        shortLabel = "Full",
        description = "Everything unlocked & normal. Nothing closed, nothing hidden."
    ),
    MODE_2_GUEST(
        id = 2,
        title = "Mode 2 • Clean Guest",
        shortLabel = "Clean",
        description = "Closes open apps on unlock & hides Mode 2 selected apps."
    ),
    MODE_3_PRIVACY(
        id = 3,
        title = "Mode 3 • Max Privacy",
        shortLabel = "Private",
        description = "Closes open apps, hides Mode 3 apps & conceals selected gallery/files."
    );

    companion object {
        fun fromId(id: Int): VaultMode {
            return entries.firstOrNull { it.id == id } ?: MODE_1_FULL
        }
    }
}

data class CredentialSlot(
    val isConfigured: Boolean = false,
    val salt: String = "",
    val hash: String = ""
)

data class ModeSecurityProfile(
    val mode: VaultMode,
    val pin: CredentialSlot = CredentialSlot(),
    val pattern: CredentialSlot = CredentialSlot(),
    val password: CredentialSlot = CredentialSlot()
) {
    val configuredMethods: List<AuthMethodType>
        get() {
            val list = mutableListOf<AuthMethodType>()
            if (pin.isConfigured) list.add(AuthMethodType.PIN)
            if (pattern.isConfigured) list.add(AuthMethodType.PATTERN)
            if (password.isConfigured) list.add(AuthMethodType.PASSWORD)
            return list
        }

    val hasAnyCredential: Boolean
        get() = pin.isConfigured || pattern.isConfigured || password.isConfigured

    fun slotFor(method: AuthMethodType): CredentialSlot = when (method) {
        AuthMethodType.PIN -> pin
        AuthMethodType.PATTERN -> pattern
        AuthMethodType.PASSWORD -> password
    }
}

data class SecurityConfig(
    val isSetupComplete: Boolean = false,
    val activeMethod: AuthMethodType = AuthMethodType.PIN,
    val activeMode: VaultMode = VaultMode.MODE_1_FULL,
    val isGatewayEnabled: Boolean = true,
    val isGatewayLocked: Boolean = false,
    val mode1: ModeSecurityProfile = ModeSecurityProfile(VaultMode.MODE_1_FULL),
    val mode2: ModeSecurityProfile = ModeSecurityProfile(VaultMode.MODE_2_GUEST),
    val mode3: ModeSecurityProfile = ModeSecurityProfile(VaultMode.MODE_3_PRIVACY),
    // Lockout protection
    val failedAttempts: Int = 0,
    val lockoutUntilMs: Long = 0L
) {
    // Convenience accessors for Mode 1 (primary vault credentials)
    val isPinConfigured: Boolean get() = mode1.pin.isConfigured
    val isPatternConfigured: Boolean get() = mode1.pattern.isConfigured
    val isPasswordConfigured: Boolean get() = mode1.password.isConfigured

    fun profileFor(mode: VaultMode): ModeSecurityProfile = when (mode) {
        VaultMode.MODE_1_FULL -> mode1
        VaultMode.MODE_2_GUEST -> mode2
        VaultMode.MODE_3_PRIVACY -> mode3
    }

    val configuredMethods: List<AuthMethodType>
        get() {
            val combined = mutableSetOf<AuthMethodType>()
            combined.addAll(mode1.configuredMethods)
            combined.addAll(mode2.configuredMethods)
            combined.addAll(mode3.configuredMethods)
            return if (combined.isNotEmpty()) {
                AuthMethodType.entries.filter { combined.contains(it) }
            } else {
                listOf(activeMethod)
            }
        }
}

object SecurityCrypto {
    fun generateSalt(): String {
        val random = SecureRandom()
        val salt = ByteArray(16)
        random.nextBytes(salt)
        return Base64.getEncoder().encodeToString(salt)
    }

    fun hashCredential(credential: String, salt: String): String {
        val combined = "$salt:$credential"
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(combined.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(hash)
    }

    fun verifyCredential(input: String, salt: String, expectedHash: String): Boolean {
        if (salt.isEmpty() || expectedHash.isEmpty()) return false
        val computedHash = hashCredential(input, salt)
        return computedHash == expectedHash
    }
}
