package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.GatewayActivity
import com.example.data.security.PermissionManager
import com.example.data.security.SecurityRepository

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_USER_UNLOCKED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == ACTION_QUICKBOOT_POWERON ||
            action == ACTION_HTC_QUICKBOOT_POWERON
        ) {
            val appContext = context.applicationContext
            val securityRepository = SecurityRepository.getInstance(appContext)
            securityRepository.ensureLockedOnNewBoot(appContext)

            val config = securityRepository.securityConfig.value
            if (config.isSetupComplete && config.isGatewayEnabled &&
                action != Intent.ACTION_USER_UNLOCKED
            ) {
                securityRepository.setGatewayLocked(true)
            }

            val permissionManager = PermissionManager(appContext)
            if (config.isSetupComplete && (
                    permissionManager.hasUsageStatsPermission() ||
                        permissionManager.isAccessibilityServiceEnabled() ||
                        config.isGatewayEnabled
                    )
            ) {
                VaultShieldService.startService(appContext)
            }

            val updatedConfig = securityRepository.securityConfig.value
            if ((action == Intent.ACTION_USER_UNLOCKED || action == Intent.ACTION_BOOT_COMPLETED) &&
                updatedConfig.isSetupComplete &&
                updatedConfig.isGatewayEnabled &&
                updatedConfig.isGatewayLocked &&
                Settings.canDrawOverlays(appContext)
            ) {
                try {
                    val gatewayIntent = Intent(appContext, GatewayActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                    appContext.startActivity(gatewayIntent)
                } catch (_: Exception) {}
            }
        }
    }

    companion object {
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        private const val ACTION_HTC_QUICKBOOT_POWERON = "com.htc.intent.action.QUICKBOOT_POWERON"
    }
}
