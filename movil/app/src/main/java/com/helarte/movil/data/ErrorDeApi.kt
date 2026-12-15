package com.helarte.movil.data

/**
 * Cualquier fallo al hablar con la API, con un mensaje que se puede mostrar
 * tal cual al empleado.
 *
 * @param codigo el `codigo` del backend (p. ej. TransicionDeEstadoInvalida),
 *   o uno de los propios de la app cuando no hubo respuesta util.
 * @param estadoHttp el estado HTTP, si llego a haber respuesta.
 */
class ErrorDeApi(
    mensaje: String,
    val codigo: String? = null,
    val estadoHttp: Int? = null,
    causa: Throwable? = null,
) : Exception(mensaje, causa) {

    companion object {
        /** No se pudo abrir conexion con el servidor. */
        const val SIN_CONEXION = "SinConexion"

        /** Respondio algo, pero no lo que responde la API de Helarte. */
        const val RESPUESTA_INVALIDA = "RespuestaInvalida"
    }
}
