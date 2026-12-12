package com.danielsalas.reflectorai.ui.chat

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ChatScreen() {
    Column(modifier = Modifier.padding(16.dp)) {
        Text("Conversación con tu reflejo", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        // Aquí integraremos el chat basado en la personalidad del ADN
    }
}
