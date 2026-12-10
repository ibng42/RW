package com.ibng.typemaster.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ibng.typemaster.ui.home.HomeScreen
import com.ibng.typemaster.ui.lessons.LessonsScreen
import com.ibng.typemaster.ui.results.ResultScreen
import com.ibng.typemaster.ui.statistics.StatisticsScreen
import com.ibng.typemaster.ui.typing.TypingScreen
import com.ibng.typemaster.ui.typing.TypingViewModel

object Routes {
    const val HOME = "home"
    const val LESSONS = "lessons"
    const val TYPING = "typing"
    const val RESULT = "result"
    const val STATISTICS = "statistics"
}

@Composable
fun TypeMasterApp() {
    val nav = rememberNavController()
    // Activity-scoped: shared by Home (config), Lessons, Typing (session) and Result.
    val vm: TypingViewModel = viewModel()

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                vm = vm,
                onStart = {
                    vm.startTest()
                    nav.navigate(Routes.TYPING)
                },
                onLessons = { nav.navigate(Routes.LESSONS) },
                onStatistics = { nav.navigate(Routes.STATISTICS) }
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
