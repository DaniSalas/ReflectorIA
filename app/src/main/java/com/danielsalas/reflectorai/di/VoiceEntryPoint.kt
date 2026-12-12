package com.danielsalas.reflectorai.di

import com.danielsalas.reflectorai.voice.VoiceRecognitionService
import dagger.EntryPoint
import dagger.InstallIn
import dagger.hilt.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface VoiceEntryPoint {
    fun voiceRecognitionService(): VoiceRecognitionService
}
