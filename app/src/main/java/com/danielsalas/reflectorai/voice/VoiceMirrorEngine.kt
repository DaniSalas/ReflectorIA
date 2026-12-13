package com.danielsalas.reflectorai.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Motor para la comunicación fluida: voz a texto y síntesis personalizada.
 */
@Singleton
class VoiceMirrorEngine @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    private var tts: TextToSpeech? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    fun initialize(onInit: () -> Unit) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                onInit()
            }
        }
    }

    fun speak(text: String, pitch: Float = 1.0f, speed: Float = 1.0f) {
        tts?.apply {
            setPitch(pitch)
            setSpeechRate(speed)
            speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }

    fun speak(text: String, onDone: () -> Unit) {
        val engine = tts
        if (engine == null) {
            onDone()
            return
        }

        val utteranceId = UUID.randomUUID().toString()
        val completed = AtomicBoolean(false)
        fun complete() {
            if (completed.compareAndSet(false, true)) {
                mainHandler.post(onDone)
            }
        }

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = complete()
            @Suppress("DEPRECATION")
            override fun onError(utteranceId: String?) = complete()
        })
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId) ==
            TextToSpeech.ERROR
        ) {
            complete()
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }
}
