package com.danielsalas.reflectorai.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import com.danielsalas.reflectorai.MainActivity
import com.danielsalas.reflectorai.R
import com.danielsalas.reflectorai.data.ConversationRepository
import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.util.AppLanguage
import com.danielsalas.reflectorai.voice.VoiceMirrorEngine
import com.danielsalas.reflectorai.voice.VoiceSessionState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@AndroidEntryPoint
class VoiceWakeUpService : Service() {
    @Inject lateinit var conversationRepository: ConversationRepository
    @Inject lateinit var creatureDao: CreatureDao
    @Inject lateinit var voiceEngine: VoiceMirrorEngine
    @Inject lateinit var voiceSessionState: VoiceSessionState

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var listeningForConversation = false
    private var activationPhrase = "Hola Reflector"
    private var retryAttempt = 0
    private var suppressNextRecognitionError = false
    private var listeningRunnable: Runnable? = null
    private var activationPhraseLoaded = false
    private var activationToneGenerator: ToneGenerator? = null
    private var activationToneReleaseRunnable: Runnable? = null
    private var segmentedRecognitionActive = false
    private var assistantSpeaking = false
    private var assistantSpeechReleaseRunnable: Runnable? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        serviceScope.launch {
            creatureDao.getDna().collect { dna ->
                activationPhrase = dna?.activationPhrase
                    ?.takeIf { it.isNotBlank() } ?: "Hola Reflector"
                activationPhraseLoaded = true
                if (voiceSessionState.state.value.serviceRunning) scheduleListening(0)
            }
        }
        serviceScope.launch {
            voiceSessionState.speechRequests.collect { text ->
                if (segmentedRecognitionActive) {
                    speakDuringSegmentedSession(text)
                } else {
                    suppressNextRecognitionError = true
                    speechRecognizer?.cancel()
                    speakThenListen(text)
                    handler.postDelayed({ suppressNextRecognitionError = false }, CANCEL_ERROR_WINDOW_MS)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            voiceSessionState.setError(null)
            voiceSessionState.setRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }
        if (voiceSessionState.state.value.serviceRunning) return START_STICKY

        try {
            val notification = createNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (exception: SecurityException) {
            Log.e(TAG, "No se pudo iniciar el servicio de voz.", exception)
            voiceSessionState.setRunning(false)
            voiceSessionState.setError(exception.message ?: getString(R.string.voice_permission_error))
            stopSelf()
            return START_NOT_STICKY
        }

        voiceSessionState.setRunning(true)
        voiceSessionState.setError(null)
        if (speechRecognizer == null) createSpeechRecognizer()
        if (activationPhraseLoaded) scheduleListening(0)
        return START_STICKY
    }

    override fun onDestroy() {
        voiceSessionState.setRunning(false)
        handler.removeCallbacksAndMessages(null)
        activationToneGenerator?.release()
        activationToneGenerator = null
        activationToneReleaseRunnable = null
        assistantSpeechReleaseRunnable?.let(handler::removeCallbacks)
        assistantSpeechReleaseRunnable = null
        assistantSpeaking = false
        segmentedRecognitionActive = false
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            voiceSessionState.setListening(false)
            voiceSessionState.setError(getString(R.string.voice_error_unavailable))
            scheduleListening(RECOGNIZER_RETRY_DELAY_MS)
            return
        }

        speechRecognizer = try {
            SpeechRecognizer.createSpeechRecognizer(this).also {
                it.setRecognitionListener(createRecognitionListener())
            }
        } catch (exception: RuntimeException) {
            Log.e(TAG, "No se pudo crear el reconocedor de voz.", exception)
            voiceSessionState.setError(getString(R.string.voice_error_retry))
            scheduleListening(nextRetryDelay())
            null
        }
    }

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onResults(results: android.os.Bundle?) {
            segmentedRecognitionActive = false
            handleRecognizedPhrase(results, segmented = false)
        }

        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        override fun onSegmentResults(segmentResults: android.os.Bundle) {
            handleRecognizedPhrase(segmentResults, segmented = true)
        }

        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        override fun onEndOfSegmentedSession() {
            segmentedRecognitionActive = false
            voiceSessionState.setListening(false)
            if (!assistantSpeaking) scheduleListening(0)
        }

        override fun onError(error: Int) {
            segmentedRecognitionActive = false
            if (suppressNextRecognitionError) {
                suppressNextRecognitionError = false
                return
            }
            voiceSessionState.setListening(false)
            voiceSessionState.setTranscript("")
            if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            ) {
                if (!assistantSpeaking) scheduleListening(RETRY_DELAY_MS)
            } else {
                Log.w(TAG, "Reconocimiento de voz temporalmente no disponible: $error")
                voiceSessionState.setError(getString(R.string.voice_error_retry))
                if (!assistantSpeaking) scheduleListening(nextRetryDelay())
            }
        }

