package com.helarte.movil.viewmodel

import com.helarte.movil.data.AlmacenDeUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach

/*
 * Utilidades comunes de las pruebas de ViewModel: un Main de prueba (no hay
 * Looper de Android en la JVM) y un servidor HTTP simulado por prueba.
 */

@OptIn(ExperimentalCoroutinesApi::class)
abstract class PruebaConServidor {

    protected lateinit var servidor: MockWebServer

    /** Url del servidor simulado tal como la daria Retrofit (con barra final). */
    protected val url: String
        get() = servidor.url("/").toString()

    @BeforeEach
    fun prepararBase() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        servidor = MockWebServer()
        servidor.start()
    }

    @AfterEach
    fun limpiarBase() {
        servidor.shutdown()
        Dispatchers.resetMain()
    }

    protected fun responder(codigo: Int, cuerpo: String) {
        servidor.enqueue(
            MockResponse()
                .setResponseCode(codigo)
                .setHeader("Content-Type", "application/json")
                .setBody(cuerpo),
        )
    }
}

/** Espera (con limite) a que el estado cumpla la condicion. */
suspend fun <T> StateFlow<T>.esperar(condicion: (T) -> Boolean): T =
    withTimeout(5_000) { first(condicion) }

/** Almacen de url en memoria, en lugar de DataStore. */
class AlmacenEnMemoria(inicial: String) : AlmacenDeUrl {
    private val valor = MutableStateFlow(inicial)
    override val url: StateFlow<String> = valor
    val guardadas = mutableListOf<String>()

    override suspend fun guardar(url: String) {
        guardadas += url
        valor.value = url
    }
}

object JsonDePrueba {
    fun pedido(codigo: String, estado: String) = """
        {
          "codigo": "$codigo",
          "estado": "$estado",
          "creado_en": "2026-12-14T10:15:30.123456",
          "total": 7500,
          "lineas": [
            {
              "presentacion": {"id": 1, "nombre": "Cono sencillo"},
              "sabores": [{"id": 2, "nombre": "Chocolate"}],
              "toppings": [{"id": 1, "nombre": "Chispas de colores"}],
              "precio": 7500
            }
          ]
        }
    """.trimIndent()

    fun lista(vararg elementos: String) = elementos.joinToString(prefix = "[", postfix = "]")

    fun sabor(id: Int, nombre: String, disponible: Boolean) =
        """{"id": $id, "nombre": "$nombre", "categoria": "estandar", "recargo": 0, "disponible": $disponible}"""
}
