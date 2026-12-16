package com.example.browser.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.browser.ui.screens.BookmarksScreen
import com.example.browser.ui.screens.BrowserScreen
import com.example.browser.ui.screens.HistoryScreen
import com.example.browser.ui.screens.SettingsScreen
import com.example.browser.ui.viewmodel.BrowserViewModel
import com.example.browser.ui.viewmodel.SettingsViewModel

@Composable
fun BrowserAppNav() {
    val navController = rememberNavController()
    val browserVm: BrowserViewModel = hiltViewModel()
    val settingsVm: SettingsViewModel = hiltViewModel()

    NavHost(navController = navController, startDestination = "browser") {
        composable("browser") {
            BrowserScreen(
                viewModel = browserVm,
                settingsViewModel = settingsVm,
                onOpenSettings = { navController.navigate("settings") },
                onOpenBookmarks = { navController.navigate("bookmarks") },
                onOpenHistory = { navController.navigate("history") }
            )
        }
        composable("settings") {
            SettingsScreen(
                viewModel = settingsVm,
                onBack = { navController.popBackStack() }
            )
        }
        composable("bookmarks") {
            BookmarksScreen(
                viewModel = browserVm,
                onBack = { navController.popBackStack() },
                onOpenUrl = { url ->
                    browserVm.newTab(url)
                    navController.popBackStack()
                }
            )
        }
        composable("history") {
            HistoryScreen(
                viewModel = browserVm,
                onBack = { navController.popBackStack() },
                onOpenUrl = { url ->
                    browserVm.newTab(url)
                    navController.popBackStack()
                }
            )
        }
    }
}
