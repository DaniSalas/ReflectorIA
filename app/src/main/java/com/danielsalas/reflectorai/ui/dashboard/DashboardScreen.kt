package com.danielsalas.reflectorai.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun DashboardScreen(viewModel: DashboardViewModel = hiltViewModel()) {
    val dna by viewModel.creatureDna.collectAsState(initial = null)

    Column(modifier = Modifier.padding(16.dp)) {
        Text("Tu reflejo", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        
        dna?.let {
            Text("Nombre: ${it.name}")
            Spacer(modifier = Modifier.height(8.dp))
            Text("Energía: ${(it.energy * 100).toInt()}%")
            Text("Empatía: ${(it.empathy * 100).toInt()}%")
            Text("Curiosidad: ${(it.curiosity * 100).toInt()}%")
        } ?: Text("Esperando a aprender de tus hábitos...")
    }
}
