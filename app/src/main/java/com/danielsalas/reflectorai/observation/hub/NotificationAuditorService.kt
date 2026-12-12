package com.danielsalas.reflectorai.observation.hub

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * Servicio de escucha de notificaciones para entender el contexto y las interacciones
 * del usuario en otras aplicaciones.
 */
class NotificationAuditorService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        sbn?.let {
            val packageName = it.packageName
            val tickerText = it.notification.tickerText?.toString()
            Log.d("ObservationHub", "Notificación recibida de $packageName: $tickerText")
            // Aquí procesaremos la información para "aprender" los hábitos del usuario
        }
    }
}
