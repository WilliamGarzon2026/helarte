package com.helarte.escritorio.modelo;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Categoria de un sabor. Los premium llevan recargo. */
public enum CategoriaSabor {
    @JsonProperty("estandar") ESTANDAR("Estándar"),
    @JsonProperty("premium") PREMIUM("Premium");

    private final String etiqueta;

    CategoriaSabor(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** El nombre para mostrar en pantalla. */
    public String etiqueta() {
        return etiqueta;
    }
}
