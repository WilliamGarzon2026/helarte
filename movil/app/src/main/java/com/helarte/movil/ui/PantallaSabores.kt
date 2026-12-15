package com.helarte.movil.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.helarte.movil.modelo.Sabor
import com.helarte.movil.viewmodel.SaboresViewModel

/** Sabores: el interruptor apagado marca el sabor agotado en la carta web. */
@Composable
fun PantallaSabores(vm: SaboresViewModel) {
    val estado by vm.estado.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.cargar() }

    Column(Modifier.fillMaxSize()) {
        Encabezado("Sabores", cargando = estado.cargando, alRecargar = vm::cargar)
        Text(
            "Apague el interruptor cuando un sabor se acabe: deja de aparecer en la carta web. " +
                "Enciéndalo de nuevo al reponerlo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        estado.error?.let { AvisoDeError(it, vm::descartarError) }

        if (estado.sabores.isEmpty() && !estado.cargando && estado.error == null) {
            Vacio("No hay sabores", "Revise la dirección de la API en Ajustes.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(estado.sabores, key = { it.id }) { sabor ->
                    FilaSabor(
                        sabor = sabor,
                        cambiando = sabor.id in estado.cambiando,
                        alCambiar = { vm.cambiarDisponibilidad(sabor, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilaSabor(sabor: Sabor, cambiando: Boolean, alCambiar: (Boolean) -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(sabor.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val detalle = buildList {
                    if (sabor.esPremium) add("Premium +${pesos(sabor.recargo)}")
                    add(if (sabor.disponible) "Disponible" else "Agotado")
                }.joinToString(" · ")
                Text(
                    detalle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (sabor.disponible) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                )
            }
            Switch(
                checked = sabor.disponible,
                onCheckedChange = alCambiar,
                enabled = !cambiando,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.secondary,
                ),
                modifier = Modifier.semantics {
                    contentDescription = "${sabor.nombre} disponible"
                },
            )
        }
    }
}
