package com.helarte.escritorio.modelo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Un pedido con sus lineas, como lo devuelve {@code GET /api/pedidos}. */
public record Pedido(
        String codigo, EstadoPedido estado, LocalDateTime creadoEn, BigDecimal total, List<LineaPedido> lineas) {}
