package com.helarte.movil.viewmodel

import com.helarte.movil.data.RepositorioHelarte
import com.helarte.movil.viewmodel.JsonDePrueba.lista
import com.helarte.movil.viewmodel.JsonDePrueba.sabor
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SaboresViewModelTest : PruebaConServidor() {

    private lateinit var vm: SaboresViewModel

    @BeforeEach
    fun crear() {
        vm = SaboresViewModel(RepositorioHelarte(urlBase = { url }))
    }

    private fun cargarDos() = runBlocking {
        responder(200, lista(sabor(1, "Vainilla", true), sabor(4, "Maracuyá", false)))
        vm.cargar()
        vm.estado.esperar { it.sabores.size == 2 }
        servidor.takeRequest()
    }

    @Test
    fun `cargar trae todos los sabores con su disponibilidad`() = runBlocking {
        cargarDos()

        val estado = vm.estado.value
        assertEquals(listOf("Vainilla", "Maracuyá"), estado.sabores.map { it.nombre })
        assertEquals(listOf(true, false), estado.sabores.map { it.disponible })
        assertFalse(estado.cargando)
    }

    @Test
    fun `apagar el interruptor marca el sabor agotado`() = runBlocking {
        cargarDos()

        responder(200, sabor(1, "Vainilla", false))
        vm.cambiarDisponibilidad(vm.estado.value.sabores[0], disponible = false)
        val estado = vm.estado.esperar { !it.sabores[0].disponible }

        assertTrue(estado.cambiando.isEmpty())
        val peticion = servidor.takeRequest()
        assertEquals("PATCH", peticion.method)
        assertEquals("/api/sabores/1", peticion.path)
        assertEquals("""{"disponible":false}""", peticion.body.readUtf8())
    }

    @Test
    fun `encender el interruptor repone el sabor`() = runBlocking {
        cargarDos()

        responder(200, sabor(4, "Maracuyá", true))
        vm.cambiarDisponibilidad(vm.estado.value.sabores[1], disponible = true)
        val estado = vm.estado.esperar { it.sabores[1].disponible }

        assertEquals("/api/sabores/4", servidor.takeRequest().path)
        assertTrue(estado.sabores[0].disponible)
    }

    @Test
    fun `si la api falla el sabor queda como estaba y se avisa`() = runBlocking {
        cargarDos()

        responder(404, """{"detail": "No existe el sabor 1", "codigo": "NoEncontrado"}""")
        vm.cambiarDisponibilidad(vm.estado.value.sabores[0], disponible = false)
        val estado = vm.estado.esperar { it.error != null }

        assertEquals("No existe el sabor 1", estado.error)
        assertTrue(estado.sabores[0].disponible)
        assertTrue(estado.cambiando.isEmpty())
    }
}
