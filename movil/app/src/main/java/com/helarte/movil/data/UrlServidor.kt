package com.helarte.movil.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Reglas sobre la direccion de la API que escribe el empleado en Ajustes. */
object UrlServidor {

    /**
     * Solo un ejemplo de IP de red local para que el campo no arranque vacio.
     * No apunta a ningun servidor real: el empleado lo cambia por la IP del PC.
     */
    const val POR_DEFECTO = "http://192.168.1.100:8000"

    /**
     * Devuelve la url lista para Retrofit (con esquema y barra final), o null
     * si el texto no es una direccion http(s) valida. Sin esquema se asume
     * http, que es como corre uvicorn en la red local.
     */
    fun normalizar(texto: String): String? {
        val limpio = texto.trim()
        if (limpio.isEmpty() || limpio.any { it.isWhitespace() }) return null
        val conEsquema = if ("://" in limpio) limpio else "http://$limpio"
        val url = conEsquema.toHttpUrlOrNull() ?: return null
        if (url.host.isBlank()) return null
        val resultado = url.toString().trimEnd('/')
        return "$resultado/"
    }
}
