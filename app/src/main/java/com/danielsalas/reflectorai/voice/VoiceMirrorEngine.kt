package com.danielsalas.reflectorai.voice

import android.content.Context
import android.speech.tts.Voice
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.danielsalas.reflectorai.util.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

data class SpeechVoiceOption(
    val id: String,
    val name: String,
    val localeLabel: String,
    val requiresNetwork: Boolean
)

/**
 * Motor para la comunicación fluida: voz a texto y síntesis personalizada.
 */
@Singleton
class VoiceMirrorEngine @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    private var tts: TextToSpeech? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingUtterances = ArrayDeque<() -> Unit>()
    private val preferences =
        context.getSharedPreferences(VOICE_PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _availableVoices = MutableStateFlow<List<SpeechVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<SpeechVoiceOption>> = _availableVoices.asStateFlow()
    private val _selectedVoiceId = MutableStateFlow("")
    val selectedVoiceId: StateFlow<String> = _selectedVoiceId.asStateFlow()
    private var isReady = false

    fun initialize(onInit: () -> Unit) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                setLanguage(AppLanguage.speechLocaleTag())
                isReady = true
                while (pendingUtterances.isNotEmpty()) pendingUtterances.removeFirst().invoke()
                onInit()
            }
        }
    }

    fun setLanguage(languageTag: String) {
        val locale = if (languageTag.isBlank()) Locale.getDefault() else Locale.forLanguageTag(languageTag)
        tts?.let { engine ->
            engine.language = locale
            refreshVoices(engine, locale)
        }
    }

    fun selectVoice(voiceId: String): Boolean {
        val engine = tts ?: return false
        val voice = engine.voices?.firstOrNull { it.name == voiceId } ?: return false
        val currentLocale = Locale.forLanguageTag(AppLanguage.speechLocaleTag())
        if (voice.locale.language != currentLocale.language ||
            engine.setVoice(voice) == TextToSpeech.ERROR
        ) {
            return false
        }

        preferences.edit()
            .putString(preferenceKey(currentLocale), voice.name)
            .apply()
        _selectedVoiceId.value = voice.name
        return true
    }

    private fun refreshVoices(engine: TextToSpeech, locale: Locale) {
        val matchingVoices = engine.voices
            .orEmpty()
            .filter { it.locale.language == locale.language }
            .sortedWith(compareBy<Voice>({ it.isNetworkConnectionRequired }, { it.name }))
        val defaultVoice = engine.defaultVoice
        val savedVoiceId = preferences.getString(preferenceKey(locale), null)
        val selectedVoice = matchingVoices.firstOrNull { it.name == savedVoiceId }
            ?: defaultVoice?.takeIf { it.locale.language == locale.language }
            ?: matchingVoices.firstOrNull()

        if (selectedVoice != null) {
            engine.voice = selectedVoice
            _selectedVoiceId.value = selectedVoice.name
        } else {
            _selectedVoiceId.value = ""
        }
        _availableVoices.value = matchingVoices.map { voice ->
            SpeechVoiceOption(
                id = voice.name,
                name = voice.name,
                localeLabel = voice.locale.getDisplayName(locale),
                requiresNetwork = voice.isNetworkConnectionRequired
            )
        }
    }

    fun speak(text: String, pitch: Float = 1.0f, speed: Float = 1.0f) {
        if (!isReady) {
            pendingUtterances.addLast { speak(text, pitch, speed) }
            return
        }
        tts?.apply {
            setPitch(pitch)
            setSpeechRate(speed)
            speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }

    fun speak(text: String, onDone: () -> Unit) {
        if (!isReady) {
            pendingUtterances.addLast { speak(text, onDone) }
            return
        }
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

    private fun preferenceKey(locale: Locale): String =
        "voice_${locale.toLanguageTag()}"

    private companion object {
        const val VOICE_PREFERENCES_NAME = "speech_voice_settings"
    }
}
