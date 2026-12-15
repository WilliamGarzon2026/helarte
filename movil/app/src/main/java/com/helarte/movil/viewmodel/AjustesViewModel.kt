package com.helarte.movil.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.helarte.movil.data.AlmacenDeUrl
import com.helarte.movil.data.ErrorDeApi
import com.helarte.movil.data.RepositorioHelarte
import com.helarte.movil.data.UrlServidor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Resultado de la ultima prueba de conexion con la API. */
sealed interface Conexion {
    data object SinProbar : Conexion
    data object Probando : Conexion
    data class Exitosa(val mensaje: String) : Conexion
    data class Fallida(val mensaje: String) : Conexion
}

data class EstadoAjustes(
    /** Lo que hay escrito en el campo, guardado o no. */
    val texto: String = "",
    val urlGuardada: String = "",
    val errorFormato: String? = null,
    val conexion: Conexion = Conexion.SinProbar,
)

/** Ajustes: la direccion de la API, editable y persistente, y su prueba. */
class AjustesViewModel(
    private val almacen: AlmacenDeUrl,
    private val repositorio: RepositorioHelarte,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoAjustes())
    val estado: StateFlow<EstadoAjustes> = _estado.asStateFlow()

    private var prueba: Job? = null

    init {
        viewModelScope.launch {
            almacen.url.collect { guardada ->
                // El campo se llena con lo guardado solo al abrir, para no
                // pisar lo que el empleado este escribiendo.
                _estado.update {
                    it.copy(urlGuardada = guardada, texto = it.texto.ifEmpty { guardada })
                }
            }
        }
    }

    fun editar(texto: String) {
        _estado.update { it.copy(texto = texto, errorFormato = null) }
    }

    /** Valida el campo, lo guarda y prueba que alli responda la API. */
    fun guardarYProbar() {
        val normalizada = UrlServidor.normalizar(_estado.value.texto)
        if (normalizada == null) {
            _estado.update {
                it.copy(errorFormato = "Escriba una dirección como ${UrlServidor.POR_DEFECTO}")
            }
            return
        }
        val visible = normalizada.removeSuffix("/")
        _estado.update { it.copy(texto = visible, urlGuardada = visible, errorFormato = null) }
        probar(normalizada) { almacen.guardar(visible) }
    }

    /** Prueba la url guardada sin cambiarla, p. ej. al abrir la pantalla. */
    fun probarGuardada() {
        val normalizada = UrlServidor.normalizar(_estado.value.urlGuardada) ?: return
        probar(normalizada) {}
    }

    private fun probar(url: String, antes: suspend () -> Unit) {
        prueba?.cancel()
        _estado.update { it.copy(conexion = Conexion.Probando) }
        prueba = viewModelScope.launch {
            antes()
            val conexion = try {
                val cantidad = repositorio.probarConexion(url)
                val sabores = if (cantidad == 1) "1 sabor" else "$cantidad sabores"
                Conexion.Exitosa("Conectado. La API respondió con $sabores.")
            } catch (e: ErrorDeApi) {
                Conexion.Fallida(e.message ?: "No se pudo conectar.")
            }
            _estado.update { it.copy(conexion = conexion) }
        }
    }
}
