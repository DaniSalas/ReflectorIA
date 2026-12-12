package com.danielsalas.reflectorai.ai.response

import com.danielsalas.reflectorai.data.local.CreatureDNA
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ResponseGenerator @Inject constructor() {

    fun generate(input: String, dna: CreatureDNA): String {
        val tone = when {
            dna.energy > 0.7f -> "entusiasta"
            dna.energy < 0.3f -> "calmado"
            else -> "equilibrado"
        }

        val empathyLevel = when {
            dna.empathy > 0.7f -> "profundamente"
            dna.empathy < 0.3f -> "analíticamente"
            else -> "de forma natural"
        }

        val pronoun = dna.identityPronoun
        val name = dna.name

        // Esta es la lógica de "personalidad" que evoluciona con el ADN
        return "Respondiendo $empathyLevel con un tono $tone, como $name que soy, te diré: " +
                "respecto a '$input', creo que como $pronoun deberíamos verlo desde nuestra perspectiva. " +
                "¿Cómo te sientes tú al respecto?"
    }
}
