package com.singularitech.chronofit.services

import com.singularitech.chronofit.data.local.AppPolicyEntity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.local.UnlockAuthorizationEntity
import com.singularitech.chronofit.data.repository.ChronoFitRepository
import com.singularitech.chronofit.domain.policy.AccessDecision
import com.singularitech.chronofit.domain.policy.AccessPolicyEvaluator
import com.singularitech.chronofit.util.InstalledAppsProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class BlockRequest(
    val packageName: String,
    val appName: String,
    val mode: AppPolicyType,
    val requiredPushUps: Int = 0,
    val unlockDurationMinutes: Int = 10
)

class BlockingEventBus {
    private val _requests = MutableSharedFlow<BlockRequest>(extraBufferCapacity = 16)
    val requests: SharedFlow<BlockRequest> = _requests.asSharedFlow()

    fun emit(request: BlockRequest) {
        _requests.tryEmit(request)
    }
}

class ForegroundAppTracker {
    private val _currentPackage = MutableStateFlow<String?>(null)
    val currentPackage: StateFlow<String?> = _currentPackage.asStateFlow()

    fun onForegroundAppChanged(packageName: String?) {
        _currentPackage.value = packageName
    }
}

/**
 * In-memory snapshot of Room policies, unlock authorizations, and screen-time credits
 * so AccessibilityService can evaluate window transitions synchronously without blocking the UI thread.
 */
class AccessPolicyCache(
    private val repository: ChronoFitRepository,
    private val appsProvider: InstalledAppsProvider
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val policies = ConcurrentHashMap<String, AppPolicyEntity>()
    private val authorizations = ConcurrentHashMap<String, UnlockAuthorizationEntity>()
    @Volatile
    private var availableCreditSeconds: Long = 0L

    init {
        scope.launch {
            repository.policiesFlow.collect { list ->
                policies.clear()
                list.forEach { policies[it.packageName] = it }
            }
        }
        scope.launch {
            repository.authorizationsFlow.collect { list ->
                authorizations.clear()
                list.forEach { authorizations[it.packageName] = it }
            }
        }
        scope.launch {
            repository.creditsSecondsFlow.collect { seconds ->
                availableCreditSeconds = seconds
            }
        }
    }

    fun getPolicy(packageName: String): AppPolicyEntity? = policies[packageName]

    fun getAuthorization(packageName: String): UnlockAuthorizationEntity? = authorizations[packageName]

    fun evaluate(packageName: String, nowMillis: Long = System.currentTimeMillis()): AccessDecision {
        return AccessPolicyEvaluator.evaluate(
            packageName = packageName,
            policy = policies[packageName],
            unlockAuth = authorizations[packageName],
            availableCreditSeconds = availableCreditSeconds,
            nowMillis = nowMillis,
            launcherPackages = appsProvider.getLauncherPackages()
        )
    }
}
