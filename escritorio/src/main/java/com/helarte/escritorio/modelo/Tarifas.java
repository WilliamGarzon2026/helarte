package com.helarte.escritorio.modelo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Todo lo que interviene en un precio, como lo devuelve {@code GET /api/tarifas}.
 *
 * <p>El escritorio muestra y edita estos valores, pero nunca calcula un
 * precio con ellos: eso lo hace solo el servidor.
 */
public record Tarifas(
        BigDecimal precioBolaAdicional,
        List<PrecioBase> presentaciones,
        List<Recargo> sabores,
        List<PrecioTopping> toppings) {

    /** Precio base de una presentacion. */
    public record PrecioBase(int id, String nombre, BigDecimal precioBase) {}

    /** Recargo de un sabor. */
    public record Recargo(int id, String nombre, BigDecimal recargo) {}

    /** Precio de un topping. */
    public record PrecioTopping(int id, String nombre, BigDecimal precio) {}
}
