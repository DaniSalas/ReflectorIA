package com.danielsalas.reflectorai.observation.audio

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Escucha pasiva del microfono (bajo condiciones de privacidad)
 * para detectar el estado emocional del usuario por el tono de voz.
 */
@Singleton
class AudioAuditor @Inject constructor() {
    fun startListening() { /* Implementación de escucha de tono */ }
}
