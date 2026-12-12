package com.danielsalas.reflectorai.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.danielsalas.reflectorai.ui.chat.ChatScreen
import com.danielsalas.reflectorai.ui.dashboard.DashboardScreen
import com.danielsalas.reflectorai.ui.settings.SettingsScreen

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = false, onClick = { navController.navigate("dashboard") }, label = { Text("DNA") }, icon = {})
                NavigationBarItem(selected = false, onClick = { navController.navigate("chat") }, label = { Text("Chat") }, icon = {})
                NavigationBarItem(selected = false, onClick = { navController.navigate("settings") }, label = { Text("Ajustes") }, icon = {})
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = "dashboard", modifier = Modifier.padding(padding)) {
            composable("dashboard") { DashboardScreen() }
            composable("chat") { ChatScreen() }
            composable("settings") { SettingsScreen() }
        }
    }
}
