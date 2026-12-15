package com.helarte.movil.data

import com.helarte.movil.modelo.EstadoPedido
import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** El repositorio contra un servidor HTTP simulado que responde como la API real. */
class RepositorioHelarteTest {

    private lateinit var servidor: MockWebServer
    private lateinit var url: String
    private lateinit var repositorio: RepositorioHelarte

    @BeforeEach
    fun arrancar() {
        servidor = MockWebServer()
        servidor.start()
        url = servidor.url("/").toString()
        repositorio = RepositorioHelarte(urlBase = { url })
    }

    @AfterEach
    fun detener() {
        servidor.shutdown()
    }

    private fun responder(codigo: Int, cuerpo: String) {
        servidor.enqueue(
            MockResponse()
                .setResponseCode(codigo)
                .setHeader("Content-Type", "application/json")
                .setBody(cuerpo),
        )
    }

    // --- Pedidos ---------------------------------------------------------

    @Test
    fun `lista los pedidos con sus lineas y el total exacto`() = runBlocking {
        responder(200, Json.COLA)

        val pedidos = repositorio.pedidos()

        assertEquals(2, pedidos.size)
        val primero = pedidos[0]
        assertEquals("H-0001", primero.codigo)
        assertEquals(EstadoPedido.RECIBIDO, primero.estado)
        assertEquals(BigDecimal("19800"), primero.total)
        assertEquals("2026-12-14T10:15:30.123456", primero.creadoEn)
        val linea = primero.lineas.single()
        assertEquals("Vaso doble", linea.presentacion.nombre)
        assertEquals(listOf("Vainilla", "Pistacho"), linea.sabores.map { it.nombre })
        assertEquals(listOf("Chispas de colores"), linea.toppings.map { it.nombre })
        assertEquals(BigDecimal("19800"), linea.precio)
        assertEquals(EstadoPedido.EN_PREPARACION, pedidos[1].estado)

        val peticion = servidor.takeRequest()
        assertEquals("GET", peticion.method)
        assertEquals("/api/pedidos", peticion.path)
    }

    @Test
    fun `filtra por estado con el valor que entiende la api`() = runBlocking {
        responder(200, "[]")

        repositorio.pedidos(EstadoPedido.EN_PREPARACION)

        assertEquals("/api/pedidos?estado=en_preparacion", servidor.takeRequest().path)
    }

    @Test
    fun `avanzar un pedido es un PATCH sin cuerpo`() = runBlocking {
        responder(200, Json.pedido("H-0001", "en_preparacion"))

        val pedido = repositorio.avanzarPedido("H-0001")

        assertEquals(EstadoPedido.EN_PREPARACION, pedido.estado)
        val peticion = servidor.takeRequest()
        assertEquals("PATCH", peticion.method)
        assertEquals("/api/pedidos/H-0001", peticion.path)
        assertEquals(0L, peticion.bodySize)
    }

    @Test
    fun `un 409 se convierte en ErrorDeApi con el mensaje y el codigo del backend`() {
        responder(
            409,
            """{"detail": "El pedido H-0001 ya fue entregado", "codigo": "TransicionDeEstadoInvalida"}""",
        )

        val error = assertThrows<ErrorDeApi> { runBlocking { repositorio.avanzarPedido("H-0001") } }

        assertEquals("El pedido H-0001 ya fue entregado", error.message)
        assertEquals("TransicionDeEstadoInvalida", error.codigo)
        assertEquals(409, error.estadoHttp)
    }

    @Test
    fun `un 422 con detalle en lista da un mensaje legible`() {
        responder(422, """{"detail": [{"loc": ["body"], "msg": "Field required"}]}""")

        val error = assertThrows<ErrorDeApi> { runBlocking { repositorio.sabores() } }

        assertEquals("La API rechazó los datos enviados (HTTP 422).", error.message)
        assertNull(error.codigo)
    }

    // --- Sabores ---------------------------------------------------------

