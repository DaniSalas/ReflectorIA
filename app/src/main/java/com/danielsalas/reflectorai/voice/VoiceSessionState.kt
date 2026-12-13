package com.danielsalas.reflectorai.voice

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class VoiceSessionSnapshot(
    val serviceRunning: Boolean = false,
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val errorMessage: String? = null
)

@Singleton
class VoiceSessionState @Inject constructor() {
    private val mutableState = MutableStateFlow(VoiceSessionSnapshot())
    val state = mutableState.asStateFlow()

    private val mutableSpeechRequests = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val speechRequests = mutableSpeechRequests.asSharedFlow()

    fun setRunning(running: Boolean) {
        mutableState.value = mutableState.value.copy(
            serviceRunning = running,
            isListening = false,
            partialTranscript = if (running) mutableState.value.partialTranscript else ""
        )
    }

    fun setListening(listening: Boolean) {
        mutableState.value = mutableState.value.copy(isListening = listening)
    }

    fun setTranscript(text: String) {
        mutableState.value = mutableState.value.copy(partialTranscript = text)
    }

    fun setError(message: String?) {
        mutableState.value = mutableState.value.copy(errorMessage = message)
    }

    fun requestSpeech(text: String) {
        mutableSpeechRequests.tryEmit(text)
    }
}
