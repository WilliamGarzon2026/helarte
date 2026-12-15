package com.helarte.escritorio.vista;

import com.helarte.escritorio.configuracion.ConfiguracionApi;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

/** La ventana principal: cabecera, pestanas y a que API esta conectada. */
public class ControladorPrincipal {

    @FXML
    private Label conexion;

    /** Muestra la URL en uso y de donde salio, para depurar sin adivinar. */
    public void mostrarConexion(ConfiguracionApi configuracion) {
        conexion.setText("API: " + configuracion.urlBase() + "  ·  " + configuracion.origen());
    }
}