    @Test
    fun `lista todos los sabores incluidos los agotados`() = runBlocking {
        responder(200, Json.SABORES)

        val sabores = repositorio.sabores()

        assertEquals(listOf("Vainilla", "Pistacho", "Maracuyá"), sabores.map { it.nombre })
        val pistacho = sabores[1]
        assertTrue(pistacho.esPremium)
        assertEquals(BigDecimal("2500"), pistacho.recargo)
        assertFalse(sabores[2].disponible)
        assertEquals("/api/sabores", servidor.takeRequest().path)
    }

    @Test
    fun `cambiar disponibilidad envia el booleano en el cuerpo`() = runBlocking {
        responder(
            200,
            """{"id": 4, "nombre": "Maracuyá", "categoria": "estandar", "recargo": 0, "disponible": true}""",
        )

        val sabor = repositorio.cambiarDisponibilidad(4, disponible = true)

        assertTrue(sabor.disponible)
        val peticion = servidor.takeRequest()
        assertEquals("PATCH", peticion.method)
        assertEquals("/api/sabores/4", peticion.path)
        assertEquals("""{"disponible":true}""", peticion.body.readUtf8())
        assertTrue(peticion.getHeader("Content-Type")!!.startsWith("application/json"))
    }

    // --- Url y conexion --------------------------------------------------

    @Test
    fun `cada llamada usa la url vigente en ese momento`() = runBlocking {
        val otro = MockWebServer()
        otro.start()
        try {
            otro.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("[]"))
            responder(200, "[]")

            repositorio.sabores()
            url = otro.url("/").toString()
            repositorio.sabores()

            assertEquals(1, servidor.requestCount)
            assertEquals(1, otro.requestCount)
        } finally {
            otro.shutdown()
        }
    }

    @Test
    fun `sin servidor el error dice a que direccion no pudo conectar`() {
        servidor.shutdown()

        val error = assertThrows<ErrorDeApi> { runBlocking { repositorio.pedidos() } }

        assertEquals(ErrorDeApi.SIN_CONEXION, error.codigo)
        assertTrue(error.message!!.contains(url.removeSuffix("/")), error.message)
    }

    @Test
    fun `probar conexion usa la url indicada y cuenta los sabores`() = runBlocking {
        responder(200, Json.SABORES)
        url = "http://127.0.0.1:1/"

        val sabores = repositorio.probarConexion(servidor.url("/").toString())

        assertEquals(3, sabores)
        assertEquals("/api/sabores", servidor.takeRequest().path)
    }

    @Test
    fun `un servidor que no es Helarte no pasa la prueba de conexion`() {
        servidor.enqueue(
            MockResponse().setHeader("Content-Type", "text/html").setBody("<html>Router</html>"),
        )

        val error = assertThrows<ErrorDeApi> {
            runBlocking { repositorio.probarConexion(servidor.url("/").toString()) }
        }

        assertEquals(ErrorDeApi.RESPUESTA_INVALIDA, error.codigo)
    }

    private object Json {
        fun pedido(codigo: String, estado: String) = """
            {
              "codigo": "$codigo",
              "estado": "$estado",
              "creado_en": "2026-12-14T10:15:30.123456",
              "total": 19800,
              "lineas": [
                {
                  "presentacion": {"id": 2, "nombre": "Vaso doble"},
                  "sabores": [{"id": 1, "nombre": "Vainilla"}, {"id": 3, "nombre": "Pistacho"}],
                  "toppings": [{"id": 1, "nombre": "Chispas de colores"}],
                  "precio": 19800
                }
              ]
            }
        """.trimIndent()

        val COLA = "[${pedido("H-0001", "recibido")}, ${pedido("H-0002", "en_preparacion")}]"

        val SABORES = """
            [
              {"id": 1, "nombre": "Vainilla", "categoria": "estandar", "recargo": 0, "disponible": true},
              {"id": 3, "nombre": "Pistacho", "categoria": "premium", "recargo": 2500, "disponible": true},
              {"id": 4, "nombre": "Maracuyá", "categoria": "estandar", "recargo": 0, "disponible": false}
            ]
        """.trimIndent()
    }
}
