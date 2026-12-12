package com.singularitech.chronofit.services

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.singularitech.chronofit.ChronoFitApp
import com.singularitech.chronofit.MainActivity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.domain.policy.AccessDecision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AppMonitoringService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private lateinit var usageStatsManager: UsageStatsManager

    private val appContainer
        get() = (application as ChronoFitApp).container

    override fun onCreate() {
        super.onCreate()
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (monitorJob?.isActive != true) {
            startMonitoringLoop()
        }
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        monitorJob = serviceScope.launch {
            var lastTickMillis = System.currentTimeMillis()
            while (isActive) {
                delay(TICK_INTERVAL_MS)
                val now = System.currentTimeMillis()
                val elapsedSeconds = ((now - lastTickMillis) / 1000L).coerceIn(1L, 10L)
                lastTickMillis = now

                // Expire any authorizations whose unlock window has elapsed
                appContainer.repository.expireStaleAuthorizations()

                val currentPkg = resolveCurrentForegroundPackage(now) ?: continue
                when (val decision = appContainer.accessPolicyCache.evaluate(currentPkg, now)) {
                    is AccessDecision.AllowAndTrackEarn -> {
                        val remaining = appContainer.repository.deductCreditSeconds(elapsedSeconds, currentPkg)
                        if (remaining <= 0L) {
                            val appName = appContainer.accessPolicyCache.getPolicy(currentPkg)?.appName
                                ?: appContainer.installedAppsProvider.getAppLabel(currentPkg)
                            appContainer.blockingEventBus.emit(
                                BlockRequest(
                                    packageName = currentPkg,
                                    appName = appName,
                                    mode = AppPolicyType.EARN_SCREEN_TIME
                                )
                            )
                        }
                    }

                    is AccessDecision.BlockForEarn -> {
                        appContainer.blockingEventBus.emit(
                            BlockRequest(
                                packageName = decision.packageName,
                                appName = decision.appName,
                                mode = AppPolicyType.EARN_SCREEN_TIME
                            )
                        )
                    }

                    is AccessDecision.BlockForPushUpUnlock -> {
                        appContainer.blockingEventBus.emit(
                            BlockRequest(
                                packageName = decision.packageName,
                                appName = decision.appName,
                                mode = AppPolicyType.PUSHUP_TO_UNLOCK,
                                requiredPushUps = decision.requiredPushUps,
                                unlockDurationMinutes = decision.unlockDurationMinutes
                            )
                        )
                    }

                    is AccessDecision.Allow -> Unit
                }
            }
        }
    }

    private fun resolveCurrentForegroundPackage(now: Long): String? {
        appContainer.foregroundAppTracker.currentPackage.value?.let { return it }
        if (!appContainer.permissionHelper.hasUsageStatsPermission()) return null

        val events = runCatching {
            usageStatsManager.queryEvents(now - 10_000L, now)
        }.getOrNull() ?: return null

        val event = UsageEvents.Event()
        var latestResumed: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                latestResumed = event.packageName
            }
        }
        return latestResumed
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "ChronoFit Protection",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Monitors active screen-time credits and push-up app locks."
            setShowBadge(false)
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ChronoFit Active")
            .setContentText("Monitoring app limits and push-up locks")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "AppMonitoringService"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "chronofit_monitoring"
        private const val TICK_INTERVAL_MS = 2000L

        fun tryStart(context: Context) {
            val intent = Intent(context, AppMonitoringService::class.java)
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    e is ForegroundServiceStartNotAllowedException
                ) {
                    Log.w(TAG, "Cannot start foreground service from background right now", e)
                } else {
                    Log.w(TAG, "Failed to start AppMonitoringService", e)
                }
            }
        }
    }
}
