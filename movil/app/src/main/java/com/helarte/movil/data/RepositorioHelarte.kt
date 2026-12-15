package com.helarte.movil.data

import com.helarte.movil.modelo.CambioDeDisponibilidad
import com.helarte.movil.modelo.EstadoPedido
import com.helarte.movil.modelo.Pedido
import com.helarte.movil.modelo.Sabor
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Acceso a la API de Helarte. La url no se fija al construirlo: se pide a
 * [urlBase] en cada llamada, asi un cambio en Ajustes vale desde la siguiente
 * peticion sin reiniciar la app.
 *
 * Todo fallo sale como [ErrorDeApi] con un mensaje para el empleado.
 */
class RepositorioHelarte(
    private val urlBase: suspend () -> String,
    private val cliente: OkHttpClient = clientePorDefecto(),
) {

    private val json = Json { ignoreUnknownKeys = true }

    /** Ultimo Retrofit construido, junto con la url para la que se construyo. */
    @Volatile
    private var cache: Pair<String, ApiHelarte>? = null

    suspend fun pedidos(estado: EstadoPedido? = null): List<Pedido> =
        llamar(urlBase()) { pedidos(estado?.valorApi) }

    suspend fun avanzarPedido(codigo: String): Pedido =
        llamar(urlBase()) { avanzarPedido(codigo) }

    suspend fun sabores(): List<Sabor> =
        llamar(urlBase()) { sabores() }

    suspend fun cambiarDisponibilidad(id: Int, disponible: Boolean): Sabor =
        llamar(urlBase()) { cambiarDisponibilidad(id, CambioDeDisponibilidad(disponible)) }

    /**
     * Comprueba que en [url] responde la API de Helarte, sin tocar la url
     * guardada. Devuelve cuantos sabores tiene el catalogo.
     */
    suspend fun probarConexion(url: String): Int =
        llamar(url) { sabores() }.size

    private suspend fun <T> llamar(url: String, accion: suspend ApiHelarte.() -> T): T {
        val api = apiPara(url)
        return try {
            api.accion()
        } catch (e: HttpException) {
            throw traducir(e)
        } catch (e: SerializationException) {
            throw respuestaInvalida(url, e)
        } catch (e: IllegalArgumentException) {
            throw respuestaInvalida(url, e)
        } catch (e: IOException) {
            throw ErrorDeApi(
                "No se pudo conectar con ${url.removeSuffix("/")}. Revise la dirección en " +
                    "Ajustes, que la API esté corriendo y que el celular esté en la misma red Wi-Fi que el PC.",
                codigo = ErrorDeApi.SIN_CONEXION,
                causa = e,
            )
        }
    }

    private fun apiPara(url: String): ApiHelarte {
        cache?.let { (urlCacheada, api) -> if (urlCacheada == url) return api }
        val api = Retrofit.Builder()
            .baseUrl(url)
            .client(cliente)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApiHelarte::class.java)
        cache = url to api
        return api
    }

    /** Lee el cuerpo de error del backend: {"detail": "...", "codigo": "..."}. */
    private fun traducir(e: HttpException): ErrorDeApi {
        val estado = e.code()
        val cuerpo = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        val objeto = cuerpo?.let { runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
        val detalle = (objeto?.get("detail") as? JsonPrimitive)?.contentOrNull
        val codigo = (objeto?.get("codigo") as? JsonPrimitive)?.contentOrNull
        val mensaje = when {
            detalle != null -> detalle
            estado == 422 -> "La API rechazó los datos enviados (HTTP 422)."
            estado == 404 -> "La API no encontró lo que se pidió (HTTP 404). ¿Es la dirección de Helarte?"
            else -> "La API respondió con un error (HTTP $estado)."
        }
        return ErrorDeApi(mensaje, codigo = codigo, estadoHttp = estado, causa = e)
    }

    private fun respuestaInvalida(url: String, causa: Throwable) = ErrorDeApi(
        "${url.removeSuffix("/")} respondió, pero no parece la API de Helarte.",
        codigo = ErrorDeApi.RESPUESTA_INVALIDA,
        causa = causa,
    )

    companion object {
        /** Tiempos cortos: el servidor esta en la red local, no en internet. */
        fun clientePorDefecto(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}
