package com.danielsalas.reflectorai.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.data.local.CreatureDNA
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val creatureDao: CreatureDao
) : ViewModel() {

    private val _messages = MutableStateFlow<List<String>>(emptyList())
    val messages: StateFlow<List<String>> = _messages

    fun sendMessage(userMessage: String) {
        viewModelScope.launch {
            val dna = creatureDao.getDna().firstOrNull() ?: CreatureDNA()
            
            // Lógica primitiva de "espejo" basada en el ADN
            val response = generateResponse(userMessage, dna)
            
            _messages.value = _messages.value + "Tú: $userMessage" + "${dna.name}: $response"
        }
    }

    private fun generateResponse(input: String, dna: CreatureDNA): String {
        return when {
            dna.empathy > 0.7f -> "Entiendo perfectamente cómo te sientes, ${dna.identityPronoun}. ¿Quieres hablar más de eso?"
            dna.energy > 0.7f -> "¡Vaya! Eso suena intenso. ¡Vamos a darle energía al asunto!"
            else -> "Interesante... ¿qué piensas tú al respecto, ${dna.identityPronoun}?"
        }
    }
}
