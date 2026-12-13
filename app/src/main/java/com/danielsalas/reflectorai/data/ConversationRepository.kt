package com.danielsalas.reflectorai.data

import com.danielsalas.reflectorai.ai.response.ResponseGenerator
import com.danielsalas.reflectorai.ai.assistant.PendingAssistantActions
import com.danielsalas.reflectorai.data.local.ConversationDao
import com.danielsalas.reflectorai.data.local.ConversationMessage
import com.danielsalas.reflectorai.util.AppLanguage
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConversationRepository @Inject constructor(
    private val conversationDao: ConversationDao,
    private val responseGenerator: ResponseGenerator,
    private val pendingAssistantActions: PendingAssistantActions
) {
    val messages: Flow<List<ConversationMessage>> = conversationDao.observeMessages()

    suspend fun sendMessage(text: String): String {
        val message = text.trim()
        require(message.isNotEmpty()) { "El mensaje no puede estar vacío." }

        conversationDao.insert(ConversationMessage(role = "user", content = message))
        val history = conversationDao.getRecentMessages(12).reversed()
        val response = responseGenerator.generate(history, AppLanguage.currentLocaleTag())
        conversationDao.insert(ConversationMessage(role = "assistant", content = response.text))
        response.action?.let(pendingAssistantActions::enqueue)
        return response.text
    }

    suspend fun clearHistory() = conversationDao.deleteAll()

    suspend fun appendAssistantMessage(text: String) {
        conversationDao.insert(ConversationMessage(role = "assistant", content = text))
    }
}
