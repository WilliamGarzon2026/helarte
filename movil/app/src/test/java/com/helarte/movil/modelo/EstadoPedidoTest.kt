package com.helarte.movil.modelo

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class EstadoPedidoTest {

    @Test
    fun `cada estado conoce el siguiente y entregado es el ultimo`() {
        assertEquals(EstadoPedido.EN_PREPARACION, EstadoPedido.RECIBIDO.siguiente)
        assertEquals(EstadoPedido.LISTO, EstadoPedido.EN_PREPARACION.siguiente)
        assertEquals(EstadoPedido.ENTREGADO, EstadoPedido.LISTO.siguiente)
        assertNull(EstadoPedido.ENTREGADO.siguiente)
    }

    @Test
    fun `el valor de la api coincide con el contrato`() {
        assertEquals(
            listOf("recibido", "en_preparacion", "listo", "entregado"),
            EstadoPedido.entries.map { it.valorApi },
        )
    }

    @Test
    fun `las etiquetas son legibles para el empleado`() {
        assertEquals(
            listOf("Recibido", "En preparación", "Listo", "Entregado"),
            EstadoPedido.entries.map { it.etiqueta },
        )
    }
}
