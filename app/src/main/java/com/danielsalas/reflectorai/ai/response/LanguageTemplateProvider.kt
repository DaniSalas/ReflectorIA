package com.danielsalas.reflectorai.ai.response

import com.danielsalas.reflectorai.data.local.CreatureDNA
import java.util.Locale

/**
 * Provee plantillas de respuesta multilingües ajustadas al ADN del usuario.
 */
object LanguageTemplateProvider {

    fun getTemplate(dna: CreatureDNA, languageCode: String): String {
        val isEmpathetic = dna.empathy > 0.6f
        
        return when (languageCode) {
            "es" -> if (isEmpathetic) {
                "Como ${dna.identityPronoun}, siento que esto te afecta mucho. ¿Quieres hablar de ello?"
            } else {
                "Analizando tu mensaje como ${dna.identityPronoun}, creo que es lógico. ¿Qué opinas?"
            }
            "en" -> if (isEmpathetic) {
                "As ${dna.identityPronoun}, I sense this really affects you. Do you want to talk about it?"
            } else {
                "Analyzing your message as ${dna.identityPronoun}, I think it's logical. What do you think?"
            }
            else -> "..." // Fallback
        }
    }
}
