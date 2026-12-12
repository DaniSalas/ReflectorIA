package com.danielsalas.reflectorai.ui.chat

import androidx.lifecycle.ViewModel
import com.danielsalas.reflectorai.data.local.CreatureDao
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val creatureDao: CreatureDao
) : ViewModel() {
    // Aquí implementaremos la lógica de chat basada en el ADN
}
