package com.helarte.escritorio.vista;

import com.helarte.escritorio.configuracion.ConfiguracionApi;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

/** La ventana principal: cabecera, pestanas y a que API esta conectada. */
public class ControladorPrincipal {

    @FXML
    private Label conexion;

    // Controladores de las pestanas incluidas con fx:include (fx:id + "Controller").
    @FXML private ControladorPrecios pestanaPreciosController;
    @FXML private ControladorSabores pestanaSaboresController;
    @FXML private ControladorCatalogo pestanaCatalogoController;

    @FXML
    private void initialize() {
        // Un sabor o topping nuevo debe verse en las otras pestanas sin recargar a mano.
        pestanaCatalogoController.alCrear(() -> {
            pestanaSaboresController.recargar();
            pestanaPreciosController.recargarSiNoHayCambios();
        });
    }

    /** Muestra la URL en uso y de donde salio, para depurar sin adivinar. */
    public void mostrarConexion(ConfiguracionApi configuracion) {
        conexion.setText("API: " + configuracion.urlBase() + "  ·  " + configuracion.origen());
    }
}
