package com.helarte.escritorio;

import java.io.IOException;
import java.net.URL;

import com.helarte.escritorio.configuracion.ConfiguracionApi;
import com.helarte.escritorio.servicio.ServicioAdministracion;
import com.helarte.escritorio.vista.ControladorPrincipal;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/**
 * La aplicacion JavaFX: lee la configuracion, crea el servicio y arma la
 * ventana. Es la raiz de composicion del escritorio, como app/main.py lo es
 * del backend: el unico lugar que conoce configuracion, servicio y vista.
 */
public class AplicacionEscritorio extends Application {

    public static void main(String[] argumentos) {
        launch(argumentos);
    }

    @Override
    public void start(Stage ventana) throws IOException {
        ConfiguracionApi configuracion;
        try {
            configuracion = ConfiguracionApi.desdeElEntorno();
        } catch (IllegalArgumentException e) {
            mostrarErrorFatal("La configuración de la URL de la API no es válida", e.getMessage());
            return;
        }
        ServicioAdministracion servicio = new ServicioAdministracion(configuracion);

        Parent raiz = cargarVista(servicio, configuracion);
        Scene escena = new Scene(raiz, 1100, 720);
        escena.getStylesheets().add(hojaDeEstilos());

        ventana.setTitle("Helarte · Administración");
        ventana.setMinWidth(860);
        ventana.setMinHeight(560);
        ventana.setScene(escena);
        ventana.show();
    }

    /**
     * Carga la ventana principal con sus tres pestanas.
     *
     * <p>Cada controlador recibe el servicio por constructor. Las pestanas se
     * cargan con fx:include y heredan esta misma fabrica de controladores.
     */
    public static Parent cargarVista(ServicioAdministracion servicio, ConfiguracionApi configuracion)
            throws IOException {
        FXMLLoader cargador = new FXMLLoader(recurso("/fxml/principal.fxml"));
        cargador.setControllerFactory(tipo -> crearControlador(tipo, servicio));
        Parent raiz = cargador.load();
        ControladorPrincipal principal = cargador.getController();
        principal.mostrarConexion(configuracion);
        return raiz;
    }

    /** La URL de la hoja de estilos, para agregarla a una escena. */
    public static String hojaDeEstilos() {
        return recurso("/css/escritorio.css").toExternalForm();
    }

    private static Object crearControlador(Class<?> tipo, ServicioAdministracion servicio) {
        try {
            try {
                return tipo.getConstructor(ServicioAdministracion.class).newInstance(servicio);
            } catch (NoSuchMethodException sinServicio) {
                return tipo.getConstructor().newInstance();
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("No se pudo crear el controlador " + tipo.getName(), e);
        }
    }

    private static URL recurso(String ruta) {
        URL url = AplicacionEscritorio.class.getResource(ruta);
        if (url == null) {
            throw new IllegalStateException("Falta el recurso " + ruta + " dentro del .jar");
        }
        return url;
    }

    private static void mostrarErrorFatal(String titulo, String detalle) {
        Alert alerta = new Alert(Alert.AlertType.ERROR, detalle);
        alerta.setTitle("Helarte");
        alerta.setHeaderText(titulo);
        alerta.showAndWait();
        Platform.exit();
    }
}
