package com.danielsalas.reflectorai.ui.chat

import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.danielsalas.reflectorai.ai.assistant.AssistantAction
import com.danielsalas.reflectorai.R
import com.danielsalas.reflectorai.service.VoiceWakeUpService
import com.danielsalas.reflectorai.util.PermissionsManager
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun ChatScreen(viewModel: ChatViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val messages by viewModel.messages.collectAsState(initial = emptyList())
    val voiceState by viewModel.voiceState.collectAsState()
    val assistantActions by viewModel.assistantActions.collectAsState()
    val isSending by viewModel.isSending.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    var draft by remember { mutableStateOf("") }
    var permissionError by remember { mutableStateOf<String?>(null) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    val messageListState = rememberLazyListState()
    val pendingAction = assistantActions.firstOrNull()

    LaunchedEffect(messages.size, voiceState.partialTranscript) {
        val lastIndex = messages.size + if (voiceState.partialTranscript.isNotBlank()) 1 else 0
        if (lastIndex > 0) messageListState.animateScrollToItem(lastIndex - 1)
    }

    val voicePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (PermissionsManager.voicePermissions().all { results[it] == true }) {
            permissionError = null
            startVoiceService(context) { error -> permissionError = error }
        } else {
            permissionError = context.getString(R.string.voice_permission_error)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                stringResource(
                    when {
                        voiceState.errorMessage != null -> R.string.chat_retrying
                        voiceState.isListening -> R.string.chat_listening
                        voiceState.serviceRunning -> R.string.chat_active
                        else -> R.string.chat_waiting
                    }
                ),
                style = MaterialTheme.typography.labelLarge,
                color = if (voiceState.serviceRunning) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            if (messages.isNotEmpty()) {
                TextButton(onClick = { confirmClearHistory = true }) {
                    Text(stringResource(R.string.chat_clear_history))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = messageListState,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { message ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (message.role == "user") {
                        Arrangement.End
                    } else {
                        Arrangement.Start
                    }
                ) {
                    Surface(
                        color = if (message.role == "user") {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            message.content,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
            if (voiceState.partialTranscript.isNotBlank()) {
                item(key = "live-transcript") {
                    Text(
                        voiceState.partialTranscript,
                        modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        voiceState.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        permissionError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.chat_input)) },
                enabled = !isSending,
                singleLine = true
            )
            Button(
                enabled = draft.isNotBlank() && !isSending,
                onClick = {
                    viewModel.sendMessage(draft)
                    draft = ""
                }
            ) {
                Text(stringResource(if (isSending) R.string.chat_sending else R.string.chat_send))
            }
        }

        Button(
            modifier = Modifier.fillMaxWidth().height(64.dp),
            onClick = {
                if (voiceState.serviceRunning) {
                    context.startService(
                        Intent(context, VoiceWakeUpService::class.java)
                            .setAction(VoiceWakeUpService.ACTION_STOP)
                    )
                } else {
                    permissionError = null
                    voicePermissionLauncher.launch(PermissionsManager.voicePermissions())
                }
            }
        ) {
            Text(
                text = (if (voiceState.serviceRunning) "■  " else "🎙  ") +
                    stringResource(
                        if (voiceState.serviceRunning) {
                            R.string.chat_stop_listening
                        } else {
                            R.string.chat_start_listening
                        }
                    ),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text(stringResource(R.string.chat_clear_title)) },
            text = { Text(stringResource(R.string.chat_clear_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    confirmClearHistory = false
                }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissAssistantAction(action.id) },
            title = {
                Text(
                    stringResource(
                        if (action is AssistantAction.SetAlarm) {
                            R.string.assistant_alarm_dialog_title
                        } else {
                            R.string.assistant_event_dialog_title
                        }
                    )
                )
            },
            text = {
                Text(
                    when (action) {
                        is AssistantAction.SetAlarm -> stringResource(
                            R.string.assistant_alarm_dialog_text,
                            "%02d:%02d".format(action.hour, action.minute),
                            action.label
                        )
                        is AssistantAction.CreateCalendarEvent -> stringResource(
                            R.string.assistant_event_dialog_text,
                            action.title,
                            formatEventStart(action.startAt)
                        )
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        context.startActivity(createActionIntent(action))
                        viewModel.dismissAssistantAction(action.id)
                    } catch (_: ActivityNotFoundException) {
                        permissionError = context.getString(R.string.assistant_action_open_failed)
                    }
                }) {
                    Text(
                        stringResource(
                            if (action is AssistantAction.SetAlarm) {
                                R.string.assistant_open_clock
                            } else {
                                R.string.assistant_open_calendar
                            }
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissAssistantAction(action.id) }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

private fun createActionIntent(action: AssistantAction): Intent = when (action) {
    is AssistantAction.SetAlarm -> Intent(AlarmClock.ACTION_SET_ALARM)
        .putExtra(AlarmClock.EXTRA_HOUR, action.hour)
        .putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
        .putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
        .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
    is AssistantAction.CreateCalendarEvent -> Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, action.title)
        .putExtra(
            CalendarContract.EXTRA_EVENT_BEGIN_TIME,
            OffsetDateTime.parse(action.startAt).toInstant().toEpochMilli()
        )
        .putExtra(
            CalendarContract.EXTRA_EVENT_END_TIME,
            OffsetDateTime.parse(action.endAt).toInstant().toEpochMilli()
        )
        .putExtra(CalendarContract.Events.DESCRIPTION, action.description)
}

private fun formatEventStart(value: String): String = try {
    OffsetDateTime.parse(value)
        .atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM))
} catch (_: java.time.format.DateTimeParseException) {
    value
}

private fun startVoiceService(context: android.content.Context, onError: (String) -> Unit) {
    try {
        ContextCompat.startForegroundService(
            context,
            Intent(context, VoiceWakeUpService::class.java)
                .setAction(VoiceWakeUpService.ACTION_START)
        )
    } catch (exception: SecurityException) {
        onError(exception.message ?: context.getString(R.string.voice_permission_error))
    } catch (exception: RuntimeException) {
        onError(exception.message ?: context.getString(R.string.voice_error_retry))
    }
}
