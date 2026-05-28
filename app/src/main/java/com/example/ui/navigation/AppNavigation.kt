package com.example.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.repository.KrikSkorRepository
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.LiveScoreScreen
import com.example.ui.screens.MatchSetupScreen
import com.example.ui.theme.DarkGray
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TeamACyan
import com.example.ui.viewmodels.AnalyticsViewModel
import com.example.ui.viewmodels.LiveScoreViewModel
import kotlinx.serialization.Serializable

@Serializable
object MatchSetupRoute

@Serializable
object AnalyticsRoute

@Serializable
object MatchesRoute

@Serializable
data class LiveScoreRoute(val matchId: String, val isViewer: Boolean = false)

@Serializable
data class MatchScorecardRoute(val matchId: String)

@Composable
fun AppNavigation(repository: KrikSkorRepository) {
    val navController = rememberNavController()
    var startDestination: Any? by remember { mutableStateOf(null) }
    var activeMatchId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val activeMatch = repository.getActiveMatch()
            if (activeMatch != null) {
                activeMatchId = activeMatch.matchId
                startDestination = LiveScoreRoute(activeMatch.matchId)
            } else {
                startDestination = MatchSetupRoute
            }
        } catch (e: Throwable) {
            e.printStackTrace()
            startDestination = MatchSetupRoute
        }
    }

    if (startDestination == null) {
        androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize())
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    LaunchedEffect(currentDestination) {
        try {
            val activeMatch = repository.getActiveMatch()
            activeMatchId = activeMatch?.matchId
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = PureBlack,
                contentColor = Color.White
            ) {
                val items = listOf(
                    Triple("Setup", MatchSetupRoute, Icons.Default.Add),
                    Triple("Live", activeMatchId?.let { LiveScoreRoute(it) } ?: MatchSetupRoute, Icons.Default.PlayArrow),
                    Triple("Matches", MatchesRoute, Icons.AutoMirrored.Filled.List),
                    Triple("Stats", AnalyticsRoute, Icons.Default.Star)
                )

                items.forEach { (name, route, icon) ->
                    val isSelected = currentDestination?.hierarchy?.any { 
                        val destRoute = it.route ?: ""
                        val routeClassName = route::class.qualifiedName ?: ""
                        destRoute.startsWith(routeClassName)
                    } == true
                    
                    NavigationBarItem(
                        icon = { Icon(icon, contentDescription = name) },
                        label = { Text(name) },
                        selected = isSelected,
                        onClick = {
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PureBlack,
                            selectedTextColor = TeamACyan,
                            indicatorColor = TeamACyan,
                            unselectedIconColor = Color.Gray,
                            unselectedTextColor = Color.Gray
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination!!,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable<MatchSetupRoute> {
                val viewModelFactory = com.example.ui.viewmodels.MatchSetupViewModel.provideFactory(repository)
                val viewModel: com.example.ui.viewmodels.MatchSetupViewModel = viewModel(factory = viewModelFactory)
                MatchSetupScreen(
                    viewModel = viewModel,
                    onMatchCreated = { matchId ->
                        activeMatchId = matchId
                        navController.navigate(LiveScoreRoute(matchId)) {
                            popUpTo<MatchSetupRoute> { inclusive = true }
                        }
                    },
                    onNavigateToAnalytics = {
                        navController.navigate(AnalyticsRoute)
                    }
                )
            }
            composable<AnalyticsRoute> {
                val viewModelFactory = AnalyticsViewModel.provideFactory(repository)
                val viewModel: AnalyticsViewModel = viewModel(factory = viewModelFactory)
                AnalyticsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable<MatchesRoute> {
                val viewModelFactory = com.example.ui.viewmodels.MatchListViewModel.provideFactory(repository)
                val viewModel: com.example.ui.viewmodels.MatchListViewModel = viewModel(factory = viewModelFactory)
                com.example.ui.screens.MatchListScreen(
                    viewModel = viewModel,
                    onMatchClick = { matchId ->
                        navController.navigate(MatchScorecardRoute(matchId))
                    }
                )
            }
            composable<MatchScorecardRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<MatchScorecardRoute>()
                com.example.ui.screens.MatchScorecardScreen(
                    matchId = route.matchId,
                    repository = repository,
                    onBack = { navController.popBackStack() }
                )
            }
            composable<LiveScoreRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<LiveScoreRoute>()
                val viewModelFactory = LiveScoreViewModel.provideFactory(repository, route.matchId, route.isViewer)
                val viewModel: LiveScoreViewModel = viewModel(factory = viewModelFactory)
                LiveScoreScreen(
                    viewModel = viewModel,
                    onNavigateToMatchList = {
                        navController.navigate(MatchesRoute) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = true
                            }
                        }
                    },
                    onNavigateToMatchSetup = {
                        navController.navigate(MatchSetupRoute) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = true
                            }
                        }
                    }
                )
            }
        }
    }
}
