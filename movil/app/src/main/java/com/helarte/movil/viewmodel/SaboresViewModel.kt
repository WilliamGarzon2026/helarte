package com.helarte.movil.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.helarte.movil.data.ErrorDeApi
import com.helarte.movil.data.RepositorioHelarte
import com.helarte.movil.modelo.Sabor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Lo que muestra la pantalla de sabores. */
data class EstadoSabores(
    val sabores: List<Sabor> = emptyList(),
    val cargando: Boolean = false,
    /** Ids de los sabores con un cambio en curso: su interruptor se bloquea. */
    val cambiando: Set<Int> = emptySet(),
    val error: String? = null,
)

/** Sabores con un interruptor: encendido = disponible, apagado = agotado. */
class SaboresViewModel(private val repositorio: RepositorioHelarte) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoSabores())
    val estado: StateFlow<EstadoSabores> = _estado.asStateFlow()

    private var carga: Job? = null

    fun cargar() {
        carga?.cancel()
        carga = viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }
            try {
                val sabores = repositorio.sabores()
                _estado.update { it.copy(sabores = sabores, cargando = false) }
            } catch (e: ErrorDeApi) {
                _estado.update { it.copy(cargando = false, error = e.message) }
            }
        }
    }

    /**
     * El interruptor solo cambia cuando la API confirma: si falla, el sabor
     * queda como estaba y se muestra el motivo.
     */
    fun cambiarDisponibilidad(sabor: Sabor, disponible: Boolean) {
        if (sabor.id in _estado.value.cambiando) return
        _estado.update { it.copy(cambiando = it.cambiando + sabor.id, error = null) }
        viewModelScope.launch {
            try {
                val nuevo = repositorio.cambiarDisponibilidad(sabor.id, disponible)
                _estado.update { actual ->
                    actual.copy(
                        sabores = actual.sabores.map { if (it.id == nuevo.id) nuevo else it },
                        cambiando = actual.cambiando - sabor.id,
                    )
                }
            } catch (e: ErrorDeApi) {
                _estado.update { it.copy(cambiando = it.cambiando - sabor.id, error = e.message) }
            }
        }
    }

    fun descartarError() {
        _estado.update { it.copy(error = null) }
    }
}
