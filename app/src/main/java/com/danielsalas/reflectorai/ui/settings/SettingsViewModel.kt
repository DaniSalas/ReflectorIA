package com.danielsalas.reflectorai.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.danielsalas.reflectorai.data.local.CreatureDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val creatureDao: CreatureDao
) : ViewModel() {

    fun updateSettings(name: String, activationPhrase: String, pronoun: String) {
        viewModelScope.launch {
            val dna = creatureDao.getDna().firstOrNull() ?: return@launch
            val updatedDna = dna.copy(
                name = name,
                activationPhrase = activationPhrase,
                identityPronoun = pronoun,
                lastUpdated = System.currentTimeMillis()
            )
            creatureDao.updateDna(updatedDna)
        }
    }
}
