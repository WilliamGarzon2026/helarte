package com.helarte.escritorio.vista;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.helarte.escritorio.modelo.EstadoPedido;
import com.helarte.escritorio.modelo.Pedido;
import com.helarte.escritorio.servicio.ErrorDeApi;
import com.helarte.escritorio.servicio.ServicioAdministracion;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;
import javafx.util.StringConverter;

/**
 * Cola de pedidos, de solo lectura: avanzar los estados es trabajo del
 * empleado desde el movil. Se refresca sola cada 15 segundos.
 */
public class ControladorPedidos {

    private static final Duration INTERVALO = Duration.seconds(15);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter HORA_EXACTA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ServicioAdministracion servicio;
    private final ObservableList<Pedido> filas = FXCollections.observableArrayList();
    private boolean consultando;

    @FXML private TableView<Pedido> tabla;
    @FXML private ComboBox<EstadoPedido> filtro;
    @FXML private Button actualizar;
    @FXML private Label aviso;

    public ControladorPedidos(ServicioAdministracion servicio) {
        this.servicio = servicio;
    }

    @FXML
    private void initialize() {
        List<EstadoPedido> opciones = new ArrayList<>();
        opciones.add(null); // "Todos los estados"
        opciones.addAll(List.of(EstadoPedido.values()));
        filtro.getItems().setAll(opciones);
        filtro.setConverter(new StringConverter<>() {
            @Override
            public String toString(EstadoPedido estado) {
                return estado == null ? "Todos los estados" : estado.etiqueta();
            }

            @Override
            public EstadoPedido fromString(String texto) {
                return null;
            }
        });
        filtro.getSelectionModel().selectFirst();
        filtro.valueProperty().addListener((obs, antes, ahora) -> cargar());

        configurarTabla();

        Timeline refresco = new Timeline(new KeyFrame(INTERVALO, e -> cargar()));
        refresco.setCycleCount(Timeline.INDEFINITE);
        refresco.play();

        cargar();
    }

    @FXML
    private void cargar() {
        if (consultando) {
            return;
        }
        consultando = true;
        actualizar.setDisable(true);
        EstadoPedido estado = filtro.getValue();
        Supplier<List<Pedido>> consulta = estado == null
                ? servicio::listarPedidos
                : () -> servicio.listarPedidos(estado);
        EnSegundoPlano.ejecutar(consulta, pedidos -> {
            filas.setAll(pedidos);
            terminar();
            String cuantos = pedidos.size() == 1 ? "1 pedido" : pedidos.size() + " pedidos";
            Avisos.informar(aviso, cuantos + ". Actualizado a las " + LocalTime.now().format(HORA_EXACTA)
                    + "; se refresca cada " + (int) INTERVALO.toSeconds() + " s.");
        }, this::fallo);
    }

    private void configurarTabla() {
        tabla.setItems(filas);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setPlaceholder(new Label("No hay pedidos en este estado."));

        TableColumn<Pedido, String> codigo = new TableColumn<>("Código");
        codigo.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().codigo()));
        codigo.setPrefWidth(90);
        codigo.setMaxWidth(110);

        TableColumn<Pedido, String> hora = new TableColumn<>("Hora");
        hora.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().creadoEn().format(HORA)));
        hora.setPrefWidth(70);
        hora.setMaxWidth(90);

        TableColumn<Pedido, EstadoPedido> estado = new TableColumn<>("Estado");
        estado.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().estado()));
        estado.setCellFactory(columna -> new CeldaDeEstado());
        estado.setPrefWidth(140);
        estado.setMaxWidth(170);

        TableColumn<Pedido, String> total = new TableColumn<>("Total");
        total.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formato.pesos(c.getValue().total())));
        total.setPrefWidth(100);
        total.setMaxWidth(130);
        total.getStyleClass().add("columna-numero");

        TableColumn<Pedido, String> helados = new TableColumn<>("Helados");
        helados.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().lineas().stream()
                .map(linea -> Formato.resumir(linea) + "  (" + Formato.pesos(linea.precio()) + ")")
                .collect(Collectors.joining("\n"))));

        helados.setCellFactory(columna -> new CeldaDeTextoLargo());

        tabla.getColumns().setAll(List.of(codigo, hora, estado, total, helados));
    }

    private void terminar() {
        consultando = false;
        actualizar.setDisable(false);
    }

    private void fallo(ErrorDeApi error) {
        terminar();
        Avisos.error(aviso, error.getMessage());
    }

    /** Un helado por linea; si una linea no cabe, el texto completo sale al pasar el mouse. */
    private static final class CeldaDeTextoLargo extends TableCell<Pedido, String> {
        private final Tooltip ayuda = new Tooltip();

        CeldaDeTextoLargo() {
            ayuda.setWrapText(true);
            ayuda.setMaxWidth(480);
        }

        @Override
        protected void updateItem(String texto, boolean vacia) {
            super.updateItem(texto, vacia);
            setText(vacia ? null : texto);
            ayuda.setText(texto);
            setTooltip(vacia || texto == null ? null : ayuda);
        }
    }

    /** El estado como una etiqueta de color. */
    private static final class CeldaDeEstado extends TableCell<Pedido, EstadoPedido> {
        private final Label etiqueta = new Label();

        @Override
        protected void updateItem(EstadoPedido estado, boolean vacia) {
            super.updateItem(estado, vacia);
            if (vacia || estado == null) {
                setGraphic(null);
                return;
            }
            etiqueta.setText(estado.etiqueta());
            etiqueta.getStyleClass().setAll("estado", "estado-" + estado.valor().replace('_', '-'));
            setGraphic(etiqueta);
        }
    }
}
