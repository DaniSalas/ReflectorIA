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
    var pronoun by remember { mutableStateOf("elle") }
    var gender by remember { mutableStateOf("no_definido") }

    Column(modifier = Modifier.padding(16.dp).fillMaxSize()) {
        Text("Configura a tu Reflector", style = MaterialTheme.typography.headlineMedium)
        
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") })
        
        // Selector simple para pronombre
        Text("Pronombre preferido:")
        Row {
            listOf("el", "ella", "elle").forEach { p ->
                RadioButton(selected = pronoun == p, onClick = { pronoun = p })
                Text(p)
            }
        }

        Button(onClick = { viewModel.updateIdentity(name, pronoun, gender) }) {
            Text("Guardar y evolucionar")
        }
    }
}
