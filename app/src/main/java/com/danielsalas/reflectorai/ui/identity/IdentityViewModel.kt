package com.danielsalas.reflectorai.ui.identity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.data.local.CreatureDNA
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class IdentityViewModel @Inject constructor(
    private val creatureDao: CreatureDao
) : ViewModel() {

    private val _dna = MutableStateFlow(CreatureDNA())
    val dna: StateFlow<CreatureDNA> = _dna

    fun updateIdentity(name: String, pronoun: String, gender: String) {
        viewModelScope.launch {
            val updatedDna = _dna.value.copy(
                name = name,
                identityPronoun = pronoun,
                genderIdentity = gender,
                lastUpdated = System.currentTimeMillis()
            )
            creatureDao.updateDna(updatedDna)
            _dna.value = updatedDna
        }
    }
}
