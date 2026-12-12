package com.danielsalas.reflectorai.observation.hub

import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.observation.analysis.NotificationAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ObservationHub @Inject constructor(
    private val creatureDao: CreatureDao,
    private val analyzer: NotificationAnalyzer
) {
    private val scope = CoroutineScope(Dispatchers.IO)

    fun processNotification(packageName: String, text: String?) {
        val insight = analyzer.analyze(packageName, text)
        
        scope.launch {
            val currentDna = creatureDao.getDna().firstOrNull() ?: return@launch
            
            // Actualizamos los valores basándonos en el impacto del insight
            val updatedDna = currentDna.copy(
                energy = (currentDna.energy + insight.energyImpact).coerceIn(0f, 1f),
                empathy = (currentDna.empathy + insight.empathyImpact).coerceIn(0f, 1f),
                lastUpdated = System.currentTimeMillis()
            )
            
            creatureDao.updateDna(updatedDna)
        }
    }
}
