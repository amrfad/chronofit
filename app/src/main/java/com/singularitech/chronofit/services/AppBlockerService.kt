package com.singularitech.chronofit.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.singularitech.chronofit.ChronoFitApp
import com.singularitech.chronofit.MainActivity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.domain.policy.AccessDecision
import com.singularitech.chronofit.domain.policy.ExcludedPackages
import com.singularitech.chronofit.ui.BlockingOverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class AppBlockerService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lastBlockTimestamps = ConcurrentHashMap<String, Long>()
    private lateinit var blockingPopupManager: BlockingPopupManager

    private val appContainer
        get() = (application as ChronoFitApp).container

    override fun onCreate() {
        super.onCreate()
        blockingPopupManager = BlockingPopupManager(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            notificationTimeout = 100
        }

        serviceScope.launch(Dispatchers.IO) {
            appContainer.repository.expireStaleAuthorizations()
        }

        serviceScope.launch {
            appContainer.blockingEventBus.requests.collect { request ->
                triggerBlock(request)
            }
        }

        AppMonitoringService.tryStart(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        val launchers = appContainer.installedAppsProvider.getLauncherPackages()
        if (ExcludedPackages.isExcluded(pkg, launchers)) {
            // Only dismiss if ChronoFit's MainActivity actually opened (ignore the overlay's own FrameLayout event)
            if (pkg == ExcludedPackages.CHRONOFIT_PACKAGE &&
                event.className?.toString() == MainActivity::class.java.name
            ) {
                blockingPopupManager.dismiss()
            }
            if (pkg != ExcludedPackages.CHRONOFIT_PACKAGE) {
                appContainer.foregroundAppTracker.onForegroundAppChanged(null)
            }
            return
        }

        appContainer.foregroundAppTracker.onForegroundAppChanged(pkg)

        when (val decision = appContainer.accessPolicyCache.evaluate(pkg)) {
            is AccessDecision.Allow,
            is AccessDecision.AllowAndTrackEarn -> {
                if (blockingPopupManager.isShowingFor(pkg)) {
                    blockingPopupManager.dismiss()
                }
            }

            is AccessDecision.BlockForEarn -> {
                triggerBlock(
                    BlockRequest(
                        packageName = decision.packageName,
                        appName = decision.appName,
                        mode = AppPolicyType.EARN_SCREEN_TIME
                    )
                )
            }

            is AccessDecision.BlockForPushUpUnlock -> {
                triggerBlock(
                    BlockRequest(
                        packageName = decision.packageName,
                        appName = decision.appName,
                        mode = AppPolicyType.PUSHUP_TO_UNLOCK,
                        requiredPushUps = decision.requiredPushUps,
                        unlockDurationMinutes = decision.unlockDurationMinutes
                    )
                )
            }
        }
    }

    private fun triggerBlock(request: BlockRequest) {
        if (blockingPopupManager.isShowing()) return

        val now = System.currentTimeMillis()
        val last = lastBlockTimestamps[request.packageName] ?: 0L
        if (now - last < BLOCK_DEBOUNCE_MS) return
        lastBlockTimestamps[request.packageName] = now

        // Always return to Home first, then display the popup so it stays until user clicks
        performGlobalAction(GLOBAL_ACTION_HOME)

        mainHandler.postDelayed({
            if (Settings.canDrawOverlays(this)) {
                serviceScope.launch {
                    val settings = runCatching {
                        appContainer.preferencesRepository.getSettings()
                    }.getOrDefault(UserSettings())
                    val cooldown = runCatching {
                        appContainer.repository.getRemainingBypassCooldownSeconds()
                    }.getOrDefault(0L)
                    val icon = appContainer.installedAppsProvider.getAppIcon(request.packageName)

                    blockingPopupManager.show(
                        request = request,
                        appIcon = icon,
                        settings = settings,
                        cooldownRemainingSeconds = cooldown,
                        onStartExercise = {
                            val mainIntent = MainActivity.createExerciseIntent(
                                context = this@AppBlockerService,
                                mode = request.mode,
                                targetPackage = request.packageName,
                                targetAppName = request.appName,
                                targetReps = if (request.mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
                                    request.requiredPushUps
                                } else {
                                    null
                                },
                                unlockDurationMinutes = request.unlockDurationMinutes
                            )
                            startActivity(mainIntent)
                        },
                        onDismiss = {
                            // User stays on Home
                        },
                        onEmergencyBypass = {
                            serviceScope.launch(Dispatchers.IO) {
                                val granted = appContainer.repository.tryEmergencyBypass(request.packageName)
                                if (granted) {
                                    appContainer.installedAppsProvider.launchApp(request.packageName)
                                }
                            }
                        }
                    )
                }
            } else {
                val intent = BlockingOverlayActivity.createIntent(
                    context = this,
                    packageName = request.packageName,
                    appName = request.appName,
                    mode = request.mode,
                    requiredPushUps = request.requiredPushUps,
                    unlockDurationMinutes = request.unlockDurationMinutes
                )
                startActivity(intent)
            }
        }, HOME_TRANSITION_DELAY_MS)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        blockingPopupManager.dismiss()
        serviceScope.cancel()
    }

    companion object {
        private const val BLOCK_DEBOUNCE_MS = 1200L
        private const val HOME_TRANSITION_DELAY_MS = 350L
    }
}
