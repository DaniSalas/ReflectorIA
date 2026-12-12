package com.danielsalas.reflectorai.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    var name by remember { mutableStateOf("") }
    var activationPhrase by remember { mutableStateOf("") }
    var pronoun by remember { mutableStateOf("elle") }

    Column(modifier = Modifier.padding(16.dp).fillMaxSize()) {
        Text("Configuración de Reflector", style = MaterialTheme.typography.headlineMedium)
        
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre de la criatura") })
        OutlinedTextField(value = activationPhrase, onValueChange = { activationPhrase = it }, label = { Text("Frase de activación") })
        
        Text("Pronombre de identidad:")
        Row {
            listOf("el", "ella", "elle").forEach { p ->
                RadioButton(selected = pronoun == p, onClick = { pronoun = p })
                Text(p)
            }
        }

        Button(onClick = { viewModel.updateSettings(name, activationPhrase, pronoun) }) {
            Text("Guardar Cambios")
        }
    }
}
