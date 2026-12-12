package com.danielsalas.reflectorai.ui.permissions

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat

@Composable
fun PermissionScreen() {
    val context = LocalContext.current
    
    Column(modifier = Modifier.padding(16.dp).fillMaxSize()) {
        Text("Permisos necesarios", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Para que ReflectorAI pueda actuar como tu reflejo y aprender de tus hábitos, necesitamos permiso para acceder a tus notificaciones.")
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(onClick = {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            context.startActivity(intent)
        }) {
            Text("Conceder acceso a notificaciones")
        }
    }
}
