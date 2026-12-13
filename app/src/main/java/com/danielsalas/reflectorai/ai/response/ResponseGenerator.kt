package com.danielsalas.reflectorai.ai.response

import com.danielsalas.reflectorai.data.local.CreatureDNA
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ResponseGenerator @Inject constructor() {

    fun generate(input: String, dna: CreatureDNA): String {
        // Obtenemos el idioma actual del sistema
        val languageCode = Locale.getDefault().language
        
        // Obtenemos la plantilla basada en idioma y ADN
        val template = LanguageTemplateProvider.getTemplate(dna, languageCode)
        val excerpt = input.trim().take(180)
        
        return "Te escucho: «$excerpt». $template (Reflector: ${dna.name})"
    }
}
