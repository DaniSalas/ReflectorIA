package com.danielsalas.reflectorai.observation.hub

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.danielsalas.reflectorai.observation.analysis.NotificationAnalyzer
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class NotificationAuditorService : NotificationListenerService() {

    @Inject lateinit var observationHub: ObservationHub

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        sbn?.let {
            val packageName = it.packageName
            val tickerText = it.notification.tickerText?.toString()
            
            // Delegamos toda la lógica de aprendizaje al hub central
            observationHub.processNotification(packageName, tickerText)
        }
    }
}
