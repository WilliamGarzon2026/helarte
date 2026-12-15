package com.helarte.escritorio.vista;

import javafx.scene.control.Label;

/** Muestra mensajes de estado en la barra inferior de cada pestana. */
final class Avisos {

    private Avisos() {}

    static void informar(Label etiqueta, String mensaje) {
        etiqueta.getStyleClass().removeAll("aviso-error");
        etiqueta.setText(mensaje);
    }

    static void error(Label etiqueta, String mensaje) {
        if (!etiqueta.getStyleClass().contains("aviso-error")) {
            etiqueta.getStyleClass().add("aviso-error");
        }
        etiqueta.setText(mensaje);
    }
}
