package com.danielsalas.reflectorai.ui.chat

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.danielsalas.reflectorai.voice.VoiceRecognitionService
import javax.inject.Inject

@Composable
fun ChatScreen(
    viewModel: ChatViewModel = hiltViewModel(),
    voiceRecognitionService: VoiceRecognitionService = androidx.compose.ui.platform.LocalContext.current.let { 
        // Nota: En una app real, inyectaríamos el servicio de otra forma más limpia
        dagger.hilt.android.EntryPointAccessors.fromApplication(it, com.danielsalas.reflectorai.di.VoiceEntryPoint::class.java).voiceRecognitionService() 
    }
) {
    LaunchedEffect(Unit) {
        voiceRecognitionService.startListening()
    }

    Column(modifier = Modifier.padding(16.dp)) {
        Text("Conversación con tu reflejo", style = MaterialTheme.typography.headlineMedium)
        // ... (resto de burbujas de texto)
    }
}
