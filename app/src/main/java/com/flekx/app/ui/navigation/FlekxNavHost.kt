package com.flekx.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.flekx.app.ui.coach.CoachScreen
import com.flekx.app.ui.nutrition.NutritionScreen
import com.flekx.app.ui.pushup.PushUpCounterScreen
import com.flekx.app.ui.today.TodayScreen
import com.flekx.app.ui.trends.TrendsScreen
import com.flekx.app.ui.workouts.ActiveWorkoutScreen
import com.flekx.app.ui.workouts.WorkoutsScreen

enum class FlekxTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    TODAY("today", "Today", Icons.Rounded.Home),
    NUTRITION("nutrition", "Nutrition", Icons.Rounded.Restaurant),
    WORKOUTS("workouts", "Workouts", Icons.Rounded.FitnessCenter),
    COACH("coach", "Coach", Icons.Rounded.AutoAwesome),
    TRENDS("trends", "Trends", Icons.Rounded.QueryStats),
}

const val ACTIVE_WORKOUT_ROUTE = "active_workout/{templateId}"
const val PUSHUP_COUNTER_ROUTE = "pushup_counter"

@Composable
fun FlekxNavHost(
    navController: NavHostController,
    openNutritionSearch: Boolean,
    onNutritionSearchHandled: () -> Unit,
    onOpenNutritionSearch: () -> Unit,
    onNavigateTab: (FlekxTab) -> Unit,
    onStartWorkout: (Long) -> Unit,
    onOpenPushUpCounter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = FlekxTab.TODAY.route,
        modifier = modifier,
    ) {
        composable(FlekxTab.TODAY.route) {
            TodayScreen(
                onQuickLogFood = onOpenNutritionSearch,
                onStartWorkout = onStartWorkout,
                onOpenWorkouts = { onNavigateTab(FlekxTab.WORKOUTS) },
                onOpenCoach = { onNavigateTab(FlekxTab.COACH) },
                onOpenPushUpCounter = onOpenPushUpCounter,
            )
        }
        composable(FlekxTab.NUTRITION.route) {
            NutritionScreen(
                openSearchOnLaunch = openNutritionSearch,
                onSearchHandled = onNutritionSearchHandled,
            )
        }
        composable(FlekxTab.WORKOUTS.route) {
            WorkoutsScreen(
                onStartWorkout = onStartWorkout,
            )
        }
        composable(FlekxTab.COACH.route) {
            CoachScreen()
        }
        composable(FlekxTab.TRENDS.route) {
            TrendsScreen()
        }
        composable(
            route = ACTIVE_WORKOUT_ROUTE,
            arguments = listOf(navArgument("templateId") { type = NavType.LongType }),
        ) {
            ActiveWorkoutScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(PUSHUP_COUNTER_ROUTE) {
            PushUpCounterScreen(
                onBack = { navController.popBackStack() },
            )
        }
    }
}
