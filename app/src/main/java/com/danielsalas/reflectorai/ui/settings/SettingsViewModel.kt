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
import com.danielsalas.reflectorai.ai.assistant.AssistantSettings
import com.danielsalas.reflectorai.ai.assistant.AssistantSettingsStore
import com.danielsalas.reflectorai.ai.response.ResponseGenerator
import com.danielsalas.reflectorai.service.DataIndexingWorker
import com.danielsalas.reflectorai.util.AppLanguage
import com.danielsalas.reflectorai.voice.VoiceMirrorEngine
import com.danielsalas.reflectorai.voice.SpeechVoiceOption
import com.danielsalas.reflectorai.R
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val creatureDao: CreatureDao,
    private val indexedItemDao: IndexedItemDao,
    private val voiceMirrorEngine: VoiceMirrorEngine,
    private val assistantSettingsStore: AssistantSettingsStore,
    private val responseGenerator: ResponseGenerator,
    @ApplicationContext context: Context
) : ViewModel() {
    private val appContext = context
    private val workManager = WorkManager.getInstance(context)
    val indexedItemCount = indexedItemDao.observeCount()

    private val _indexingStatus = MutableStateFlow<String?>(null)
    val indexingStatus: StateFlow<String?> = _indexingStatus
    val creatureDna = creatureDao.getDna()
    val availableSpeechVoices: StateFlow<List<SpeechVoiceOption>> = voiceMirrorEngine.availableVoices
    val selectedSpeechVoiceId: StateFlow<String> = voiceMirrorEngine.selectedVoiceId
    private val _assistantSettings = MutableStateFlow(assistantSettingsStore.getSettings())
    val assistantSettings: StateFlow<AssistantSettings> = _assistantSettings

    private val _assistantStatus = MutableStateFlow<String?>(null)
    val assistantStatus: StateFlow<String?> = _assistantStatus
    private val _isPreparingLocalModel = MutableStateFlow(false)
    val isPreparingLocalModel: StateFlow<Boolean> = _isPreparingLocalModel
    private val _speechVoiceStatus = MutableStateFlow<String?>(null)
    val speechVoiceStatus: StateFlow<String?> = _speechVoiceStatus

    fun setLanguage(tag: String) {
        AppLanguage.setLanguage(tag)
        voiceMirrorEngine.setLanguage(AppLanguage.speechLocaleTag())
    }

    fun selectSpeechVoice(voiceId: String) {
        _speechVoiceStatus.value = if (voiceMirrorEngine.selectVoice(voiceId)) {
            appContext.getString(R.string.voice_selection_saved)
        } else {
            appContext.getString(R.string.voice_selection_failed)
        }
    }

    fun previewSpeechVoice() {
        voiceMirrorEngine.speak(appContext.getString(R.string.voice_preview_text))
    }

    fun saveAssistantSettings(
        endpoint: String,
        model: String,
        apiKey: String,
        cloudFallbackEnabled: Boolean
    ): Boolean {
        try {
            assistantSettingsStore.save(endpoint, model, apiKey, cloudFallbackEnabled)
            _assistantSettings.value = assistantSettingsStore.getSettings()
            _assistantStatus.value = appContext.getString(R.string.assistant_settings_saved)
            return true
        } catch (exception: Exception) {
            _assistantStatus.value = exception.message
                ?: appContext.getString(R.string.assistant_settings_failed)
            return false
        }
    }

    fun clearAssistantApiKey() {
        assistantSettingsStore.clearApiKey()
        _assistantSettings.value = assistantSettingsStore.getSettings()
        _assistantStatus.value = appContext.getString(R.string.assistant_key_removed)
    }

    fun prepareLocalModel() {
        if (_isPreparingLocalModel.value) return
        viewModelScope.launch {
            _isPreparingLocalModel.value = true
            _assistantStatus.value = appContext.getString(R.string.assistant_model_preparing)
            try {
                responseGenerator.prepareLocalModel(
                    onFeatureStatus = { status ->
                        _assistantStatus.value = when (status) {
                            FeatureStatus.AVAILABLE ->
                                appContext.getString(R.string.assistant_model_ready)
                            FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING ->
                                appContext.getString(R.string.assistant_model_download_progress)
                            else -> appContext.getString(R.string.assistant_model_unavailable)
                        }
                    },
                    onDownloadStatus = { status ->
                        _assistantStatus.value = when (status) {
                            is DownloadStatus.DownloadStarted,
                            is DownloadStatus.DownloadProgress ->
                                appContext.getString(R.string.assistant_model_download_progress)
                            is DownloadStatus.DownloadCompleted ->
                                appContext.getString(R.string.assistant_model_ready)
                            is DownloadStatus.DownloadFailed ->
                                appContext.getString(R.string.assistant_model_download_failed)
                            else -> appContext.getString(R.string.assistant_model_preparing)
                        }
                    }
                )
                _assistantStatus.value = appContext.getString(R.string.assistant_model_ready)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _assistantStatus.value = exception.message
                    ?: appContext.getString(R.string.assistant_model_download_failed)
            } finally {
                _isPreparingLocalModel.value = false
            }
        }
    }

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
                _indexingStatus.value = appContext.getString(R.string.settings_indexing)
                workManager.enqueueUniqueWork(
                    DataIndexingWorker.UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
                val result = workManager.getWorkInfoByIdFlow(request.id).first {
                    it?.state?.isFinished == true
                }
                _indexingStatus.value = when (result?.state) {
                    WorkInfo.State.SUCCEEDED -> appContext.getString(R.string.settings_index_success)
                    WorkInfo.State.CANCELLED -> appContext.getString(R.string.settings_index_cancelled)
                    else -> result?.outputData?.getString("error")
                        ?: appContext.getString(R.string.settings_index_failed)
                }
            } catch (exception: Exception) {
                _indexingStatus.value = exception.message
                    ?: appContext.getString(R.string.settings_index_failed)
            }
        }
    }

    fun clearIndexedData() {
        viewModelScope.launch {
            try {
                indexedItemDao.deleteAll()
                _indexingStatus.value = appContext.getString(R.string.settings_index_deleted)
            } catch (exception: Exception) {
                _indexingStatus.value = exception.message
                    ?: appContext.getString(R.string.settings_index_failed)
            }
        }
    }
}
