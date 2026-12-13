package com.danielsalas.reflectorai.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.danielsalas.reflectorai.data.local.IndexedItemDao
import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.data.local.CreatureDNA
import com.danielsalas.reflectorai.service.DataIndexingWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val creatureDao: CreatureDao,
    private val indexedItemDao: IndexedItemDao,
    @ApplicationContext context: Context
) : ViewModel() {
    private val workManager = WorkManager.getInstance(context)
    val indexedItemCount = indexedItemDao.observeCount()

    private val _indexingStatus = MutableStateFlow<String?>(null)
    val indexingStatus: StateFlow<String?> = _indexingStatus
    val creatureDna = creatureDao.getDna()

    fun updateSettings(name: String, activationPhrase: String, pronoun: String) {
        viewModelScope.launch {
            val dna = creatureDao.getDna().firstOrNull() ?: CreatureDNA()
            val updatedDna = dna.copy(
                name = name.ifBlank { dna.name },
                activationPhrase = activationPhrase.ifBlank { dna.activationPhrase },
                identityPronoun = pronoun,
                lastUpdated = System.currentTimeMillis()
            )
            creatureDao.updateDna(updatedDna)
        }
    }

    fun indexPersonalData() {
        viewModelScope.launch {
            try {
                val request = OneTimeWorkRequestBuilder<DataIndexingWorker>().build()
                _indexingStatus.value = "Indexacion en curso..."
                workManager.enqueueUniqueWork(
                    DataIndexingWorker.UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
                val result = workManager.getWorkInfoByIdFlow(request.id).first {
                    it?.state?.isFinished == true
                }
                _indexingStatus.value = when (result?.state) {
                    WorkInfo.State.SUCCEEDED -> "Indexacion completada."
                    WorkInfo.State.CANCELLED -> "Indexacion cancelada."
                    else -> result?.outputData?.getString("error")
                        ?: "No se pudo completar la indexacion. Revisa los permisos."
                }
            } catch (exception: Exception) {
                _indexingStatus.value = exception.message
                    ?: "No se pudo iniciar la indexacion."
            }
        }
    }

    fun clearIndexedData() {
        viewModelScope.launch {
            try {
                indexedItemDao.deleteAll()
                _indexingStatus.value = "Datos indexados eliminados."
            } catch (exception: Exception) {
                _indexingStatus.value = exception.message
                    ?: "No se pudieron eliminar los datos indexados."
            }
        }
    }
}
