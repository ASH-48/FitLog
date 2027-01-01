package com.example.fitlog.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.fitlog.di.AppContainer
import com.example.fitlog.domain.model.ThemeChoice
import com.example.fitlog.ui.common.SnowEdge
import com.example.fitlog.ui.common.SnowfallOverlay
import com.example.fitlog.ui.debt.DebtViewModel
import com.example.fitlog.ui.stats.StatsScreen
import com.example.fitlog.ui.stats.StatsViewModel
import com.example.fitlog.ui.feed.FeedScreen
import com.example.fitlog.ui.feed.FeedViewModel
import com.example.fitlog.ui.greeting.LaunchGreetingOverlay
import com.example.fitlog.ui.greeting.dayPlanSummary
import com.example.fitlog.ui.imports.ImportScreen
import com.example.fitlog.ui.imports.ImportViewModel
import com.example.fitlog.ui.notifications.NotificationsScreen
import com.example.fitlog.ui.notifications.NotificationsViewModel
import com.example.fitlog.ui.onboarding.OnboardingScreen
import com.example.fitlog.ui.plans.AboutScreen
import com.example.fitlog.ui.plans.ExercisesScreen
import com.example.fitlog.ui.plans.PlansScreen
import com.example.fitlog.ui.plans.PlansViewModel
import com.example.fitlog.ui.plans.WeeklyScheduleScreen
import com.example.fitlog.ui.today.TodayScreen
import com.example.fitlog.ui.today.TodayViewModel
import com.example.fitlog.ui.update.UpdateAvailableDialog
import com.example.fitlog.ui.update.UpdateViewModel

private object Routes {
    const val TODAY = "today"
    const val FEED = "feed"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val IMPORT = "import"
    const val WEEKLY_SCHEDULE = "weekly_schedule"
    const val EXERCISES = "exercises"
    const val NOTIFICATIONS = "notifications"
    const val ABOUT = "about"
}

private class BottomTab(
    val route: String,
    val label: String,
    val mainTab: MainTab,
    val icon: @Composable () -> Unit
)

private val tabs = listOf(
    BottomTab(Routes.TODAY, "Сегодня", MainTab.TODAY) {
        Text("☀️", style = MaterialTheme.typography.titleLarge)
    },
    BottomTab(Routes.FEED, "Лента", MainTab.FEED) {
        Text("📰", style = MaterialTheme.typography.titleLarge)
    },
    BottomTab(Routes.STATS, "Статистика", MainTab.STATS) {
        Icon(Icons.Rounded.Insights, contentDescription = null)
    },
    BottomTab(Routes.SETTINGS, "Настройки", MainTab.SETTINGS) {
        Text("⚙️", style = MaterialTheme.typography.titleLarge)
    }
)

