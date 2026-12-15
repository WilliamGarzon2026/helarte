package com.helarte.escritorio.modelo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Un helado dentro de un pedido, con el precio que quedo congelado al pedirlo.
 * {@code sabores} lleva una entrada por bola.
 */
public record LineaPedido(
        Referencia presentacion, List<Referencia> sabores, List<Referencia> toppings, BigDecimal precio) {}
