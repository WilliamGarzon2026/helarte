package com.helarte.movil.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.helarte.movil.viewmodel.AjustesViewModel
import com.helarte.movil.viewmodel.ColaViewModel
import com.helarte.movil.viewmodel.SaboresViewModel

private enum class Seccion(val titulo: String, val icono: ImageVector) {
    COLA("Pedidos", Icons.AutoMirrored.Filled.List),
    SABORES("Sabores", Icons.Filled.Star),
    AJUSTES("Ajustes", Icons.Filled.Settings),
}

/** Tres pestañas abajo, al alcance del pulgar. */
@Composable
fun AppHelarte(cola: ColaViewModel, sabores: SaboresViewModel, ajustes: AjustesViewModel) {
    var seccion by rememberSaveable { mutableStateOf(Seccion.COLA) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Seccion.entries.forEach { s ->
                    NavigationBarItem(
                        selected = s == seccion,
                        onClick = { seccion = s },
                        icon = { Icon(s.icono, contentDescription = null) },
                        label = { Text(s.titulo) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
    ) { margen ->
        Box(Modifier.padding(margen)) {
            when (seccion) {
                Seccion.COLA -> PantallaCola(cola)
                Seccion.SABORES -> PantallaSabores(sabores)
                Seccion.AJUSTES -> PantallaAjustes(ajustes)
            }
        }
    }
}
