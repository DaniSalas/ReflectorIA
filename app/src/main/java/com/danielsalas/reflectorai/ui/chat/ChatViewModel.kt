package com.danielsalas.reflectorai.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.danielsalas.reflectorai.ai.assistant.AssistantAction
import com.danielsalas.reflectorai.ai.assistant.PendingAssistantActions
import com.danielsalas.reflectorai.data.ConversationRepository
import com.danielsalas.reflectorai.voice.VoiceMirrorEngine
import com.danielsalas.reflectorai.voice.VoiceSessionState
import com.danielsalas.reflectorai.voice.VoiceSessionSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val conversationRepository: ConversationRepository,
    private val voiceMirrorEngine: VoiceMirrorEngine,
    private val voiceSessionState: VoiceSessionState,
    private val pendingAssistantActions: PendingAssistantActions
) : ViewModel() {

    val messages = conversationRepository.messages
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

    fun dismissAssistantAction(id: String) {
        pendingAssistantActions.remove(id)
    }
}
