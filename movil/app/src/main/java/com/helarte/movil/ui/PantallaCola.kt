package com.helarte.movil.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.helarte.movil.modelo.EstadoPedido
import com.helarte.movil.modelo.LineaPedido
import com.helarte.movil.modelo.Pedido
import com.helarte.movil.viewmodel.ColaViewModel

/** Cola de pedidos: un toque en la tarjeta pasa el pedido al siguiente estado. */
@Composable
fun PantallaCola(vm: ColaViewModel) {
    val estado by vm.estado.collectAsStateWithLifecycle()

    // Al entrar a la pestaña se recarga: la cola cambia todo el tiempo.
    LaunchedEffect(Unit) { vm.cargar() }

    Column(Modifier.fillMaxSize()) {
        Encabezado("Cola de pedidos", cargando = estado.cargando, alRecargar = vm::cargar)

        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChipDeFiltro("Todos", estado.filtro == null) { vm.filtrar(null) }
            EstadoPedido.entries.forEach { e ->
                ChipDeFiltro(e.etiqueta, estado.filtro == e) { vm.filtrar(e) }
            }
        }

        estado.error?.let { AvisoDeError(it, vm::descartarError) }

        if (estado.pedidos.isEmpty() && !estado.cargando && estado.error == null) {
            Vacio(
                titulo = if (estado.filtro == null) "No hay pedidos" else "No hay pedidos en «${estado.filtro!!.etiqueta}»",
                detalle = "Los pedidos que se hacen en la carta web aparecen aquí. Toque recargar para ver los nuevos.",
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(estado.pedidos, key = { it.codigo }) { pedido ->
                    TarjetaPedido(
                        pedido = pedido,
                        avanzando = pedido.codigo in estado.avanzando,
                        alTocar = { vm.avanzar(pedido) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChipDeFiltro(texto: String, elegido: Boolean, alTocar: () -> Unit) {
    FilterChip(
        selected = elegido,
        onClick = alTocar,
        label = { Text(texto) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

@Composable
private fun TarjetaPedido(pedido: Pedido, avanzando: Boolean, alTocar: () -> Unit) {
    val siguiente = pedido.estado.siguiente
    Card(
        onClick = alTocar,
        enabled = siguiente != null && !avanzando,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            disabledContainerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(pedido.codigo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    hora(pedido.creadoEn),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 10.dp).weight(1f),
                )
                EtiquetaDeEstado(pedido.estado)
            }

            pedido.lineas.forEach { linea ->
                Text(
                    describir(linea),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    pesos(pedido.total),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                when {
                    avanzando -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    siguiente != null -> Text(
                        "Tocar → ${siguiente.etiqueta}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    else -> Text(
                        "Terminado",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun EtiquetaDeEstado(estado: EstadoPedido) {
    val (fondo, texto) = coloresDeEstado(estado)
    Surface(color = fondo, contentColor = texto, shape = RoundedCornerShape(50)) {
        Text(
            estado.etiqueta,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** "Vaso doble: Vainilla, Pistacho + Chispas de colores". */
private fun describir(linea: LineaPedido): String {
    val sabores = linea.sabores.joinToString { it.nombre }
    val toppings = if (linea.toppings.isEmpty()) "" else " + " + linea.toppings.joinToString { it.nombre }
    return "${linea.presentacion.nombre}: $sabores$toppings"
}
