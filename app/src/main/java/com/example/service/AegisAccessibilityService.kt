package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.MainActivity
import com.example.data.db.AegisDatabase
import com.example.data.db.HiddenAppEntity
import com.example.data.model.SecurityConfig
import com.example.data.model.VaultMode
import com.example.data.security.SecurityRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Ultra-low-power 0ms App Shield using ONLY TYPE_WINDOW_STATE_CHANGED events.
 * Zero polling during idle, scrolling, or gaming.
 * Also acts as a system-bound reboot auto-start anchor for Aegis Shield.
 */
class AegisAccessibilityService : AccessibilityService() {
    private var serviceScope: CoroutineScope? = null
    private lateinit var securityRepository: SecurityRepository

    @Volatile
    private var hiddenPackagesForActiveMode: Set<String> = emptySet()

    @Volatile
    private var currentActiveMode: VaultMode = VaultMode.MODE_1_FULL

    override fun onServiceConnected() {
        super.onServiceConnected()
        securityRepository = SecurityRepository.getInstance(applicationContext)
        securityRepository.ensureLockedOnNewBoot(applicationContext)

        val config = securityRepository.securityConfig.value
        if (config.isSetupComplete && config.isGatewayEnabled) {
            VaultShieldService.startService(applicationContext)
        }

        observeModeAndHiddenApps()
    }

    private fun observeModeAndHiddenApps() {
        serviceScope?.cancel()
        val scope = CoroutineScope(Dispatchers.Default + Job())
        serviceScope = scope

        val database = AegisDatabase.getInstance(applicationContext)
        scope.launch {
            combine(
                database.hiddenAppDao().getAllHiddenApps(),
                securityRepository.securityConfig
            ) { apps: List<HiddenAppEntity>, config: SecurityConfig ->
                config.activeMode to apps
            }.collect { (mode, apps) ->
                currentActiveMode = mode
                hiddenPackagesForActiveMode = when (mode) {
                    VaultMode.MODE_1_FULL -> emptySet()
                    VaultMode.MODE_2_GUEST -> apps.filter { it.hideInMode2 }.map { it.packageName }.toSet()
                    VaultMode.MODE_3_PRIVACY -> apps.filter { it.hideInMode3 }.map { it.packageName }.toSet()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (currentActiveMode == VaultMode.MODE_1_FULL) return

        val targetPkg = event.packageName?.toString() ?: return
        if (targetPkg == "com.android.systemui" ||
            targetPkg == "android" ||
            targetPkg.contains("inputmethod", ignoreCase = true)
        ) {
            return
        }

        ShieldSessionManager.onForegroundPackageObserved(targetPkg, packageName)

        if (targetPkg == packageName) return

        val blockedPackages = hiddenPackagesForActiveMode
        if (blockedPackages.contains(targetPkg) && ShieldSessionManager.tryAcquireIntercept(targetPkg)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            val interceptIntent = Intent(applicationContext, MainActivity::class.java).apply {
                action = MainActivity.ACTION_INTERCEPT_PROTECTED_APP
                putExtra(MainActivity.EXTRA_LOCKED_PACKAGE, targetPkg)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            try {
                startActivity(interceptIntent)
            } catch (_: Exception) {}
        }
    }

    override fun onInterrupt() {
        // No active streams to clean up
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope?.cancel()
        serviceScope = null
    }
}
