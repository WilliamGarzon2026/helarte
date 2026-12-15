package com.helarte.escritorio.modelo;

import com.fasterxml.jackson.annotation.JsonValue;

/** Estados del pedido, en el orden en que avanzan. */
public enum EstadoPedido {
    RECIBIDO("recibido", "Recibido"),
    EN_PREPARACION("en_preparacion", "En preparación"),
    LISTO("listo", "Listo"),
    ENTREGADO("entregado", "Entregado");

    private final String valor;
    private final String etiqueta;

    EstadoPedido(String valor, String etiqueta) {
        this.valor = valor;
        this.etiqueta = etiqueta;
    }

    /** El valor que usa la API en el JSON y en {@code ?estado=}. */
    @JsonValue
    public String valor() {
        return valor;
    }

    /** El nombre para mostrar en pantalla. */
    public String etiqueta() {
        return etiqueta;
    }
}
