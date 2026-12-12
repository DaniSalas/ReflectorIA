package com.danielsalas.reflectorai.observation.analysis

import javax.inject.Inject

data class NotificationInsight(val category: String, val energyImpact: Float, val empathyImpact: Float)

class NotificationAnalyzer @Inject constructor() {

    fun analyze(packageName: String, text: String?): NotificationInsight {
        val lowerText = text?.lowercase() ?: ""
        
        return when {
            packageName.contains("whatsapp") || packageName.contains("telegram") -> 
                NotificationInsight("SOCIAL", 0.05f, 0.1f)
            
            packageName.contains("gmail") || packageName.contains("slack") || lowerText.contains("urgente") -> 
                NotificationInsight("WORK", -0.1f, -0.05f)
            
            lowerText.contains("ayuda") || lowerText.contains("? ") -> 
                NotificationInsight("EMPATHY_REQUEST", 0.0f, 0.2f)
            
            else -> NotificationInsight("NEUTRAL", 0.01f, 0.0f)
        }
    }
}
