package com.flekx.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.flekx.app.ui.navigation.FlekxNavHost
import com.flekx.app.ui.navigation.FlekxTab
import com.flekx.app.ui.navigation.PUSHUP_COUNTER_ROUTE
import com.flekx.app.ui.theme.LimeTonal
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.TextSecondary

@Composable
fun FlekxApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isFullScreenOverlay = currentRoute?.startsWith("active_workout") == true ||
        currentRoute == PUSHUP_COUNTER_ROUTE
    val haptics = LocalHapticFeedback.current
    var openNutritionSearch by remember { mutableStateOf(false) }

    fun navigateToTab(tab: FlekxTab) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = OledBlack,
        bottomBar = {
            if (!isFullScreenOverlay) {
                NavigationBar(containerColor = Surface1) {
                    FlekxTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(tab) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NeonLime,
                                selectedTextColor = NeonLime,
                                indicatorColor = LimeTonal,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        FlekxNavHost(
            navController = navController,
            openNutritionSearch = openNutritionSearch,
            onNutritionSearchHandled = { openNutritionSearch = false },
            onOpenNutritionSearch = {
                openNutritionSearch = true
                navigateToTab(FlekxTab.NUTRITION)
            },
            onNavigateTab = ::navigateToTab,
            onStartWorkout = { templateId ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                navController.navigate("active_workout/$templateId")
            },
            onOpenPushUpCounter = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                navController.navigate(PUSHUP_COUNTER_ROUTE)
            },
            modifier = Modifier.padding(innerPadding),
        )
    }
}
