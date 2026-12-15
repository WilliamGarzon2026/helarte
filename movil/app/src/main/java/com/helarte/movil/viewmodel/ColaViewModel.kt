package com.helarte.movil.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.helarte.movil.data.ErrorDeApi
import com.helarte.movil.data.RepositorioHelarte
import com.helarte.movil.modelo.EstadoPedido
import com.helarte.movil.modelo.Pedido
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Lo que muestra la pantalla de cola de pedidos. */
data class EstadoCola(
    val pedidos: List<Pedido> = emptyList(),
    /** null = todos los estados. */
    val filtro: EstadoPedido? = null,
    val cargando: Boolean = false,
    /** Codigos de los pedidos con un cambio de estado en curso. */
    val avanzando: Set<String> = emptySet(),
    val error: String? = null,
)

/** Cola de pedidos: listar, filtrar por estado y avanzar con un toque. */
class ColaViewModel(private val repositorio: RepositorioHelarte) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoCola())
    val estado: StateFlow<EstadoCola> = _estado.asStateFlow()

    private var carga: Job? = null

    /** Vuelve a pedir la cola con el filtro actual. */
    fun cargar() {
        val filtro = _estado.value.filtro
        carga?.cancel()
        carga = viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }
            try {
                val pedidos = repositorio.pedidos(filtro)
                _estado.update { it.copy(pedidos = pedidos, cargando = false) }
            } catch (e: ErrorDeApi) {
                _estado.update { it.copy(cargando = false, error = e.message) }
            }
        }
    }

    fun filtrar(estado: EstadoPedido?) {
        _estado.update { it.copy(filtro = estado, pedidos = if (it.filtro == estado) it.pedidos else emptyList()) }
        cargar()
    }

    /**
     * Pasa el pedido a su siguiente estado. Un pedido entregado ya termino y
     * se ignora. Si hay filtro y el pedido deja de cumplirlo, sale de la lista.
     */
    fun avanzar(pedido: Pedido) {
        if (pedido.estado.siguiente == null || pedido.codigo in _estado.value.avanzando) return
        _estado.update { it.copy(avanzando = it.avanzando + pedido.codigo, error = null) }
        viewModelScope.launch {
            try {
                val nuevo = repositorio.avanzarPedido(pedido.codigo)
                _estado.update { actual ->
                    val pedidos = actual.pedidos.mapNotNull { p ->
                        when {
                            p.codigo != nuevo.codigo -> p
                            actual.filtro != null && nuevo.estado != actual.filtro -> null
                            else -> nuevo
                        }
                    }
                    actual.copy(pedidos = pedidos, avanzando = actual.avanzando - pedido.codigo)
                }
            } catch (e: ErrorDeApi) {
                _estado.update { it.copy(avanzando = it.avanzando - pedido.codigo, error = e.message) }
            }
        }
    }

    fun descartarError() {
        _estado.update { it.copy(error = null) }
    }
}
