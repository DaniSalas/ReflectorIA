package com.danielsalas.reflectorai.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.danielsalas.reflectorai.ai.assistant.AssistantAction
import com.danielsalas.reflectorai.ai.assistant.AssistantActionExecutor
import com.danielsalas.reflectorai.ai.assistant.PendingAssistantActions
import com.danielsalas.reflectorai.data.ConversationRepository
import com.danielsalas.reflectorai.R
import com.danielsalas.reflectorai.voice.VoiceMirrorEngine
import com.danielsalas.reflectorai.voice.VoiceSessionState
import com.danielsalas.reflectorai.voice.VoiceSessionSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val conversationRepository: ConversationRepository,
    private val assistantActionExecutor: AssistantActionExecutor,
    private val voiceMirrorEngine: VoiceMirrorEngine,
    private val voiceSessionState: VoiceSessionState,
    private val pendingAssistantActions: PendingAssistantActions,
    @param:ApplicationContext private val appContext: Context
) : ViewModel() {

    val messages = conversationRepository.messages.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )
    val voiceState: StateFlow<VoiceSessionSnapshot> = voiceSessionState.state
    val assistantActions: StateFlow<List<AssistantAction>> = pendingAssistantActions.actions

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    fun sendMessage(text: String) {
        if (_isSending.value || text.isBlank()) return
        viewModelScope.launch {
            _isSending.value = true
            _errorMessage.value = null
            try {
                val response = conversationRepository.sendMessage(text)
                if (voiceSessionState.state.value.serviceRunning) {
                    voiceSessionState.requestSpeech(response)
                } else {
                    voiceMirrorEngine.speak(response)
                }
            } catch (exception: Exception) {
                _errorMessage.value = exception.message ?: "No se pudo enviar el mensaje."
            } finally {
                _isSending.value = false
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            try {
                conversationRepository.clearHistory()
                pendingAssistantActions.clear()
                _errorMessage.value = null
            } catch (exception: Exception) {
                _errorMessage.value = exception.message ?: "No se pudo borrar el historial."
            }
        }
    }

    fun executeAssistantAction(action: AssistantAction) {
        viewModelScope.launch {
            try {
                val message = try {
                    withContext(Dispatchers.IO) {
                        assistantActionExecutor.execute(action)
                    }
                } catch (exception: Exception) {
                    Log.e(TAG, "Assistant action failed.", exception)
                    exception.message
                        ?.takeIf(String::isNotBlank)
                        ?: appContext.getString(R.string.assistant_action_execution_failed)
                }
                conversationRepository.appendAssistantMessage(message)
                speak(message)
            } catch (exception: Exception) {
                Log.e(TAG, "Could not report assistant action result.", exception)
                _errorMessage.value =
                    exception.message ?: appContext.getString(R.string.assistant_action_execution_failed)
            } finally {
                pendingAssistantActions.remove(action.id)
            }
        }
    }

    fun rejectAssistantAction(id: String, message: String) {
        viewModelScope.launch {
            try {
                conversationRepository.appendAssistantMessage(message)
                speak(message)
            } catch (exception: Exception) {
                Log.e(TAG, "Could not report rejected assistant action.", exception)
                _errorMessage.value =
                    exception.message ?: appContext.getString(R.string.assistant_action_execution_failed)
            } finally {
                pendingAssistantActions.remove(id)
            }
        }
    }

    private fun speak(message: String) {
        if (voiceSessionState.state.value.serviceRunning) {
            voiceSessionState.requestSpeech(message)
        } else {
            voiceMirrorEngine.speak(message)
        }
    }

    private companion object {
        const val TAG = "ChatViewModel"
    }
}
