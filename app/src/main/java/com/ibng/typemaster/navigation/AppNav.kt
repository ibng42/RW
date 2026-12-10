package com.ibng.typemaster.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibng.typemaster.data.preferences.AppPreferences
import com.ibng.typemaster.data.preferences.AppSettings
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ibng.typemaster.ui.home.HomeScreen
import com.ibng.typemaster.ui.lessons.LessonsScreen
import com.ibng.typemaster.ui.results.ResultScreen
import com.ibng.typemaster.ui.statistics.StatisticsScreen
import com.ibng.typemaster.ui.settings.SettingsScreen
import com.ibng.typemaster.ui.progress.ProgressScreen
import com.ibng.typemaster.ui.typing.TypingScreen
import com.ibng.typemaster.ui.typing.TypingViewModel

object Routes {
    const val HOME = "home"
    const val LESSONS = "lessons"
    const val TYPING = "typing"
    const val RESULT = "result"
    const val STATISTICS = "statistics"
    const val SETTINGS = "settings"
    const val PROGRESS = "progress"
}

@Composable
fun TypeMasterApp() {
    val nav = rememberNavController()
    // Activity-scoped: shared by Home (config), Lessons, Typing (session) and Result.
    val vm: TypingViewModel = viewModel()
    val context = LocalContext.current
    val appPreferences = remember(context) { AppPreferences(context.applicationContext) }
    val appSettingsState = appPreferences.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val appSettings = appSettingsState.value
    LaunchedEffect(appSettings) {
        vm.applyAppSettings(appSettings.fontScale, appSettings.typingWidth, appSettings.showTimer, appSettings.showKeyboard)
    }

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                vm = vm,
                onStart = {
                    vm.startTest()
                    nav.navigate(Routes.TYPING)
                },
                onLessons = { nav.navigate(Routes.LESSONS) },
                onStatistics = { nav.navigate(Routes.STATISTICS) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
                onProgress = { nav.navigate(Routes.PROGRESS) }
            )
        }
        composable(Routes.LESSONS) {
            LessonsScreen(
                onBack = { nav.popBackStack() },
                onStart = { lesson ->
                    vm.startLesson(lesson)
                    nav.navigate(Routes.TYPING)
                }
            )
        }
        composable(Routes.TYPING) {
            TypingScreen(
                vm = vm,
                onExit = {
                    vm.abort()
                    nav.popBackStack()
                },
                onFinished = {
                    nav.navigate(Routes.RESULT) { popUpTo(Routes.HOME) }
                }
            )
        }
        composable(Routes.STATISTICS) {
            StatisticsScreen(vm = vm, onBack = { nav.popBackStack() })
        }
        composable(Routes.SETTINGS) { SettingsScreen(onBack = { nav.popBackStack() }) }
        composable(Routes.PROGRESS) { ProgressScreen(vm = vm, onBack = { nav.popBackStack() }) }
        composable(Routes.RESULT) {
            ResultScreen(
                vm = vm,
                onRetry = {
                    vm.restart()
                    nav.navigate(Routes.TYPING) { popUpTo(Routes.HOME) }
                },
                onHome = { nav.popBackStack(Routes.HOME, false) }
            )
        }
    }
}
