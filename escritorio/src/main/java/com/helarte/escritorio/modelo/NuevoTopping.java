package com.helarte.escritorio.modelo;

import java.math.BigDecimal;

/** Cuerpo de {@code POST /api/toppings}: un topping que todavia no tiene id. */
public record NuevoTopping(String nombre, BigDecimal precio, boolean disponible) {}
