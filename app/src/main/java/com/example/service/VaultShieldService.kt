package com.example.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.GatewayActivity
import com.example.MainActivity
import com.example.R
import com.example.data.db.AegisDatabase
import com.example.data.model.VaultMode
import com.example.data.security.SecurityRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class VaultShieldService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private var monitorJob: Job? = null

    private var temporarilyAllowedPackage: String? = null
    private var allowTimestampMs: Long = 0L
    private var lastInterceptedPackage: String? = null

    private val isScreenOnFlow = MutableStateFlow(true)
    private lateinit var securityRepository: SecurityRepository

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOnFlow.value = false
                    temporarilyAllowedPackage = null
                    lastInterceptedPackage = null
                    val cfg = securityRepository.securityConfig.value
                    if (cfg.isSetupComplete && cfg.isGatewayEnabled) {
                        securityRepository.setGatewayLocked(true)
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOnFlow.value = true
                    val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                    if (keyguardManager != null && !keyguardManager.isKeyguardLocked) {
                        triggerGatewayIfLocked()
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    isScreenOnFlow.value = true
                    triggerGatewayIfLocked()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        securityRepository = SecurityRepository.getInstance(applicationContext)
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenOnFlow.value = powerManager?.isInteractive ?: true

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        registerScreenReceiver()
        startAppMonitoring()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra(EXTRA_CLEAR_ALLOWED, false) == true) {
            temporarilyAllowedPackage = null
            lastInterceptedPackage = null
        }
        val allowedPkg = intent?.getStringExtra(EXTRA_ALLOW_PACKAGE)
        if (allowedPkg != null) {
            temporarilyAllowedPackage = allowedPkg
            allowTimestampMs = System.currentTimeMillis()
        }
        return START_STICKY
    }

    private fun triggerGatewayIfLocked() {
        val cfg = securityRepository.securityConfig.value
        if (cfg.isSetupComplete && cfg.isGatewayEnabled && cfg.isGatewayLocked) {
            if (Settings.canDrawOverlays(applicationContext)) {
                val gatewayIntent = Intent(applicationContext, GatewayActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                }
                try {
                    startActivity(gatewayIntent)
                } catch (_: Exception) {}
            }
        }
    }

    private fun startAppMonitoring() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            val database = AegisDatabase.getInstance(applicationContext)

            while (isActive) {
                // Pause completely while screen is off to save battery
                if (!isScreenOnFlow.value) {
                    isScreenOnFlow.first { it }
                }

                try {
                    val config = securityRepository.securityConfig.value
                    val activeMode = config.activeMode

                    // Mode 1 is Full Owner Mode: nothing is hidden or blocked
                    if (activeMode != VaultMode.MODE_1_FULL && usageStatsManager != null) {
                        val hiddenApps = database.hiddenAppDao().getAllHiddenApps().first()
                        val hiddenForCurrentMode = hiddenApps.filter { app ->
                            when (activeMode) {
                                VaultMode.MODE_1_FULL -> false
                                VaultMode.MODE_2_GUEST -> app.hideInMode2
                                VaultMode.MODE_3_PRIVACY -> app.hideInMode3
                            }
                        }.map { it.packageName }.toSet()

                        if (hiddenForCurrentMode.isNotEmpty()) {
                            val currentPkg = getForegroundPackage(usageStatsManager)
                            if (currentPkg != null) {
                                if (currentPkg == packageName) {
                                    if (System.currentTimeMillis() - allowTimestampMs > 2500L) {
                                        lastInterceptedPackage = null
                                        temporarilyAllowedPackage = null
                                    }
                                } else if (hiddenForCurrentMode.contains(currentPkg)) {
                                    if (currentPkg != temporarilyAllowedPackage && currentPkg != lastInterceptedPackage) {
                                        lastInterceptedPackage = currentPkg
                                        interceptApp(currentPkg)
                                    }
                                } else {
                                    lastInterceptedPackage = null
                                    temporarilyAllowedPackage = null
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}

                delay(600)
            }
        }
    }

    private fun getForegroundPackage(usageStatsManager: UsageStatsManager): String? {
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 3000
        val events = usageStatsManager.queryEvents(startTime, endTime)
        val event = UsageEvents.Event()
        var lastForegroundApp: String? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                lastForegroundApp = event.packageName
            }
        }
        return lastForegroundApp
    }

    private fun interceptApp(targetPackage: String) {
        val interceptIntent = Intent(applicationContext, MainActivity::class.java).apply {
            action = MainActivity.ACTION_INTERCEPT_PROTECTED_APP
            putExtra(MainActivity.EXTRA_LOCKED_PACKAGE, targetPackage)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        startActivity(interceptIntent)
    }

    private fun registerScreenReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenReceiver, filter)
        }
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Aegis 3-Mode Shield Active")
            .setContentText("Screen-wake gateway & mode privacy protection running")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aegis Shield Protection Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors screen wake gateway and mode-based app protection"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {}
        serviceScope.cancel()
    }

    companion object {
        const val CHANNEL_ID = "aegis_shield_guard_channel"
        const val NOTIFICATION_ID = 9001
        const val EXTRA_ALLOW_PACKAGE = "extra_allow_package"
        const val EXTRA_CLEAR_ALLOWED = "extra_clear_allowed"

        fun startService(context: Context) {
            try {
                val intent = Intent(context, VaultShieldService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {}
        }

        fun allowSessionForPackage(context: Context, packageName: String) {
            try {
                val intent = Intent(context, VaultShieldService::class.java).apply {
                    putExtra(EXTRA_ALLOW_PACKAGE, packageName)
                }
                context.startService(intent)
            } catch (_: Exception) {}
        }

        fun clearAllowedSessions(context: Context) {
            try {
                val intent = Intent(context, VaultShieldService::class.java).apply {
                    putExtra(EXTRA_CLEAR_ALLOWED, true)
                }
                context.startService(intent)
            } catch (_: Exception) {}
        }
    }
}
