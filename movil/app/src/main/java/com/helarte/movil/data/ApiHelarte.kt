package com.helarte.movil.data

import com.helarte.movil.modelo.CambioDeDisponibilidad
import com.helarte.movil.modelo.Pedido
import com.helarte.movil.modelo.Sabor
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query

/** Los endpoints de la API que usa el empleado de mostrador. */
interface ApiHelarte {

    @GET("api/pedidos")
    suspend fun pedidos(@Query("estado") estado: String?): List<Pedido>

    /** Sin cuerpo: el backend pasa el pedido al siguiente estado. */
    @PATCH("api/pedidos/{codigo}")
    suspend fun avanzarPedido(@Path("codigo") codigo: String): Pedido

    @GET("api/sabores")
    suspend fun sabores(): List<Sabor>

    @PATCH("api/sabores/{id}")
    suspend fun cambiarDisponibilidad(@Path("id") id: Int, @Body cambio: CambioDeDisponibilidad): Sabor
}
