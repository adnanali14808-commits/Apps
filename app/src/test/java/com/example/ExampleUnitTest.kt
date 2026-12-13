package com.example

import com.example.data.model.AuthMethodType
import com.example.data.model.CredentialSlot
import com.example.data.model.ModeSecurityProfile
import com.example.data.model.SecurityConfig
import com.example.data.model.SecurityCrypto
import com.example.data.model.VaultMode
import com.example.service.ShieldSessionManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `crypto hashing produces valid verifiable hash for 4 to 8 digit pin`() {
        val salt = SecurityCrypto.generateSalt()
        val pin8Digit = "12345678"
        val hash = SecurityCrypto.hashCredential(pin8Digit, salt)

        assertTrue(SecurityCrypto.verifyCredential("12345678", salt, hash))
        assertFalse(SecurityCrypto.verifyCredential("1234", salt, hash))
        assertFalse(SecurityCrypto.verifyCredential("87654321", salt, hash))
        assertFalse(SecurityCrypto.verifyCredential("", salt, hash))
    }

    @Test
    fun `different salts produce different hashes for same credential`() {
        val salt1 = SecurityCrypto.generateSalt()
        val salt2 = SecurityCrypto.generateSalt()
        val pin = "5678"

        val hash1 = SecurityCrypto.hashCredential(pin, salt1)
        val hash2 = SecurityCrypto.hashCredential(pin, salt2)

        assertNotEquals(salt1, salt2)
        assertNotEquals(hash1, hash2)
    }

    @Test
    fun `security config distinguishes distinct mode credentials across modes 1 2 and 3`() {
        val salt1 = SecurityCrypto.generateSalt()
        val salt2 = SecurityCrypto.generateSalt()
        val salt3 = SecurityCrypto.generateSalt()

        val config = SecurityConfig(
            isSetupComplete = true,
            mode1 = ModeSecurityProfile(
                mode = VaultMode.MODE_1_FULL,
                pin = CredentialSlot(true, salt1, SecurityCrypto.hashCredential("1111", salt1))
            ),
            mode2 = ModeSecurityProfile(
                mode = VaultMode.MODE_2_GUEST,
                pin = CredentialSlot(true, salt2, SecurityCrypto.hashCredential("2222", salt2))
            ),
            mode3 = ModeSecurityProfile(
                mode = VaultMode.MODE_3_PRIVACY,
                pattern = CredentialSlot(true, salt3, SecurityCrypto.hashCredential("0-1-2-5", salt3))
            )
        )

        assertEquals(listOf(AuthMethodType.PIN, AuthMethodType.PATTERN), config.configuredMethods)
        assertTrue(config.profileFor(VaultMode.MODE_2_GUEST).hasAnyCredential)
        assertTrue(
            SecurityCrypto.verifyCredential(
                "2222",
                config.mode2.pin.salt,
                config.mode2.pin.hash
            )
        )
        assertFalse(
            SecurityCrypto.verifyCredential(
                "1111",
                config.mode2.pin.salt,
                config.mode2.pin.hash
            )
        )
    }

    @Test
    fun `shield session manager coordinates allowed packages and throttles duplicate intercepts`() {
        ShieldSessionManager.clearSessions()
        val target = "com.whatsapp"

        assertTrue(ShieldSessionManager.tryAcquireIntercept(target, nowMs = 1_000L))
        // Immediate duplicate trigger from UsageStats/Accessibility within 1500ms is throttled
        assertFalse(ShieldSessionManager.tryAcquireIntercept(target, nowMs = 1_500L))
        // After cooldown window, intercept can trigger again
        assertTrue(ShieldSessionManager.tryAcquireIntercept(target, nowMs = 3_000L))

        // Granting temporary session prevents interception
        ShieldSessionManager.allowSession(target)
        assertTrue(ShieldSessionManager.isAllowed(target))
        assertFalse(ShieldSessionManager.tryAcquireIntercept(target, nowMs = 5_000L))

        // Clearing sessions (e.g., on Mode 2/3 switch or Panic) re-arms interception
        ShieldSessionManager.clearSessions()
        assertFalse(ShieldSessionManager.isAllowed(target))
        assertTrue(ShieldSessionManager.tryAcquireIntercept(target, nowMs = 6_000L))
    }
}
