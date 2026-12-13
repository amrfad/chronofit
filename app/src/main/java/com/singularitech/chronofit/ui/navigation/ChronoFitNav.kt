package com.singularitech.chronofit.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.singularitech.chronofit.AppContainer
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.ui.apps.AppsScreen
import com.singularitech.chronofit.ui.components.ChronoHairlineDivider
import com.singularitech.chronofit.ui.exercise.ExerciseScreen
import com.singularitech.chronofit.ui.exercise.ExerciseSessionArgs
import com.singularitech.chronofit.ui.home.HomeScreen
import com.singularitech.chronofit.ui.lock.LockScreen
import com.singularitech.chronofit.ui.permissions.PermissionsScreen
import com.singularitech.chronofit.ui.settings.SettingsScreen
import com.singularitech.chronofit.util.InstalledAppInfo
import kotlinx.coroutines.launch

private enum class TopTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    LOCK("lock", "Lock", Icons.Rounded.Lock),
    APPS("apps", "Apps", Icons.Rounded.Apps),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

@Composable
fun ChronoFitNavHost(
    container: AppContainer,
    pendingExerciseArgs: ExerciseSessionArgs?,
    onConsumedPendingExercise: () -> Unit
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    val creditsSeconds by container.repository.creditsSecondsFlow.collectAsState(initial = 0L)
    val policies by container.repository.policiesFlow.collectAsState(initial = emptyList())
    val authorizations by container.repository.authorizationsFlow.collectAsState(initial = emptyList())
    val settings by container.repository.settingsFlow.collectAsState(initial = UserSettings())
    val todayReps by container.repository.observeTodayReps().collectAsState(initial = 0)
    val todaySessions by container.repository.observeTodaySessionCount().collectAsState(initial = 0)

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var permissionStatus by remember { mutableStateOf(container.permissionHelper.getStatus()) }

    LaunchedEffect(Unit) {
        installedApps = container.installedAppsProvider.getLaunchableApps()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionStatus = container.permissionHelper.getStatus()
    }

    fun navigateToExercise(args: ExerciseSessionArgs) {
        val pkg = Uri.encode(args.targetPackage.orEmpty())
        val appName = Uri.encode(args.targetAppName.orEmpty())
        val targetReps = args.targetReps ?: -1
        navController.navigate(
            "exercise/${args.mode.name}?pkg=$pkg&appName=$appName&reps=$targetReps&duration=${args.unlockDurationMinutes}"
        )
    }

    LaunchedEffect(pendingExerciseArgs) {
        if (pendingExerciseArgs != null) {
            navigateToExercise(pendingExerciseArgs)
            onConsumedPendingExercise()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = TopTab.entries.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                Column {
                    ChronoHairlineDivider()
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.background,
                        tonalElevation = 0.dp
                    ) {
                        TopTab.entries.forEach { tab ->
                            val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == tab.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopTab.HOME.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(TopTab.HOME.route) {
                HomeScreen(
                    creditsSeconds = creditsSeconds,
                    policies = policies,
                    authorizations = authorizations,
                    settings = settings,
                    todayReps = todayReps,
                    todaySessions = todaySessions,
                    permissionStatus = permissionStatus,
                    onOpenPermissions = { navController.navigate("permissions") },
                    onStartEarnExercise = {
                        navigateToExercise(ExerciseSessionArgs(mode = AppPolicyType.EARN_SCREEN_TIME))
                    },
                    onOpenLockTab = {
                        navController.navigate(TopTab.LOCK.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenAppsTab = {
                        navController.navigate(TopTab.APPS.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onUnlockWithPushUps = { policy ->
                        navigateToExercise(
                            ExerciseSessionArgs(
                                mode = AppPolicyType.PUSHUP_TO_UNLOCK,
                                targetPackage = policy.packageName,
                                targetAppName = policy.appName,
                                targetReps = policy.requiredPushUps,
                                unlockDurationMinutes = policy.unlockDurationMinutes
                            )
                        )
                    }
                )
            }

            composable(TopTab.LOCK.route) {
                LockScreen(
                    installedApps = installedApps,
                    policies = policies,
                    authorizations = authorizations,
                    settings = settings,
                    onLockApp = { pkg, name, reps, duration ->
                        scope.launch {
                            container.repository.activateManualLock(pkg, name, reps, duration)
                        }
                    },
                    onUnlockWithPushUps = { policy ->
                        navigateToExercise(
                            ExerciseSessionArgs(
                                mode = AppPolicyType.PUSHUP_TO_UNLOCK,
                                targetPackage = policy.packageName,
                                targetAppName = policy.appName,
                                targetReps = policy.requiredPushUps,
                                unlockDurationMinutes = policy.unlockDurationMinutes
                            )
                        )
                    },
                    onRelockApp = { pkg ->
                        scope.launch { container.repository.relockApp(pkg) }
                    },
                    onRemoveLock = { pkg ->
                        scope.launch { container.repository.removeManualLock(pkg) }
                    }
                )
            }

            composable(TopTab.APPS.route) {
                AppsScreen(
                    installedApps = installedApps,
                    policies = policies,
                    settings = settings,
                    onSavePolicy = { policy ->
                        scope.launch { container.repository.savePolicy(policy) }
                    },
                    onRemovePolicy = { pkg ->
                        scope.launch { container.repository.removePolicy(pkg) }
                    }
                )
            }

            composable(TopTab.SETTINGS.route) {
                SettingsScreen(
                    settings = settings,
                    permissionStatus = permissionStatus,
                    onSetMinutesPerPushUp = { mins ->
                        scope.launch { container.preferencesRepository.setMinutesPerPushUp(mins) }
                    },
                    onSetDefaultLockPushUps = { reps ->
                        scope.launch { container.preferencesRepository.setDefaultLockPushUps(reps) }
                    },
                    onSetDefaultUnlockDuration = { mins ->
                        scope.launch { container.preferencesRepository.setDefaultUnlockDurationMinutes(mins) }
                    },
                    onSetThemeMode = { mode ->
                        scope.launch { container.preferencesRepository.setThemeMode(mode) }
                    },
                    onSetEmergencyBypassEnabled = { enabled ->
                        scope.launch { container.preferencesRepository.setEmergencyBypassEnabled(enabled) }
                    },
                    onSetEmergencyBypassMinutes = { mins ->
                        scope.launch { container.preferencesRepository.setEmergencyBypassMinutes(mins) }
                    },
                    onOpenPermissions = { navController.navigate("permissions") },
                    onDisableAllRestrictions = {
                        scope.launch { container.repository.disableAllRestrictions() }
                    }
                )
            }

            composable("permissions") {
                PermissionsScreen(
                    status = permissionStatus,
                    permissionHelper = container.permissionHelper,
                    onRefreshStatus = { permissionStatus = container.permissionHelper.getStatus() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "exercise/{mode}?pkg={pkg}&appName={appName}&reps={reps}&duration={duration}",
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType },
                    navArgument("pkg") { type = NavType.StringType; defaultValue = "" },
                    navArgument("appName") { type = NavType.StringType; defaultValue = "" },
                    navArgument("reps") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("duration") { type = NavType.IntType; defaultValue = 10 }
                )
            ) { entry ->
                val modeStr = entry.arguments?.getString("mode") ?: AppPolicyType.EARN_SCREEN_TIME.name
                val mode = runCatching { AppPolicyType.valueOf(modeStr) }
                    .getOrDefault(AppPolicyType.EARN_SCREEN_TIME)
                val pkg = entry.arguments?.getString("pkg")?.takeIf { it.isNotBlank() }
                val appName = entry.arguments?.getString("appName")?.takeIf { it.isNotBlank() }
                val reps = entry.arguments?.getInt("reps")?.takeIf { it > 0 }
                val duration = entry.arguments?.getInt("duration") ?: 10

                ExerciseScreen(
                    args = ExerciseSessionArgs(
                        mode = mode,
                        targetPackage = pkg,
                        targetAppName = appName,
                        targetReps = reps,
                        unlockDurationMinutes = duration
                    ),
                    container = container,
                    minutesPerPushUp = settings.minutesPerPushUp,
                    onFinished = { navController.popBackStack() }
                )
            }
        }
    }
}
