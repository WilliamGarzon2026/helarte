package com.helarte.escritorio.vista;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

import com.helarte.escritorio.modelo.CambioDeTarifas;
import com.helarte.escritorio.modelo.Tarifas;
import com.helarte.escritorio.servicio.ErrorDeApi;
import com.helarte.escritorio.servicio.ServicioAdministracion;

import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.util.StringConverter;

/**
 * Pantalla de precios: bola adicional, bases, recargos y toppings.
 *
 * <p>El administrador edita las celdas y pulsa Guardar. Solo se envia lo que
 * cambio: si nadie toco la bola adicional, ese campo no viaja y la API no lo
 * toca. Esta pantalla nunca calcula el precio de un helado.
 */
public class ControladorPrecios {

    private final ServicioAdministracion servicio;

    @FXML private TextField bolaAdicional;
    @FXML private Label bolaAdicionalOriginal;
    @FXML private TableView<FilaPrecio> presentaciones;
    @FXML private TableView<FilaPrecio> sabores;
    @FXML private TableView<FilaPrecio> toppings;
    @FXML private Button guardar;
    @FXML private Button recargar;
    @FXML private Label aviso;

    private final ObservableList<FilaPrecio> filasPresentaciones = listaObservada();
    private final ObservableList<FilaPrecio> filasSabores = listaObservada();
    private final ObservableList<FilaPrecio> filasToppings = listaObservada();

    private BigDecimal precioBolaOriginal;
    private boolean ocupado;

    public ControladorPrecios(ServicioAdministracion servicio) {
        this.servicio = servicio;
    }

    /** Una lista que avisa tambien cuando una fila pasa a estar modificada. */
    private static ObservableList<FilaPrecio> listaObservada() {
        return FXCollections.observableArrayList(fila -> new Observable[] {fila.modificadaProperty()});
    }

    @FXML
    private void initialize() {
        configurarTabla(presentaciones, filasPresentaciones, "Precio base");
        configurarTabla(sabores, filasSabores, "Recargo");
        configurarTabla(toppings, filasToppings, "Precio");

        bolaAdicional.textProperty().addListener((obs, antes, ahora) -> actualizarEstadoBola());

        BooleanBinding hayCambios = Bindings.createBooleanBinding(
                () -> contarCambios() > 0,
                filasPresentaciones, filasSabores, filasToppings, bolaAdicional.textProperty());
        guardar.disableProperty().bind(hayCambios.not());

        cargar();
    }

    // --- Acciones -----------------------------------------------------------

    /**
     * Recarga las tarifas si no hay ediciones sin guardar. Si las hay, no las
     * pisa: avisa que hay productos nuevos para cuando se guarde o recargue.
     */
    public void recargarSiNoHayCambios() {
        if (contarCambios() > 0) {
            Avisos.informar(aviso, "Hay productos nuevos en el catálogo: aparecerán al guardar o al recargar.");
            return;
        }
        cargar();
    }

    @FXML
    private void cargar() {
        if (ocupado) {
            return;
        }
        ocupar(true, "Cargando tarifas…");
        EnSegundoPlano.ejecutar(servicio::consultarTarifas, tarifas -> {
            mostrar(tarifas);
            ocupar(false, null);
            Avisos.informar(aviso, "Tarifas vigentes. Doble clic sobre un precio para editarlo.");
        }, this::fallo);
    }

    @FXML
    private void guardar() {
        CambioDeTarifas cambio;
        try {
            cambio = armarCambio();
        } catch (IllegalArgumentException e) {
            Avisos.error(aviso, e.getMessage());
            return;
        }
        if (cambio.estaVacio()) {
            Avisos.informar(aviso, "No hay cambios para guardar.");
            return;
        }
        int cantidad = contarCambios();
        ocupar(true, "Guardando…");
        EnSegundoPlano.ejecutar(() -> servicio.actualizarTarifas(cambio), tarifas -> {
            mostrar(tarifas);
            ocupar(false, null);
            Avisos.informar(aviso, (cantidad == 1 ? "Se guardó 1 cambio" : "Se guardaron " + cantidad + " cambios")
                    + ". Rige desde la siguiente cotización; los pedidos ya hechos conservan su precio.");
        }, this::fallo);
    }

    // --- Detalles -----------------------------------------------------------

    private void mostrar(Tarifas tarifas) {
        precioBolaOriginal = tarifas.precioBolaAdicional();
        bolaAdicional.setText(Formato.pesos(precioBolaOriginal));
        filasPresentaciones.setAll(filas(tarifas.presentaciones(),
                p -> new FilaPrecio(p.id(), p.nombre(), p.precioBase())));
        filasSabores.setAll(filas(tarifas.sabores(),
                s -> new FilaPrecio(s.id(), s.nombre(), s.recargo())));
        filasToppings.setAll(filas(tarifas.toppings(),
                t -> new FilaPrecio(t.id(), t.nombre(), t.precio())));
    }

    private static <T> List<FilaPrecio> filas(List<T> elementos, Function<T, FilaPrecio> crear) {
        return elementos.stream().map(crear).toList();
    }

