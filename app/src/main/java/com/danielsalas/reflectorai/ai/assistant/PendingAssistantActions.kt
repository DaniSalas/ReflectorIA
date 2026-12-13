package com.danielsalas.reflectorai.ai.assistant

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingAssistantActions @Inject constructor() {
    private val _actions = MutableStateFlow<List<AssistantAction>>(emptyList())
    val actions: StateFlow<List<AssistantAction>> = _actions.asStateFlow()

    fun enqueue(action: AssistantAction) {
        _actions.value = _actions.value + action
    }

    fun remove(id: String) {
        _actions.value = _actions.value.filterNot { it.id == id }
    }

    fun clear() {
        _actions.value = emptyList()
    }
}
