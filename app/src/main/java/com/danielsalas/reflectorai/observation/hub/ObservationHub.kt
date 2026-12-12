package com.danielsalas.reflectorai.observation.hub

import javax.inject.Inject
import javax.inject.Singleton

/**
 * El centro de mando del "espionaje consentido".
 * Coordina los diferentes auditores para construir el perfil del usuario.
 */
@Singleton
class ObservationHub @Inject constructor(
    // Aquí inyectaremos los auditores en el futuro
) {
    
    fun startObserving() {
        // Inicializa la observación en segundo plano
    }

    fun stopObserving() {
        // Detiene la recolección de datos
    }
}
