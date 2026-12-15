package com.helarte.escritorio.vista;

import java.util.List;

import com.helarte.escritorio.modelo.Sabor;
import com.helarte.escritorio.servicio.ErrorDeApi;
import com.helarte.escritorio.servicio.ServicioAdministracion;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;

/**
 * Pantalla de disponibilidad: marcar sabores agotados o reponerlos.
 *
 * <p>Un sabor agotado sale de la carta web en cuanto el cliente recarga, y la
 * API rechaza cotizarlo o pedirlo.
 */
public class ControladorSabores {

    private final ServicioAdministracion servicio;
    private final ObservableList<Sabor> filas = FXCollections.observableArrayList();

    @FXML private TableView<Sabor> tabla;
    @FXML private Button recargar;
    @FXML private Label aviso;

    public ControladorSabores(ServicioAdministracion servicio) {
        this.servicio = servicio;
    }

    @FXML
    private void initialize() {
        tabla.setItems(filas);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setPlaceholder(new Label("No hay sabores cargados."));

        TableColumn<Sabor, String> nombre = new TableColumn<>("Sabor");
        nombre.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().nombre()));

        TableColumn<Sabor, String> categoria = new TableColumn<>("Categoría");
        categoria.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().categoria().etiqueta()));
        categoria.setPrefWidth(120);
        categoria.setMaxWidth(150);

        TableColumn<Sabor, String> recargo = new TableColumn<>("Recargo");
        recargo.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formato.pesos(c.getValue().recargo())));
        recargo.setPrefWidth(110);
        recargo.setMaxWidth(140);
        recargo.getStyleClass().add("columna-numero");

        TableColumn<Sabor, String> estado = new TableColumn<>("Estado");
        estado.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(c.getValue().disponible() ? "Disponible" : "Agotado"));
        estado.setPrefWidth(120);
        estado.setMaxWidth(150);

        TableColumn<Sabor, Sabor> accion = new TableColumn<>("");
        accion.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        accion.setCellFactory(columna -> new CeldaDeAccion());
        accion.setPrefWidth(170);
        accion.setMaxWidth(200);
        accion.setSortable(false);

        tabla.getColumns().setAll(List.of(nombre, categoria, recargo, estado, accion));
        tabla.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(Sabor sabor, boolean vacia) {
                super.updateItem(sabor, vacia);
                pseudoClassStateChanged(Estilos.AGOTADO, !vacia && sabor != null && !sabor.disponible());
            }
        });

        cargar();
    }

    /** Vuelve a pedir los sabores, p. ej. despues de crear uno en otra pestana. */
    public void recargar() {
        cargar();
    }

    @FXML
    private void cargar() {
        recargar.setDisable(true);
        Avisos.informar(aviso, "Cargando sabores…");
        EnSegundoPlano.ejecutar(servicio::listarSabores, sabores -> {
            filas.setAll(sabores);
            recargar.setDisable(false);
            long agotados = sabores.stream().filter(s -> !s.disponible()).count();
            Avisos.informar(aviso, sabores.size() + " sabores, " + agotados
                    + (agotados == 1 ? " agotado." : " agotados."));
        }, this::fallo);
    }

    private void cambiar(Sabor sabor, Button boton) {
        boolean disponible = !sabor.disponible();
        boton.setDisable(true);
        EnSegundoPlano.ejecutar(() -> servicio.cambiarDisponibilidad(sabor.id(), disponible), actualizado -> {
            int posicion = filas.indexOf(sabor);
            if (posicion >= 0) {
                filas.set(posicion, actualizado);
            }
            Avisos.informar(aviso, actualizado.disponible()
                    ? actualizado.nombre() + " vuelve a la carta."
                    : actualizado.nombre() + " quedó agotado: ya no aparece en la carta web.");
        }, error -> {
            boton.setDisable(false);
            fallo(error);
        });
    }

    private void fallo(ErrorDeApi error) {
        recargar.setDisable(false);
        Avisos.error(aviso, error.getMessage());
    }

    /** El boton de cada fila: "Marcar agotado" o "Reponer". */
    private final class CeldaDeAccion extends TableCell<Sabor, Sabor> {
        private final Button boton = new Button();

        CeldaDeAccion() {
            boton.setMaxWidth(Double.MAX_VALUE);
            boton.setOnAction(e -> {
                if (getItem() != null) {
                    cambiar(getItem(), boton);
                }
            });
        }

        @Override
        protected void updateItem(Sabor sabor, boolean vacia) {
            super.updateItem(sabor, vacia);
            if (vacia || sabor == null) {
                setGraphic(null);
                return;
            }
            boton.setDisable(false);
            boton.setText(sabor.disponible() ? "Marcar agotado" : "Reponer");
            boton.getStyleClass().setAll("button", sabor.disponible() ? "boton-agotar" : "boton-reponer");
            setGraphic(boton);
        }
    }
}
