package com.danielsalas.reflectorai.ui.dashboard

import androidx.compose.foundation.layout.*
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

    Column(modifier = Modifier.padding(16.dp)) {
        Text(stringResource(R.string.dashboard_title), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        
        dna?.let {
            Text(stringResource(R.string.dashboard_name, it.name))
            Spacer(modifier = Modifier.height(8.dp))
            Text(stringResource(R.string.dashboard_energy, (it.energy * 100).toInt()))
            Text(stringResource(R.string.dashboard_empathy, (it.empathy * 100).toInt()))
            Text(stringResource(R.string.dashboard_curiosity, (it.curiosity * 100).toInt()))
        } ?: Text(stringResource(R.string.dashboard_empty))
    }
}
