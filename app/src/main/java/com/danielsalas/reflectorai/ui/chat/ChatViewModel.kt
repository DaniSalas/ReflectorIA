package com.danielsalas.reflectorai.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.danielsalas.reflectorai.data.ConversationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val conversationRepository: ConversationRepository
) : ViewModel() {

    val messages = conversationRepository.messages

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
                conversationRepository.sendMessage(text)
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
                _errorMessage.value = null
            } catch (exception: Exception) {
                _errorMessage.value = exception.message ?: "No se pudo borrar el historial."
            }
        }
    }
}
