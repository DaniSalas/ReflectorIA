package com.danielsalas.reflectorai.ui.identity

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.danielsalas.reflectorai.R

@Composable
fun IdentitySetupScreen(viewModel: IdentityViewModel = hiltViewModel()) {
    var name by remember { mutableStateOf("") }
    var activationPhrase by remember { mutableStateOf("Hola Reflector") }

    Column(modifier = Modifier.padding(16.dp).fillMaxSize()) {
        Text(stringResource(R.string.identity_title), style = MaterialTheme.typography.headlineMedium)
        
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.settings_name)) }
        )
        OutlinedTextField(
            value = activationPhrase,
            onValueChange = { activationPhrase = it },
            label = { Text(stringResource(R.string.settings_activation_phrase)) }
        )
        
        Button(onClick = { viewModel.updateIdentity(name, "elle", "no_definido") }) {
            Text(stringResource(R.string.identity_save))
        }
    }
}
