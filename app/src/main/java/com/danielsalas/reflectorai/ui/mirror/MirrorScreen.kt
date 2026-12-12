package com.danielsalas.reflectorai.ui.mirror

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun MirrorScreen() {
    Box(modifier = Modifier.fillMaxSize()) {
        // Aquí iría la vista previa de la cámara con el efecto espejo
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = Color.Black.copy(alpha = 0.8f))
        }
        
        // Elemento visual de la IA "espejo"
        Text(
            text = "Reflector te escucha...",
            color = Color.White,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}
