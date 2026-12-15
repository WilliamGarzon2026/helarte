package com.helarte.escritorio.modelo;

import java.math.BigDecimal;

/** Un sabor del catalogo, como lo devuelve {@code GET /api/sabores}. */
public record Sabor(int id, String nombre, CategoriaSabor categoria, BigDecimal recargo, boolean disponible) {}