@Composable
fun FitLogApp(container: AppContainer) {
    val navController = rememberNavController()
    val tabReselect = remember { TabReselectChannels() }
    val appSettings by container.settingsRepository.settings.collectAsState()
    val needsOnboarding = !appSettings.isOnboardingCompleted || appSettings.userName.isBlank()
    // Приветствие показываем один раз за запуск, только если профиль уже заполнен.
    var showLaunchGreeting by rememberSaveable { mutableStateOf(!needsOnboarding) }

    val openTodayRequests by container.openTodayRequests.collectAsState()
    LaunchedEffect(openTodayRequests, needsOnboarding) {
        if (!needsOnboarding && openTodayRequests > 0) {
            navController.navigate(Routes.TODAY) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // Живёт на уровне Activity: секундомер не сбрасывается при переключении вкладок.
    val todayViewModel: TodayViewModel = viewModel {
        TodayViewModel(
            repository = container.workoutRepository,
            planRepository = container.planRepository,
            settingsRepository = container.settingsRepository,
            calculateDebt = container.calculateDebtUseCase,
            usageProvider = container.screenTimeTracker,
            calculatePenalty = container.calculateTikTokPenaltyUseCase,
            stopwatchStore = container.stopwatchStore
        )
    }

    // Один экземпляр для «Настроек» и их подэкранов.
    val plansViewModel: PlansViewModel = viewModel {
        PlansViewModel(
            settingsRepository = container.settingsRepository,
            planRepository = container.planRepository,
            workoutRepository = container.workoutRepository,
            backupRepository = container.backupRepository,
            usageProvider = container.screenTimeTracker,
            calculatePenalty = container.calculateTikTokPenaltyUseCase
        )
    }

    val updateViewModel: UpdateViewModel = viewModel {
        UpdateViewModel(
            updateManager = container.appUpdateManager,
            checkForUpdates = container.checkForUpdatesUseCase,
            settingsRepository = container.settingsRepository
        )
    }
    LaunchedEffect(Unit) {
        updateViewModel.checkOnLaunch()
    }

    val openUpdateRequests by container.openUpdateRequests.collectAsState()
    LaunchedEffect(openUpdateRequests) {
        if (openUpdateRequests > 0) {
            updateViewModel.openUpdateFromNotification()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (needsOnboarding) {
            OnboardingScreen(
                onComplete = { name, age ->
                    container.settingsRepository.setUserProfile(name, age)
                }
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.TODAY,
                        modifier = Modifier.weight(1f),
                        // Мгновенное переключение: без полупрозрачного наложения вкладок.
                        enterTransition = { EnterTransition.None },
                        exitTransition = { ExitTransition.None },
                        popEnterTransition = { EnterTransition.None },
                        popExitTransition = { ExitTransition.None }
                    ) {
                        composable(Routes.TODAY) {
                            TodayScreen(
                                viewModel = todayViewModel,
                                resetRequests = tabReselect.channel(MainTab.TODAY)
                            )
                        }
                        composable(Routes.FEED) {
                            val viewModel: FeedViewModel = viewModel {
                                FeedViewModel(
                                    repository = container.workoutRepository,
                                    settingsRepository = container.settingsRepository,
                                    calculateDebt = container.calculateDebtUseCase
                                )
                            }
                            FeedScreen(
                                viewModel = viewModel,
                                resetRequests = tabReselect.channel(MainTab.FEED)
                            )
                        }
                        composable(Routes.STATS) {
                            val debtViewModel: DebtViewModel = viewModel {
                                DebtViewModel(
                                    repository = container.workoutRepository,
                                    settingsRepository = container.settingsRepository,
                                    calculateDebt = container.calculateDebtUseCase
                                )
                            }
                            val statsViewModel: StatsViewModel = viewModel {
                                StatsViewModel(
                                    repository = container.workoutRepository,
                                    settingsRepository = container.settingsRepository
                                )
                            }
                            StatsScreen(
                                statsViewModel = statsViewModel,
                                debtViewModel = debtViewModel,
                                resetRequests = tabReselect.channel(MainTab.STATS)
                            )
                        }
                        composable(Routes.SETTINGS) {
                            PlansScreen(
                                viewModel = plansViewModel,
                                updateViewModel = updateViewModel,
                                resetRequests = tabReselect.channel(MainTab.SETTINGS),
                                onOpenImport = { navController.navigate(Routes.IMPORT) },
                                onOpenWeeklySchedule = { navController.navigate(Routes.WEEKLY_SCHEDULE) },
                                onOpenExercises = { navController.navigate(Routes.EXERCISES) },
                                onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                onOpenAbout = { navController.navigate(Routes.ABOUT) }
                            )
                        }
                        composable(Routes.IMPORT) {
                            val viewModel: ImportViewModel = viewModel {
                                ImportViewModel(container.workoutRepository, container.importTextUseCase)
                            }
                            ImportScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.WEEKLY_SCHEDULE) {
                            WeeklyScheduleScreen(
                                viewModel = plansViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.EXERCISES) {
                            ExercisesScreen(
                                viewModel = plansViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.NOTIFICATIONS) {
                            val viewModel: NotificationsViewModel = viewModel {
                                NotificationsViewModel(
                                    notificationRepository = container.notificationRepository,
                                    settingsRepository = container.settingsRepository,
                                    reminderScheduler = container.reminderScheduler,
                                    reminderNotifier = container.reminderNotifier,
                                    reminderContentFactory = container.reminderContentFactory,
                                    usageProvider = container.screenTimeTracker
                                )
                            }
                            NotificationsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.ABOUT) {
                            AboutScreen(onBack = { navController.popBackStack() })
                        }
                    }

                    val backStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = backStackEntry?.destination?.route
                    val selectedRoute = when (currentRoute) {
                        Routes.IMPORT,
                        Routes.WEEKLY_SCHEDULE,
                        Routes.EXERCISES,
                        Routes.NOTIFICATIONS,
                        Routes.ABOUT -> Routes.SETTINGS

                        else -> currentRoute
                    }

                    Box {
                        NavigationBar {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = selectedRoute == tab.route,
                                    onClick = {
                                        if (selectedRoute == tab.route) {
                                            // Повторный тап: на корень вкладки + сигнал сброса.
                                            navController.popBackStack(tab.route, inclusive = false)
                                            tabReselect.notify(tab.mainTab)
                                        } else {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = { tab.icon() },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                        if (appSettings.winterMode) {
                            SnowEdge(modifier = Modifier.align(Alignment.TopCenter))
                        }
                    }
                }

                if (appSettings.winterMode) {
                    SnowfallOverlay(modifier = Modifier.fillMaxSize())
                }
            }
        }

        if (showLaunchGreeting && !needsOnboarding) {
            LaunchGreetingHost(
                userName = appSettings.userName,
                theme = appSettings.theme,
                todayViewModel = todayViewModel,
                onDismiss = { showLaunchGreeting = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (!needsOnboarding && !showLaunchGreeting) {
        UpdateAvailableDialog(updateViewModel)
    }
}

@Composable
private fun LaunchGreetingHost(
    userName: String,
    theme: ThemeChoice,
    todayViewModel: TodayViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by todayViewModel.uiState.collectAsState()
    LaunchGreetingOverlay(
        userName = userName,
        daySummary = if (!state.isLoading) {
            dayPlanSummary(state.plannedExerciseCount)
        } else {
            null
        },
        theme = theme,
        onDismiss = onDismiss,
        modifier = modifier
    )
}
