package com.danielsalas.reflectorai.ui.identity

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun IdentitySetupScreen(viewModel: IdentityViewModel = hiltViewModel()) {
    var name by remember { mutableStateOf("") }
    var activationPhrase by remember { mutableStateOf("Hola Reflector") }

    Column(modifier = Modifier.padding(16.dp).fillMaxSize()) {
        Text("Configura a tu Reflector", style = MaterialTheme.typography.headlineMedium)
        
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") })
        OutlinedTextField(value = activationPhrase, onValueChange = { activationPhrase = it }, label = { Text("Frase de activación") })
        
        Button(onClick = { viewModel.updateIdentity(name, "elle", "no_definido") }) {
            Text("Guardar y evolucionar")
        }
    }
}
