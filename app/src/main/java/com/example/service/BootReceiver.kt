package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.security.PermissionManager
import com.example.data.security.SecurityRepository

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val securityRepository = SecurityRepository.getInstance(context)
            val config = securityRepository.securityConfig.value
            if (config.isSetupComplete && config.isGatewayEnabled) {
                securityRepository.setGatewayLocked(true)
            }

            val permissionManager = PermissionManager(context)
            if (config.isSetupComplete && (permissionManager.hasUsageStatsPermission() || config.isGatewayEnabled)) {
                VaultShieldService.startService(context)
            }
        }
    }
}
