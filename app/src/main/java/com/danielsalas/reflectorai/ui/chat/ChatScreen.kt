package com.danielsalas.reflectorai.ui.chat

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.danielsalas.reflectorai.service.VoiceWakeUpService
import com.danielsalas.reflectorai.util.PermissionsManager

@Composable
fun ChatScreen(viewModel: ChatViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val messages by viewModel.messages.collectAsState(initial = emptyList())
    val isSending by viewModel.isSending.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    var draft by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(VoiceWakeUpService.isRunning) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    val messageListState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) messageListState.animateScrollToItem(messages.lastIndex)
    }

    val voicePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val requiredPermissions = PermissionsManager.voicePermissions()
        if (requiredPermissions.all { results[it] == true }) {
            startVoiceService(context) { error -> voiceError = error }
            isListening = VoiceWakeUpService.isRunning || voiceError == null
        } else {
            voiceError = "Concede permiso para el micrófono y las notificaciones para activar la escucha."
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Conversación con tu reflejo", style = MaterialTheme.typography.headlineMedium)
        Text(
            "El historial se guarda en este dispositivo. La escucha solo se activa cuando la inicias; " +
                "el motor de voz de Android puede procesar el audio segun su propia configuracion.",
            style = MaterialTheme.typography.bodyMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                voiceError = null
                voicePermissionLauncher.launch(PermissionsManager.voicePermissions())
            }) {
                Text(if (isListening) "Reiniciar escucha" else "Activar escucha")
            }
            if (isListening) {
                OutlinedButton(onClick = {
                    context.startService(
                        Intent(context, VoiceWakeUpService::class.java)
                            .setAction(VoiceWakeUpService.ACTION_STOP)
                    )
                    isListening = false
                }) {
                    Text("Detener")
                }
            }
            if (messages.isNotEmpty()) {
                OutlinedButton(onClick = { confirmClearHistory = true }) {
                    Text("Borrar historial")
                }
            }
        }
        voiceError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = messageListState,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { message ->
                val speaker = if (message.role == "user") "Tú" else "Reflector"
                Text(
                    "$speaker: ${message.content}",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                label = { Text("Escribe un mensaje") },
                enabled = !isSending,
                maxLines = 4
            )
            Button(
                enabled = draft.isNotBlank() && !isSending,
                onClick = {
                    viewModel.sendMessage(draft)
                    draft = ""
                }
            ) {
                Text(if (isSending) "…" else "Enviar")
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Borrar historial") },
            text = { Text("Se eliminarán todas las conversaciones guardadas en este dispositivo.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    confirmClearHistory = false
                }) {
                    Text("Borrar")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

private fun startVoiceService(context: android.content.Context, onError: (String) -> Unit) {
    try {
        ContextCompat.startForegroundService(
            context,
            Intent(context, VoiceWakeUpService::class.java)
                .setAction(VoiceWakeUpService.ACTION_START)
        )
    } catch (exception: SecurityException) {
        onError(exception.message ?: "Android no permitió iniciar la escucha.")
    } catch (exception: RuntimeException) {
        onError(exception.message ?: "Abre la app y vuelve a activar la escucha.")
    }
}
