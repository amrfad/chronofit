package com.singularitech.chronofit

import android.app.Application
import com.singularitech.chronofit.data.local.ChronoFitDatabase
import com.singularitech.chronofit.data.migration.LegacyPrefsMigrator
import com.singularitech.chronofit.data.preferences.UserPreferencesRepository
import com.singularitech.chronofit.data.repository.ChronoFitRepository
import com.singularitech.chronofit.services.AccessPolicyCache
import com.singularitech.chronofit.services.BlockingEventBus
import com.singularitech.chronofit.services.ForegroundAppTracker
import com.singularitech.chronofit.util.InstalledAppsProvider
import com.singularitech.chronofit.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: ChronoFitDatabase by lazy { ChronoFitDatabase.create(application) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(application) }
    val repository: ChronoFitRepository by lazy {
        ChronoFitRepository(database.dao(), preferencesRepository)
    }
    val installedAppsProvider: InstalledAppsProvider by lazy { InstalledAppsProvider(application) }
    val permissionHelper: PermissionHelper by lazy { PermissionHelper(application) }
    val foregroundAppTracker: ForegroundAppTracker by lazy { ForegroundAppTracker() }
    val blockingEventBus: BlockingEventBus by lazy { BlockingEventBus() }
    val accessPolicyCache: AccessPolicyCache by lazy {
        AccessPolicyCache(repository, installedAppsProvider)
    }
}

class ChronoFitApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Initialize policy cache & run one-time legacy SharedPreferences migration
        container.accessPolicyCache
        appScope.launch {
            LegacyPrefsMigrator.migrateIfNeeded(
                context = this@ChronoFitApp,
                dao = container.database.dao(),
                prefsRepo = container.preferencesRepository
            )
            container.repository.expireStaleAuthorizations()
        }
    }
}
