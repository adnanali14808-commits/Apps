package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.db.AegisDatabase
import com.example.data.db.HiddenAppEntity
import com.example.data.db.MissedNotificationEntity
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
 * Intercepts and cancels notifications from apps hidden in the active Guest/Privacy Mode (Mode 2 or Mode 3),
 * and stores a private copy inside Mode 1 Vault -> Alerts tab so nothing important is lost.
 */
class AegisNotificationListenerService : NotificationListenerService() {
    private var serviceScope: CoroutineScope? = null
    private lateinit var securityRepository: SecurityRepository
    private lateinit var database: AegisDatabase

    @Volatile
    private var hiddenMapForActiveMode: Map<String, String> = emptyMap()

    @Volatile
    private var currentActiveMode: VaultMode = VaultMode.MODE_1_FULL

    override fun onListenerConnected() {
        super.onListenerConnected()
        securityRepository = SecurityRepository.getInstance(applicationContext)
        database = AegisDatabase.getInstance(applicationContext)
        securityRepository.ensureLockedOnNewBoot(applicationContext)

        observeHiddenAppsAndMode()
    }

    private fun observeHiddenAppsAndMode() {
        serviceScope?.cancel()
        val scope = CoroutineScope(Dispatchers.Default + Job())
        serviceScope = scope

        scope.launch {
            combine(
                database.hiddenAppDao().getAllHiddenApps(),
                securityRepository.securityConfig
            ) { apps: List<HiddenAppEntity>, config: SecurityConfig ->
                config.activeMode to apps
            }.collect { (mode, apps) ->
                currentActiveMode = mode
                hiddenMapForActiveMode = when (mode) {
                    VaultMode.MODE_1_FULL -> emptyMap()
                    VaultMode.MODE_2_GUEST -> apps.filter { it.hideInMode2 }.associate { it.packageName to it.appName }
                    VaultMode.MODE_3_PRIVACY -> apps.filter { it.hideInMode3 }.associate { it.packageName to it.appName }
                }
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val mode = currentActiveMode
        if (mode == VaultMode.MODE_1_FULL) return

        val targetPkg = sbn.packageName ?: return
        if (targetPkg == packageName) return

        val appNameMap = hiddenMapForActiveMode
        if (!appNameMap.containsKey(targetPkg)) return

        // Cancel immediately so it disappears from status bar, heads-up, and lock screen
        try {
            cancelNotification(sbn.key)
        } catch (_: Exception) {}

        val notification = sbn.notification ?: return
        // Skip silent group container summaries so only real messages are quarantined
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras
        val rawTitle = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawBigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val rawText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()

        val title = rawTitle.ifEmpty { appNameMap[targetPkg] ?: targetPkg }
        val body = rawBigText.ifEmpty { rawText }.ifEmpty { "Private notification intercepted" }
        val friendlyAppName = resolveFriendlyAppName(targetPkg, appNameMap[targetPkg])

        serviceScope?.launch(Dispatchers.IO) {
            try {
                database.missedNotificationDao().insertNotification(
                    MissedNotificationEntity(
                        packageName = targetPkg,
                        appName = friendlyAppName,
                        title = title,
                        content = body,
                        modeTriggered = mode.id,
                        receivedAtMs = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
            } catch (_: Exception) {}
        }
    }

    private fun resolveFriendlyAppName(pkg: String, cachedName: String?): String {
        if (!cachedName.isNullOrBlank()) return cachedName
        return try {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        serviceScope?.cancel()
        serviceScope = null
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope?.cancel()
        serviceScope = null
    }
}
