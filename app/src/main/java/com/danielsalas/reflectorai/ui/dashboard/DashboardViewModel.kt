package com.danielsalas.reflectorai.ui.dashboard

import androidx.lifecycle.ViewModel
import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.data.local.CreatureDNA
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val creatureDao: CreatureDao
) : ViewModel() {

    // Observamos el ADN en tiempo real
    val creatureDna: Flow<CreatureDNA?> = creatureDao.getDna()
}
