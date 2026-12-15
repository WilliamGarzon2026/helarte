package com.helarte.movil.modelo

import java.math.BigDecimal
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/*
 * DTOs del contrato de la API (docs/ARQUITECTURA.md). Los nombres de campo en
 * JSON van en snake_case como los entrega FastAPI.
 */

/** Estados de un pedido, en el orden en que avanza. */
@Serializable
enum class EstadoPedido(val valorApi: String, val etiqueta: String) {
    @SerialName("recibido") RECIBIDO("recibido", "Recibido"),
    @SerialName("en_preparacion") EN_PREPARACION("en_preparacion", "En preparación"),
    @SerialName("listo") LISTO("listo", "Listo"),
    @SerialName("entregado") ENTREGADO("entregado", "Entregado");

    /** El estado al que pasa con un toque, o null si ya termino. */
    val siguiente: EstadoPedido?
        get() = entries.getOrNull(ordinal + 1)
}

/** Un elemento del catalogo nombrado dentro de un pedido. */
@Serializable
data class Referencia(val id: Int, val nombre: String)

@Serializable
data class LineaPedido(
    val presentacion: Referencia,
    val sabores: List<Referencia>,
    val toppings: List<Referencia>,
    @Serializable(with = DineroSerializer::class) val precio: BigDecimal,
)

@Serializable
data class Pedido(
    val codigo: String,
    val estado: EstadoPedido,
    @SerialName("creado_en") val creadoEn: String,
    @Serializable(with = DineroSerializer::class) val total: BigDecimal,
    val lineas: List<LineaPedido>,
)

@Serializable
data class Sabor(
    val id: Int,
    val nombre: String,
    val categoria: String,
    @Serializable(with = DineroSerializer::class) val recargo: BigDecimal,
    val disponible: Boolean,
) {
    val esPremium: Boolean
        get() = categoria == "premium"
}

/** Cuerpo de PATCH /api/sabores/{id}. */
@Serializable
data class CambioDeDisponibilidad(val disponible: Boolean)

/**
 * El dinero viaja como numero JSON. Se lee desde el texto del numero para no
 * pasar por Double y conservar el valor exacto.
 */
object DineroSerializer : KSerializer<BigDecimal> {
    override val descriptor = PrimitiveSerialDescriptor("Dinero", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): BigDecimal {
        val json = decoder as? JsonDecoder ?: return BigDecimal(decoder.decodeString())
        return BigDecimal(json.decodeJsonElement().jsonPrimitive.content)
    }

    override fun serialize(encoder: Encoder, value: BigDecimal) {
        val json = encoder as? JsonEncoder
        if (json != null) json.encodeJsonElement(JsonPrimitive(value)) else encoder.encodeString(value.toPlainString())
    }
}
