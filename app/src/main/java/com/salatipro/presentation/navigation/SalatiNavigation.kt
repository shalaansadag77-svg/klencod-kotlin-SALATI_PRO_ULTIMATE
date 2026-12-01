package com.salatipro.presentation.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.salatipro.presentation.MainViewModel
import com.salatipro.presentation.adhkar.AdhkarScreen
import com.salatipro.presentation.adhkar.TasbihScreen
import com.salatipro.presentation.ai.SalatiAiScreen
import com.salatipro.presentation.home.HomeScreen
import com.salatipro.presentation.more.*
import com.salatipro.presentation.qibla.QiblaScreen
import com.salatipro.presentation.quran.QuranPlayerScreen
import com.salatipro.presentation.quran.QuranScreen
import com.salatipro.presentation.quran.SurahReaderScreen
import com.salatipro.presentation.splash.SplashScreen
import com.salatipro.presentation.worship.HifzCenterScreen
import com.salatipro.presentation.worship.WorshipCenterScreen

private data class BottomNavTab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun SalatiProApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val banner by viewModel.statusBanner.collectAsState()

    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusBanner()
        }
    }

    val tabs = listOf(
        BottomNavTab("home", "الرئيسية", Icons.Rounded.Home),
        BottomNavTab("qibla", "القبلة", Icons.Rounded.Explore),
        BottomNavTab("quran", "القرآن", Icons.Rounded.MenuBook),
        BottomNavTab("worship_center", "العبادات", Icons.Rounded.AutoStories),
        BottomNavTab("more", "المزيد", Icons.Rounded.MoreHoriz)
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = tabs.any { it.route == currentRoute }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "splash",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("splash") {
                SplashScreen(onFinished = {
                    navController.navigate("home") {
                        popUpTo("splash") { inclusive = true }
                    }
                })
            }
            composable("home") {
                HomeScreen(viewModel = viewModel, onNavigate = { navController.navigate(it) })
            }
            composable("quran") {
                QuranScreen(
                    viewModel = viewModel,
                    onOpenSurah = { num -> navController.navigate("surah/$num") },
                    onOpenPlayer = { num -> navController.navigate("quran_player/$num") }
                )
            }
            composable(
                route = "surah/{surahNumber}",
                arguments = listOf(navArgument("surahNumber") { type = NavType.IntType })
            ) { entry ->
                val num = entry.arguments?.getInt("surahNumber") ?: 1
                SurahReaderScreen(
                    surahNumber = num,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateSurah = { next -> navController.navigate("surah/$next") { popUpTo("quran") } },
                    onOpenPlayer = { sNum -> navController.navigate("quran_player/$sNum") }
                )
            }
            composable(
                route = "quran_player/{surahNumber}",
                arguments = listOf(navArgument("surahNumber") { type = NavType.IntType })
            ) { entry ->
                val num = entry.arguments?.getInt("surahNumber") ?: 1
                QuranPlayerScreen(
                    surahNumber = num,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("qibla") { QiblaScreen(viewModel = viewModel) }
            composable("adhkar") {
                AdhkarScreen(viewModel = viewModel, onOpenTasbih = { navController.navigate("tasbih") })
            }
            composable("tasbih") { TasbihScreen(viewModel = viewModel, onBack = { navController.popBackStack() }) }
            composable("more") { MoreScreen(onNavigate = { navController.navigate(it) }) }
            composable("calendar") { CalendarScreen(viewModel = viewModel, onBack = { navController.popBackStack() }) }
            composable("ramadan") { RamadanScreen(viewModel = viewModel, onBack = { navController.popBackStack() }) }
            composable("asma") { AsmaUlHusnaScreen(viewModel = viewModel, onBack = { navController.popBackStack() }) }
            composable("prayer_log") { PrayerLogScreen(viewModel = viewModel, onBack = { navController.popBackStack() }) }
            composable("adhan_manager") { AdhanManagerScreen(viewModel = viewModel, onBack = { navController.popBackStack() }) }
            composable("settings") { SettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() }) }
            composable("salati_ai") { SalatiAiScreen(viewModel = viewModel, onBack = { navController.popBackStack() }) }
            composable("worship_center") {
                WorshipCenterScreen(viewModel = viewModel, onNavigate = { navController.navigate(it) })
            }
            composable("hifz_center") {
                HifzCenterScreen(
                    viewModel = viewModel,
                    onOpenPlayer = { num -> navController.navigate("quran_player/$num") },
                    onBack = { navController.popBackStack() }
                )
            }
            composable("unified_search") {
                UnifiedSearchScreen(
                    viewModel = viewModel,
                    onOpenSurah = { n -> navController.navigate("surah/$n") },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
