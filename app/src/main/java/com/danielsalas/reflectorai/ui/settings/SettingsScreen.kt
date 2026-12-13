package com.danielsalas.reflectorai.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.danielsalas.reflectorai.util.PermissionsManager

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val indexedItemCount by viewModel.indexedItemCount.collectAsState(initial = 0)
    val indexingStatus by viewModel.indexingStatus.collectAsState()
    val creatureDna by viewModel.creatureDna.collectAsState(initial = null)
    var name by remember { mutableStateOf("") }
    var activationPhrase by remember { mutableStateOf("") }
    var pronoun by remember { mutableStateOf("elle") }

    LaunchedEffect(creatureDna) {
        creatureDna?.let {
            name = it.name
            activationPhrase = it.activationPhrase
            pronoun = it.identityPronoun
        }
    }

    val indexingPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.indexPersonalData()
    }

    Column(
        modifier = Modifier.padding(16.dp).fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Configuracion de Reflector", style = MaterialTheme.typography.headlineMedium)

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nombre de la criatura") }
        )
        OutlinedTextField(
            value = activationPhrase,
            onValueChange = { activationPhrase = it },
            label = { Text("Frase de activacion") }
        )

        Text("Pronombre de identidad:")
        Row {
            listOf("el", "ella", "elle").forEach { option ->
                RadioButton(selected = pronoun == option, onClick = { pronoun = option })
                Text(option)
            }
        }

        Button(onClick = { viewModel.updateSettings(name, activationPhrase, pronoun) }) {
            Text("Guardar cambios")
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("Datos personales", style = MaterialTheme.typography.titleLarge)
        Text(
            "La indexacion guarda localmente nombres de contactos, contenido de SMS, " +
                "etiquetas de apps y metadatos de fotos y videos. No copia los archivos multimedia."
        )
        Text("Elementos indexados: $indexedItemCount")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                indexingPermissionLauncher.launch(PermissionsManager.indexingPermissions())
            }) {
                Text("Indexar ahora")
            }
            OutlinedButton(onClick = viewModel::clearIndexedData) {
                Text("Borrar indice")
            }
        }
        indexingStatus?.let { Text(it) }
    }
}
