package com.tidalwatch.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.tidalwatch.ui.screens.ChartScreen
import com.tidalwatch.ui.screens.DashboardScreen
import com.tidalwatch.ui.screens.MoonScreen
import com.tidalwatch.ui.screens.OrganizeScreen
import com.tidalwatch.ui.screens.WeatherPlaceScreen
import com.tidalwatch.ui.screens.WeatherScreen
import com.tidalwatch.ui.screens.PhotoScreen
import com.tidalwatch.ui.screens.PortsScreen
import com.tidalwatch.ui.screens.SettingsScreen
import com.tidalwatch.ui.screens.UpcomingScreen
import com.tidalwatch.ui.viewmodel.PortsViewModel
import com.tidalwatch.ui.viewmodel.SettingsViewModel
import com.tidalwatch.ui.viewmodel.TideViewModel

/**
 * Navigation Wear OS : glisser vers la droite = retour (geste système natif),
 * transitions fournies par SwipeDismissableNavHost.
 */
@Composable
fun TidalNavHost(tideVm: TideViewModel) {
    val nav = rememberSwipeDismissableNavController()
    val state by tideVm.state.collectAsStateWithLifecycle()
    val go: (String) -> Unit = { route -> nav.navigate(route) { launchSingleTop = true } }

    SwipeDismissableNavHost(navController = nav, startDestination = Routes.DASHBOARD) {
        composable(Routes.DASHBOARD) { DashboardScreen(state, onNavigate = go, onRetry = tideVm::refresh) }
        composable(Routes.CHART) { ChartScreen(state) }
        composable(Routes.UPCOMING) { UpcomingScreen(state) }
        composable(Routes.MOON) { MoonScreen(state) }
        composable(Routes.PHOTO) { PhotoScreen(state) }
        composable(Routes.PORTS) {
            val vm: PortsViewModel = viewModel()
            PortsScreen(vm, onSelected = { nav.popBackStack(Routes.DASHBOARD, inclusive = false) })
        }
        composable(Routes.WEATHER) { WeatherScreen(state, onNavigate = go) }
        composable(Routes.WEATHER_PLACE) {
            val vm: SettingsViewModel = viewModel()
            WeatherPlaceScreen(vm, state, onDone = { nav.popBackStack() })
        }
        composable(Routes.ORGANIZE) {
            val vm: SettingsViewModel = viewModel()
            OrganizeScreen(vm, state)
        }
        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel()
            SettingsScreen(vm, state, onNavigate = go)
        }
    }
}
