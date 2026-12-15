package com.helarte.movil.viewmodel

import com.helarte.movil.data.RepositorioHelarte
import com.helarte.movil.modelo.EstadoPedido
import com.helarte.movil.viewmodel.JsonDePrueba.lista
import com.helarte.movil.viewmodel.JsonDePrueba.pedido
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ColaViewModelTest : PruebaConServidor() {

    private lateinit var vm: ColaViewModel

    @BeforeEach
    fun crear() {
        vm = ColaViewModel(RepositorioHelarte(urlBase = { url }))
    }

    @Test
    fun `cargar trae la cola completa`() = runBlocking {
        responder(200, lista(pedido("H-0001", "recibido"), pedido("H-0002", "listo")))

        vm.cargar()
        val estado = vm.estado.esperar { !it.cargando && it.pedidos.isNotEmpty() }

        assertEquals(listOf("H-0001", "H-0002"), estado.pedidos.map { it.codigo })
        assertNull(estado.filtro)
        assertNull(estado.error)
        assertEquals("/api/pedidos", servidor.takeRequest().path)
    }

    @Test
    fun `filtrar pide solo los pedidos de ese estado`() = runBlocking {
        responder(200, lista(pedido("H-0002", "listo")))

        vm.filtrar(EstadoPedido.LISTO)
        val estado = vm.estado.esperar { !it.cargando && it.pedidos.isNotEmpty() }

        assertEquals(EstadoPedido.LISTO, estado.filtro)
        assertEquals("/api/pedidos?estado=listo", servidor.takeRequest().path)
    }

    @Test
    fun `tocar un pedido lo pasa al siguiente estado`() = runBlocking {
        responder(200, lista(pedido("H-0001", "recibido"), pedido("H-0002", "listo")))
        vm.cargar()
        val cargado = vm.estado.esperar { it.pedidos.size == 2 }
        servidor.takeRequest()

        responder(200, pedido("H-0001", "en_preparacion"))
        vm.avanzar(cargado.pedidos[0])
        val estado = vm.estado.esperar { it.pedidos[0].estado == EstadoPedido.EN_PREPARACION }

        assertEquals(listOf("H-0001", "H-0002"), estado.pedidos.map { it.codigo })
        assertTrue(estado.avanzando.isEmpty())
        val peticion = servidor.takeRequest()
        assertEquals("PATCH", peticion.method)
        assertEquals("/api/pedidos/H-0001", peticion.path)
    }

    @Test
    fun `con filtro el pedido que avanza sale de la lista`() = runBlocking {
        responder(200, lista(pedido("H-0001", "recibido"), pedido("H-0003", "recibido")))
        vm.filtrar(EstadoPedido.RECIBIDO)
        val cargado = vm.estado.esperar { it.pedidos.size == 2 }

        responder(200, pedido("H-0001", "en_preparacion"))
        vm.avanzar(cargado.pedidos[0])
        val estado = vm.estado.esperar { it.pedidos.size == 1 }

        assertEquals("H-0003", estado.pedidos.single().codigo)
    }

    @Test
    fun `un pedido entregado no se puede tocar`() = runBlocking {
        responder(200, lista(pedido("H-0009", "entregado")))
        vm.cargar()
        val cargado = vm.estado.esperar { it.pedidos.isNotEmpty() }

        vm.avanzar(cargado.pedidos[0])

        assertEquals(1, servidor.requestCount)
        assertEquals(EstadoPedido.ENTREGADO, vm.estado.value.pedidos[0].estado)
    }

    @Test
    fun `un rechazo del backend se muestra y no cambia la lista`() = runBlocking {
        responder(200, lista(pedido("H-0001", "listo")))
        vm.cargar()
        val cargado = vm.estado.esperar { it.pedidos.isNotEmpty() }

        responder(409, """{"detail": "El pedido H-0001 ya fue entregado", "codigo": "TransicionDeEstadoInvalida"}""")
        vm.avanzar(cargado.pedidos[0])
        val estado = vm.estado.esperar { it.error != null }

        assertEquals("El pedido H-0001 ya fue entregado", estado.error)
        assertEquals(EstadoPedido.LISTO, estado.pedidos[0].estado)
        assertTrue(estado.avanzando.isEmpty())

        vm.descartarError()
        assertNull(vm.estado.value.error)
    }

    @Test
    fun `sin servidor la cola explica que no hay conexion`() = runBlocking {
        servidor.shutdown()

        vm.cargar()
        val estado = vm.estado.esperar { it.error != null }

        assertTrue(estado.error!!.startsWith("No se pudo conectar"), estado.error)
        assertEquals(false, estado.cargando)
    }
}
