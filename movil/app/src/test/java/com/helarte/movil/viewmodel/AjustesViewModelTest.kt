package com.helarte.movil.viewmodel

import com.helarte.movil.data.RepositorioHelarte
import com.helarte.movil.data.UrlServidor
import com.helarte.movil.viewmodel.JsonDePrueba.lista
import com.helarte.movil.viewmodel.JsonDePrueba.sabor
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AjustesViewModelTest : PruebaConServidor() {

    private fun crear(inicial: String): Pair<AjustesViewModel, AlmacenEnMemoria> {
        val almacen = AlmacenEnMemoria(inicial)
        val repositorio = RepositorioHelarte(urlBase = { UrlServidor.normalizar(almacen.url.value)!! })
        return AjustesViewModel(almacen, repositorio) to almacen
    }

    /** La url del servidor simulado como la escribiria el empleado: sin esquema. */
    private val urlEscrita: String
        get() = "${servidor.hostName}:${servidor.port}"

    @Test
    fun `al abrir muestra la url guardada en el campo`() = runBlocking {
        val (vm, _) = crear(UrlServidor.POR_DEFECTO)

        val estado = vm.estado.esperar { it.urlGuardada.isNotEmpty() }

        assertEquals("http://192.168.1.100:8000", estado.texto)
        assertEquals("http://192.168.1.100:8000", estado.urlGuardada)
        assertEquals(Conexion.SinProbar, estado.conexion)
    }

    @Test
    fun `una url invalida no se guarda`() = runBlocking {
        val (vm, almacen) = crear(UrlServidor.POR_DEFECTO)
        vm.estado.esperar { it.urlGuardada.isNotEmpty() }

        vm.editar("esto no es una url")
        vm.guardarYProbar()

        assertNotNull(vm.estado.value.errorFormato)
        assertTrue(almacen.guardadas.isEmpty())
        assertEquals(Conexion.SinProbar, vm.estado.value.conexion)
    }

    @Test
    fun `guardar normaliza la url y confirma que la api responde`() = runBlocking {
        val (vm, almacen) = crear(UrlServidor.POR_DEFECTO)
        vm.estado.esperar { it.urlGuardada.isNotEmpty() }
        responder(200, lista(sabor(1, "Vainilla", true), sabor(2, "Chocolate", true)))

        vm.editar(urlEscrita)
        vm.guardarYProbar()
        val estado = vm.estado.esperar { it.conexion is Conexion.Exitosa }

        val esperada = "http://$urlEscrita"
        assertEquals(listOf(esperada), almacen.guardadas)
        assertEquals(esperada, estado.urlGuardada)
        assertEquals(esperada, estado.texto)
        assertNull(estado.errorFormato)
        assertTrue((estado.conexion as Conexion.Exitosa).mensaje.contains("2 sabores"))
        assertEquals("/api/sabores", servidor.takeRequest().path)
    }

    @Test
    fun `si no hay api en esa direccion se guarda igual y se avisa`() = runBlocking {
        val (vm, almacen) = crear(UrlServidor.POR_DEFECTO)
        vm.estado.esperar { it.urlGuardada.isNotEmpty() }
        val escrita = urlEscrita
        servidor.shutdown()

        vm.editar(escrita)
        vm.guardarYProbar()
        val estado = vm.estado.esperar { it.conexion is Conexion.Fallida }

        assertEquals(listOf("http://$escrita"), almacen.guardadas)
        val fallo = assertInstanceOf(Conexion.Fallida::class.java, estado.conexion)
        assertTrue(fallo.mensaje.startsWith("No se pudo conectar"), fallo.mensaje)
    }

    @Test
    fun `probar la url guardada no la cambia`() = runBlocking {
        val (vm, almacen) = crear(url.removeSuffix("/"))
        vm.estado.esperar { it.urlGuardada.isNotEmpty() }
        responder(200, lista(sabor(1, "Vainilla", true)))

        vm.probarGuardada()
        val estado = vm.estado.esperar { it.conexion is Conexion.Exitosa }

        assertTrue(almacen.guardadas.isEmpty())
        assertTrue((estado.conexion as Conexion.Exitosa).mensaje.contains("1 sabor"))
    }
}
