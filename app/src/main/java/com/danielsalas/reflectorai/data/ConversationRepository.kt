package com.danielsalas.reflectorai.data

import com.danielsalas.reflectorai.ai.response.ResponseGenerator
import com.danielsalas.reflectorai.data.local.ConversationDao
import com.danielsalas.reflectorai.data.local.ConversationMessage
import com.danielsalas.reflectorai.data.local.CreatureDNA
import com.danielsalas.reflectorai.data.local.CreatureDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConversationRepository @Inject constructor(
    private val conversationDao: ConversationDao,
    private val creatureDao: CreatureDao,
    private val responseGenerator: ResponseGenerator
) {
    val messages: Flow<List<ConversationMessage>> = conversationDao.observeMessages()

    suspend fun sendMessage(text: String): String {
        val message = text.trim()
        require(message.isNotEmpty()) { "El mensaje no puede estar vacío." }

        conversationDao.insert(ConversationMessage(role = "user", content = message))
        val dna = creatureDao.getDna().firstOrNull() ?: CreatureDNA()
        val response = responseGenerator.generate(message, dna)
        conversationDao.insert(ConversationMessage(role = "assistant", content = response))
        return response
    }

    suspend fun clearHistory() = conversationDao.deleteAll()
}
