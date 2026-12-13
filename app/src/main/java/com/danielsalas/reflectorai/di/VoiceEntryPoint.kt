package com.danielsalas.reflectorai.di

import com.danielsalas.reflectorai.voice.VoiceRecognitionService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface VoiceEntryPoint {
    fun voiceRecognitionService(): VoiceRecognitionService
}
