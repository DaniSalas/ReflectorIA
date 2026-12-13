package com.danielsalas.reflectorai

import android.app.Application
import com.danielsalas.reflectorai.util.AppLanguage
import com.danielsalas.reflectorai.voice.VoiceMirrorEngine
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class ReflectorApp : Application() {
    @Inject lateinit var voiceMirrorEngine: VoiceMirrorEngine

    override fun onCreate() {
        super.onCreate()
        voiceMirrorEngine.initialize {
            voiceMirrorEngine.setLanguage(AppLanguage.speechLocaleTag())
        }
    }
}
