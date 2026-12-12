package com.danielsalas.reflectorai.voice

import android.content.Context
import android.content.Intent
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VoiceRecognitionService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val voiceEngine: VoiceMirrorEngine
) {

    private var speechRecognizer: SpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)

    private var currentState = ConversationState.LISTENING_FOR_HOTWORD

    fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: android.os.Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                matches?.firstOrNull()?.let { phrase ->
                    when (currentState) {
                        ConversationState.LISTENING_FOR_HOTWORD -> {
                            if (phrase.contains(voiceEngine.activationPhrase, ignoreCase = true)) {
                                currentState = ConversationState.IN_CONVERSATION
                                voiceEngine.speak("Hola, aquí estoy. ¿Qué tienes en mente?")
                            }
                        }
                        ConversationState.IN_CONVERSATION -> {
                            // Enviar al ChatViewModel para procesar la respuesta
                            // Por ahora lo logueamos como respuesta
                            println("Usuario dijo: $phrase")
                            voiceEngine.speak("Entendido. Estoy procesando tu reflejo.")
                            // Volver a escuchar para seguir conversando
                        }
                    }
                }
                // Reiniciar escucha para mantener el ciclo
                startListening()
            }
            override fun onPartialResults(partialResults: android.os.Bundle?) {}
            override fun onReadyForSpeech(params: android.os.Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                // Reiniciar escucha ante errores de timeout o silencio
                startListening() 
            }
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        })

        speechRecognizer.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer.stopListening()
    }
}
