package com.danielsalas.reflectorai.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.danielsalas.reflectorai.R
import com.danielsalas.reflectorai.ui.chat.ChatScreen
import com.danielsalas.reflectorai.ui.dashboard.DashboardScreen
import com.danielsalas.reflectorai.ui.settings.SettingsScreen

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentRoute == "chat",
                    onClick = { navController.navigate("chat") },
                    label = { Text(stringResource(R.string.nav_chat)) },
                    icon = {}
                )
                NavigationBarItem(
                    selected = currentRoute == "dashboard",
                    onClick = { navController.navigate("dashboard") },
                    label = { Text(stringResource(R.string.nav_home)) },
                    icon = {}
                )
                NavigationBarItem(
                    selected = currentRoute == "settings",
                    onClick = { navController.navigate("settings") },
                    label = { Text(stringResource(R.string.nav_settings)) },
                    icon = {}
                )
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = "chat", modifier = Modifier.padding(padding)) {
            composable("dashboard") { DashboardScreen() }
            composable("chat") { ChatScreen() }
            composable("settings") { SettingsScreen() }
        }
    }
}
