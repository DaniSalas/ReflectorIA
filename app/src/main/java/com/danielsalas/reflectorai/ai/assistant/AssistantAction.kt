package com.danielsalas.reflectorai.ai.assistant

import java.util.UUID

sealed interface AssistantAction {
    val id: String

    data class SetAlarm(
        override val id: String = UUID.randomUUID().toString(),
        val hour: Int,
        val minute: Int,
        val label: String
    ) : AssistantAction

    data class CreateCalendarEvent(
        override val id: String = UUID.randomUUID().toString(),
        val title: String,
        val startAt: String,
        val endAt: String,
        val description: String
    ) : AssistantAction
}

data class AssistantReply(
    val text: String,
    val action: AssistantAction? = null
)