        override fun onReadyForSpeech(params: android.os.Bundle?) {
            retryAttempt = 0
            voiceSessionState.setError(null)
            voiceSessionState.setListening(true)
        }

        override fun onBeginningOfSpeech() {
            if (assistantSpeaking) return
            voiceSessionState.setTranscript("")
        }

        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            if (!segmentedRecognitionActive) voiceSessionState.setListening(false)
        }

        override fun onPartialResults(partialResults: android.os.Bundle?) {
            if (assistantSpeaking) return
            val transcript = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            voiceSessionState.setTranscript(transcript)
        }

        override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
    }

    private fun handleRecognizedPhrase(results: android.os.Bundle?, segmented: Boolean) {
        if (assistantSpeaking) return
        retryAttempt = 0
        voiceSessionState.setError(null)
        if (!segmented) voiceSessionState.setListening(false)
        val phrase = results
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (phrase.isBlank()) {
            voiceSessionState.setTranscript("")
            if (!segmented) scheduleListening(RETRY_DELAY_MS)
            return
        }

        voiceSessionState.setTranscript(phrase)
        if (!listeningForConversation) {
            if (phrase.contains(activationPhrase, ignoreCase = true)) {
                listeningForConversation = true
                voiceSessionState.setTranscript("")
                playActivationTone()
                if (!segmented) {
                    scheduleListening(ACTIVATION_TONE_DURATION_MS + ACTIVATION_TONE_GAP_MS)
                }
            } else {
                voiceSessionState.setTranscript("")
                if (!segmented) scheduleListening(RETRY_DELAY_MS)
            }
            return
        }

        if (isEndConversationCommand(phrase)) {
            listeningForConversation = false
            voiceSessionState.setTranscript("")
            if (segmentedRecognitionActive) {
                speakDuringSegmentedSession(getString(R.string.voice_farewell))
            } else {
                speakThenListen(getString(R.string.voice_farewell))
            }
            return
        }

        serviceScope.launch {
            try {
                val response = conversationRepository.sendMessage(phrase)
                voiceSessionState.setTranscript("")
                voiceSessionState.requestSpeech(response)
            } catch (exception: Exception) {
                Log.e(TAG, "No se pudo guardar o responder al mensaje de voz.", exception)
                voiceSessionState.setError(exception.message ?: getString(R.string.voice_error_retry))
                voiceSessionState.requestSpeech(getString(R.string.voice_error_retry))
            }
        }
    }

    private fun scheduleListening(delay: Long) {
        cancelScheduledListening()
        if (!voiceSessionState.state.value.serviceRunning) return

        val runnable = Runnable {
            listeningRunnable = null
            if (!voiceSessionState.state.value.serviceRunning) return@Runnable
            if (speechRecognizer == null) createSpeechRecognizer()
            val recognizer = speechRecognizer ?: return@Runnable
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, AppLanguage.speechLocaleTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putExtra(
                        RecognizerIntent.EXTRA_SEGMENTED_SESSION,
                        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                        SEGMENT_COMPLETE_SILENCE_MS
                    )
                }
            }
            try {
                segmentedRecognitionActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                recognizer.startListening(intent)
            } catch (exception: RuntimeException) {
                segmentedRecognitionActive = false
                Log.e(TAG, "No se pudo iniciar el reconocimiento de voz.", exception)
                voiceSessionState.setListening(false)
                voiceSessionState.setError(getString(R.string.voice_error_retry))
                speechRecognizer?.destroy()
                speechRecognizer = null
                scheduleListening(nextRetryDelay())
            }
        }
        listeningRunnable = runnable
        handler.postDelayed(runnable, delay)
    }

    private fun speakThenListen(text: String) {
        cancelScheduledListening()
        voiceSessionState.setListening(false)
        val resumed = AtomicBoolean(false)
        val resume = {
            if (voiceSessionState.state.value.serviceRunning &&
                resumed.compareAndSet(false, true)
            ) {
                voiceSessionState.setTranscript("")
                scheduleListening(0)
            }
        }
        voiceEngine.speak(text, resume)
        handler.postDelayed(resume, SPEECH_FALLBACK_DELAY_MS)
    }

    private fun speakDuringSegmentedSession(text: String) {
        assistantSpeechReleaseRunnable?.let(handler::removeCallbacks)
        assistantSpeaking = true
        voiceEngine.speak(text) {
            val resume = Runnable {
                assistantSpeaking = false
                assistantSpeechReleaseRunnable = null
                if (voiceSessionState.state.value.serviceRunning &&
                    !segmentedRecognitionActive
                ) {
                    scheduleListening(0)
                }
            }
            assistantSpeechReleaseRunnable = resume
            handler.postDelayed(resume, ASSISTANT_ECHO_GUARD_MS)
        }
    }

    private fun playActivationTone() {
        releaseActivationTone()
        val toneGenerator = try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, ACTIVATION_TONE_VOLUME)
        } catch (exception: RuntimeException) {
            Log.w(TAG, "No se pudo reproducir el tono de activación.", exception)
            return
        }
        if (!toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, ACTIVATION_TONE_DURATION_MS)) {
            toneGenerator.release()
            return
        }
        activationToneGenerator = toneGenerator
        val releaseRunnable = Runnable {
            if (activationToneGenerator === toneGenerator) {
                activationToneGenerator = null
                activationToneReleaseRunnable = null
                toneGenerator.release()
            }
        }
        activationToneReleaseRunnable = releaseRunnable
        handler.postDelayed(releaseRunnable, ACTIVATION_TONE_DURATION_MS + 50L)
    }

    private fun releaseActivationTone() {
        activationToneReleaseRunnable?.let(handler::removeCallbacks)
        activationToneReleaseRunnable = null
        activationToneGenerator?.release()
        activationToneGenerator = null
    }

    private fun cancelScheduledListening() {
        listeningRunnable?.let(handler::removeCallbacks)
        listeningRunnable = null
    }

    private fun nextRetryDelay(): Long {
        val delay = (INITIAL_RETRY_DELAY_MS shl retryAttempt.coerceAtMost(MAX_RETRY_SHIFT))
            .coerceAtMost(MAX_RETRY_DELAY_MS)
        retryAttempt++
        return delay
    }

    private fun isEndConversationCommand(phrase: String): Boolean {
        val endCommands = listOf(
            "terminar conversacion",
            "dejar de escuchar",
            "stop listening",
            "end conversation",
            "arreter l'ecoute",
            "termine la conversation",
            "atura l'escolta",
            "deixa d'escoltar",
            "gesprach beenden",
            "zuhoeren beenden",
            "듣기 중지"
        )
        val normalizedPhrase = java.text.Normalizer.normalize(phrase.lowercase(), java.text.Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
        return endCommands.any { normalizedPhrase.contains(it, ignoreCase = true) }
    }

    private fun createNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopService = PendingIntent.getService(
            this,
            1,
            Intent(this, VoiceWakeUpService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.voice_notification_text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.voice_notification_stop),
                stopService
            )
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.voice_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.voice_notification_text)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_START = "com.danielsalas.reflectorai.voice.START"
        const val ACTION_STOP = "com.danielsalas.reflectorai.voice.STOP"
        private const val CHANNEL_ID = "reflector_voice"
        private const val NOTIFICATION_ID = 41
        private const val RETRY_DELAY_MS = 500L
        private const val RECOGNIZER_RETRY_DELAY_MS = 10_000L
        private const val INITIAL_RETRY_DELAY_MS = 1_000L
        private const val MAX_RETRY_DELAY_MS = 60_000L
        private const val MAX_RETRY_SHIFT = 6
        private const val SPEECH_FALLBACK_DELAY_MS = 20_000L
        private const val SEGMENT_COMPLETE_SILENCE_MS = 900
        private const val ASSISTANT_ECHO_GUARD_MS = 1_500L
        private const val ACTIVATION_TONE_DURATION_MS = 90
        private const val ACTIVATION_TONE_GAP_MS = 100L
        private const val ACTIVATION_TONE_VOLUME = 8
        private const val CANCEL_ERROR_WINDOW_MS = 1_000L
        private const val TAG = "VoiceWakeUpService"
    }
}
