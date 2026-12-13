package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.VaultMode
import com.example.data.security.SecurityRepository
import com.example.service.VaultShieldService
import com.example.ui.auth.SilentGatewayScreen
import com.example.ui.theme.AegisVaultTheme

/**
 * Full-screen 3-Mode Gateway shown on screen unlock or when switching modes.
 * - Mode 1 unlock: preserves whatever app was open before locking (finishes seamlessly).
 * - Mode 2 / Mode 3 unlock: closes open app off-screen and navigates directly to Stealth Home Launcher.
 */
class GatewayActivity : ComponentActivity() {
    private lateinit var securityRepository: SecurityRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        enableEdgeToEdge()
        securityRepository = SecurityRepository.getInstance(applicationContext)

        val launchedFromLauncher = intent.getBooleanExtra(EXTRA_FROM_LAUNCHER, false)

        setContent {
            AegisVaultTheme {
                val config by securityRepository.securityConfig.collectAsStateWithLifecycle()

                // Prevent Back button bypass
                BackHandler {
                    // Stay locked on gateway
                }

                SilentGatewayScreen(
                    securityConfig = config,
                    onVerifyCredential = { method, input ->
                        securityRepository.verifyGatewayCredential(method, input)
                    },
                    onUnlockedMode = { unlockedMode ->
                        handleUnlockedMode(unlockedMode, launchedFromLauncher)
                    }
                )
            }
        }
    }

    private fun handleUnlockedMode(mode: VaultMode, launchedFromLauncher: Boolean) {
        when (mode) {
            VaultMode.MODE_1_FULL -> {
                // Nothing closed, nothing hidden.
                // If opened directly from Launcher, return to Launcher in Mode 1.
                // Otherwise finish() so whatever app was open before locking resumes untouched.
                if (launchedFromLauncher) {
                    launchStealthHome()
                }
                finish()
            }
            VaultMode.MODE_2_GUEST,
            VaultMode.MODE_3_PRIVACY -> {
                // Clear any previous allowed package sessions and send user to clean Mode 2/3 Home
                VaultShieldService.clearAllowedSessions(applicationContext)
                launchStealthHome()
                finish()
            }
        }
    }

    private fun launchStealthHome() {
        val homeIntent = Intent(this, LauncherActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(homeIntent)
    }

    companion object {
        const val EXTRA_FROM_LAUNCHER = "extra_from_launcher"
    }
}
