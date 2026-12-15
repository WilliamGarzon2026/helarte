package com.helarte.escritorio.modelo;

import java.math.BigDecimal;

/** Un topping del catalogo, como lo devuelve {@code POST /api/toppings}. */
public record Topping(int id, String nombre, BigDecimal precio, boolean disponible) {}
