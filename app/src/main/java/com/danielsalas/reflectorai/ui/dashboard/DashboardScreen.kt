package com.danielsalas.reflectorai.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.danielsalas.reflectorai.R

@Composable
fun DashboardScreen(viewModel: DashboardViewModel = hiltViewModel()) {
    val dna by viewModel.creatureDna.collectAsState(initial = null)
    val indexedCount by viewModel.indexedItemCount.collectAsState(initial = 0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(stringResource(R.string.dashboard_title), style = MaterialTheme.typography.headlineMedium)

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Perfil de Usuario & ADN", style = MaterialTheme.typography.titleMedium)
                dna?.let {
                    Text(stringResource(R.string.dashboard_name, it.name))
                    Text("Frase de activación: \"${it.activationPhrase}\"")
                    Text("Pronombre: ${it.identityPronoun}")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(stringResource(R.string.dashboard_energy, (it.energy * 100).toInt()))
                    Text(stringResource(R.string.dashboard_empathy, (it.empathy * 100).toInt()))
                    Text(stringResource(R.string.dashboard_curiosity, (it.curiosity * 100).toInt()))
                } ?: Text(stringResource(R.string.dashboard_empty))
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Investigación del Teléfono", style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_indexed_count, indexedCount))
                Text("ReflectorAI analiza aplicaciones, contactos, mensajes y metadatos multimedia en este dispositivo para conocer tu perfil y ofrecerte asistencia personalizada.")
                
                Button(onClick = { viewModel.triggerIndexing() }) {
                    Text("Iniciar Investigación")
                }
            }
        }
    }
}
