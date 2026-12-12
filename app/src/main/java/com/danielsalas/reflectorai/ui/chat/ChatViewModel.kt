package com.danielsalas.reflectorai.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.data.local.CreatureDNA
import com.danielsalas.reflectorai.ai.response.ResponseGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val creatureDao: CreatureDao,
    private val responseGenerator: ResponseGenerator
) : ViewModel() {

    private val _messages = MutableStateFlow<List<String>>(emptyList())
    val messages: StateFlow<List<String>> = _messages

    fun sendMessage(userMessage: String) {
        viewModelScope.launch {
            val dna = creatureDao.getDna().firstOrNull() ?: CreatureDNA()
            
            // Usamos nuestro motor de respuesta basado en ADN
            val response = responseGenerator.generate(userMessage, dna)
            
            _messages.value = _messages.value + "Tú: $userMessage" + "${dna.name}: $response"
        }
    }
}
