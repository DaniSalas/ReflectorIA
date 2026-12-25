package com.danielsalas.reflectorai.ui.chat

import android.Manifest
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.runtime.mutableIntStateOf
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

@Composable
fun ChatScreen(viewModel: ChatViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val messages by viewModel.messages.collectAsState()
    val voiceState by viewModel.voiceState.collectAsState()
    val assistantActions by viewModel.assistantActions.collectAsState()
    val isSending by viewModel.isSending.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    var draft by remember { mutableStateOf("") }
    var permissionError by remember { mutableStateOf<String?>(null) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var processingAssistantActionId by remember { mutableStateOf<String?>(null) }
    var permissionResumeCount by remember { mutableIntStateOf(0) }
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

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val action = pendingAction as? AssistantAction.CreateCalendarEvent
        if (action != null) {
            if (listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                    .all { results[it] == true }
            ) {
                processingAssistantActionId = null
                permissionResumeCount++
            } else {
                processingAssistantActionId = action.id
                viewModel.rejectAssistantAction(
                    action.id,
                    context.getString(R.string.assistant_calendar_permission_required)
                )
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingAction as? AssistantAction.SetAlarm
        if (action != null) {
            if (granted) {
                processingAssistantActionId = null
                permissionResumeCount++
            } else {
                processingAssistantActionId = action.id
                viewModel.rejectAssistantAction(
                    action.id,
                    context.getString(R.string.assistant_notification_permission_required)
                )
            }
        }
    }

    val exactAlarmPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val action = pendingAction as? AssistantAction.SetAlarm
        if (action != null) {
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager?.canScheduleExactAlarms() == true
            ) {
                processingAssistantActionId = null
                permissionResumeCount++
            } else {
                processingAssistantActionId = action.id
                viewModel.rejectAssistantAction(
                    action.id,
                    context.getString(R.string.assistant_exact_alarm_permission_required)
                )
            }
        }
    }

    LaunchedEffect(pendingAction?.id, permissionResumeCount) {
        val action = pendingAction
        if (action == null) {
            processingAssistantActionId = null
            return@LaunchedEffect
        }
        if (processingAssistantActionId == action.id) return@LaunchedEffect

        when (action) {
            is AssistantAction.SetAlarm -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    processingAssistantActionId = action.id
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    val alarmManager = context.getSystemService(AlarmManager::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        alarmManager?.canScheduleExactAlarms() != true
                    ) {
                        processingAssistantActionId = action.id
                        try {
                            exactAlarmPermissionLauncher.launch(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                    .setData(Uri.fromParts("package", context.packageName, null))
                            )
                        } catch (_: ActivityNotFoundException) {
                            viewModel.rejectAssistantAction(
                                action.id,
                                context.getString(R.string.assistant_exact_alarm_permission_required)
                            )
                        }
                    } else {
                        processingAssistantActionId = action.id
                        viewModel.executeAssistantAction(action)
                    }
                }
            }
            is AssistantAction.CreateCalendarEvent -> {
                val permissions = arrayOf(
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR
                )
                if (permissions.any {
                        ContextCompat.checkSelfPermission(context, it) !=
                            PackageManager.PERMISSION_GRANTED
                    }
                ) {
                    processingAssistantActionId = action.id
                    calendarPermissionLauncher.launch(permissions)
                } else {
                    processingAssistantActionId = action.id
                    viewModel.executeAssistantAction(action)
                }
            }
            is AssistantAction.ReadEmails,
            is AssistantAction.BookRestaurant,
            is AssistantAction.BuyTickets -> {
                processingAssistantActionId = action.id
                viewModel.executeAssistantAction(action)
            }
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
            if (messages.isEmpty() && voiceState.partialTranscript.isBlank()) {
                item(key = "empty-chat") {
                    Text(
                        stringResource(R.string.chat_empty),
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(
                                voiceState.partialTranscript,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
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
