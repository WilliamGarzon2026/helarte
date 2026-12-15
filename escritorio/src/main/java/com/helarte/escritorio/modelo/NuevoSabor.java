package com.helarte.escritorio.modelo;

import java.math.BigDecimal;

/** Cuerpo de {@code POST /api/sabores}: un sabor que todavia no tiene id. */
public record NuevoSabor(String nombre, CategoriaSabor categoria, BigDecimal recargo, boolean disponible) {}