    /** Arma el cuerpo del PUT solo con lo que cambio. */
    private CambioDeTarifas armarCambio() {
        CambioDeTarifas cambio = CambioDeTarifas.nuevo();
        BigDecimal bola = Formato.interpretarPesos(bolaAdicional.getText()).orElseThrow(() ->
                new IllegalArgumentException(
                        "El precio de la bola adicional no es un valor válido. Escribe, por ejemplo, 3.500"));
        if (precioBolaOriginal == null || bola.compareTo(precioBolaOriginal) != 0) {
            cambio.precioBolaAdicional(bola);
        }
        filasPresentaciones.stream().filter(FilaPrecio::estaModificada)
                .forEach(f -> cambio.precioBase(f.id(), f.valor()));
        filasSabores.stream().filter(FilaPrecio::estaModificada)
                .forEach(f -> cambio.recargo(f.id(), f.valor()));
        filasToppings.stream().filter(FilaPrecio::estaModificada)
                .forEach(f -> cambio.precioTopping(f.id(), f.valor()));
        return cambio;
    }

    private boolean bolaModificada() {
        return precioBolaOriginal != null
                && Formato.interpretarPesos(bolaAdicional.getText())
                        .map(v -> v.compareTo(precioBolaOriginal) != 0)
                        .orElse(true);
    }

    private int contarCambios() {
        long filas = filasPresentaciones.stream().filter(FilaPrecio::estaModificada).count()
                + filasSabores.stream().filter(FilaPrecio::estaModificada).count()
                + filasToppings.stream().filter(FilaPrecio::estaModificada).count();
        return (int) filas + (bolaModificada() ? 1 : 0);
    }

    private void actualizarEstadoBola() {
        boolean modificada = bolaModificada();
        bolaAdicional.pseudoClassStateChanged(Estilos.MODIFICADO, modificada);
        bolaAdicionalOriginal.setText(modificada ? "antes " + Formato.pesos(precioBolaOriginal) : "");
    }

    private void configurarTabla(TableView<FilaPrecio> tabla, ObservableList<FilaPrecio> filas, String titulo) {
        tabla.setItems(filas);
        tabla.setEditable(true);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setPlaceholder(new Label("Sin datos."));

        TableColumn<FilaPrecio, String> nombre = new TableColumn<>("Nombre");
        nombre.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().nombre()));
        nombre.setEditable(false);

        TableColumn<FilaPrecio, BigDecimal> valor = new TableColumn<>(titulo);
        valor.setCellValueFactory(c -> c.getValue().valorProperty());
        valor.setCellFactory(columna -> celdaDePesos());
        valor.setOnEditCommit(evento -> {
            if (evento.getNewValue() == null) {
                Avisos.error(aviso, "Ese valor no es un precio válido. Escribe, por ejemplo, 6.500");
                tabla.refresh();
                return;
            }
            evento.getRowValue().valorProperty().set(evento.getNewValue());
            Avisos.informar(aviso, "Hay cambios sin guardar.");
        });
        valor.setPrefWidth(130);
        valor.setMaxWidth(170);
        valor.getStyleClass().add("columna-numero");

        tabla.getColumns().setAll(List.of(nombre, valor));
        tabla.setRowFactory(t -> new FilaResaltada());
    }

    /** Resalta la fila mientras tenga un cambio sin guardar. */
    private static final class FilaResaltada extends TableRow<FilaPrecio> {
        private final ChangeListener<Boolean> alCambiar =
                (obs, antes, modificada) -> pseudoClassStateChanged(Estilos.MODIFICADO, modificada);
        private FilaPrecio observada;

        @Override
        protected void updateItem(FilaPrecio fila, boolean vacia) {
            super.updateItem(fila, vacia);
            if (observada != null) {
                observada.modificadaProperty().removeListener(alCambiar);
            }
            observada = vacia ? null : fila;
            if (observada != null) {
                observada.modificadaProperty().addListener(alCambiar);
            }
            pseudoClassStateChanged(Estilos.MODIFICADO, observada != null && observada.estaModificada());
        }
    }

    private static TableCell<FilaPrecio, BigDecimal> celdaDePesos() {
        return new TextFieldTableCell<>(new StringConverter<>() {
            @Override
            public String toString(BigDecimal valor) {
                return valor == null ? "" : Formato.pesos(valor);
            }

            @Override
            public BigDecimal fromString(String texto) {
                return Formato.interpretarPesos(texto).orElse(null);
            }
        });
    }

    private void ocupar(boolean ocupado, String mensaje) {
        this.ocupado = ocupado;
        recargar.setDisable(ocupado);
        presentaciones.setDisable(ocupado);
        sabores.setDisable(ocupado);
        toppings.setDisable(ocupado);
        bolaAdicional.setDisable(ocupado);
        if (mensaje != null) {
            Avisos.informar(aviso, mensaje);
        }
    }

    private void fallo(ErrorDeApi error) {
        ocupar(false, null);
        Avisos.error(aviso, error.getMessage());
    }
}
