package com.danielsalas.reflectorai.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import com.danielsalas.reflectorai.MainActivity
import com.danielsalas.reflectorai.data.ConversationRepository
import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.voice.VoiceMirrorEngine
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@AndroidEntryPoint
class VoiceWakeUpService : Service() {
    @Inject lateinit var conversationRepository: ConversationRepository
    @Inject lateinit var creatureDao: CreatureDao
    @Inject lateinit var voiceEngine: VoiceMirrorEngine

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var listeningForConversation = false
    private var activationPhrase = "Hola Reflector"

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createNotificationChannel()
        voiceEngine.initialize {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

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
            Log.e(TAG, "No se pudo iniciar el servicio de voz; falta un permiso requerido.", exception)
            stopSelf()
            return START_NOT_STICKY
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.e(TAG, "No hay un servicio de reconocimiento de voz disponible en este dispositivo.")
            stopSelf()
            return START_NOT_STICKY
        }

        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
                recognizer.setRecognitionListener(createRecognitionListener())
            }
        }
        serviceScope.launch {
            activationPhrase = creatureDao.getDna().firstOrNull()?.activationPhrase
                ?.takeIf { it.isNotBlank() } ?: activationPhrase
            scheduleListening(0)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        voiceEngine.shutdown()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onResults(results: android.os.Bundle?) {
            val phrase = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (phrase.isBlank()) {
                scheduleListening(RETRY_DELAY_MS)
                return
            }

            if (!listeningForConversation) {
                if (phrase.contains(activationPhrase, ignoreCase = true)) {
                    listeningForConversation = true
                    speakThenListen("Hola, aquí estoy. ¿Qué tienes en mente?")
                } else {
                    scheduleListening(RETRY_DELAY_MS)
                }
                return
            }

            if (phrase.contains("terminar conversación", ignoreCase = true) ||
                phrase.contains("dejar de escuchar", ignoreCase = true)
            ) {
                listeningForConversation = false
                speakThenListen("De acuerdo. Volveré a escuchar la frase de activación.")
                return
            }

            serviceScope.launch {
                try {
                    val response = conversationRepository.sendMessage(phrase)
                    speakThenListen(response)
                } catch (exception: Exception) {
                    Log.e(TAG, "No se pudo procesar el mensaje de voz.", exception)
                    speakThenListen("No he podido procesar ese mensaje. Inténtalo de nuevo.")
                }
            }
        }

        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> scheduleListening(RETRY_DELAY_MS)
                SpeechRecognizer.ERROR_NETWORK -> scheduleListening(NETWORK_RETRY_DELAY_MS)
                else -> {
                    Log.e(TAG, "El reconocimiento de voz terminó con el error $error.")
                    stopSelf()
                }
            }
        }

        override fun onReadyForSpeech(params: android.os.Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: android.os.Bundle?) = Unit
        override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
    }

    private fun scheduleListening(delay: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            try {
                speechRecognizer?.startListening(intent)
            } catch (exception: RuntimeException) {
                Log.e(TAG, "No se pudo iniciar el reconocimiento de voz.", exception)
                stopSelf()
            }
        }, delay)
    }

    private fun speakThenListen(text: String) {
        val resumed = AtomicBoolean(false)
        val resume = {
            if (isRunning && resumed.compareAndSet(false, true)) scheduleListening(0)
        }
        voiceEngine.speak(text, resume)
        handler.postDelayed(resume, SPEECH_FALLBACK_DELAY_MS)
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
            .setContentTitle("ReflectorAI")
            .setContentText("Escuchando la frase de activación. Toca para detener.")
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Detener", stopService)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Escucha de voz",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Indica cuándo ReflectorAI está escuchando el micrófono."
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
        private const val NETWORK_RETRY_DELAY_MS = 5_000L
        private const val SPEECH_FALLBACK_DELAY_MS = 20_000L
        private const val TAG = "VoiceWakeUpService"

        @Volatile
        var isRunning: Boolean = false
            private set
    }
}
