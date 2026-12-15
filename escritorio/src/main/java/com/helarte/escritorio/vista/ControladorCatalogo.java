package com.helarte.escritorio.vista;

import java.util.function.Function;
import java.util.function.Supplier;

import com.helarte.escritorio.modelo.CategoriaSabor;
import com.helarte.escritorio.servicio.ErrorDeApi;
import com.helarte.escritorio.servicio.ServicioAdministracion;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

/**
 * Pantalla de catalogo: crear sabores y toppings nuevos.
 *
 * <p>Valida el formulario con {@link ValidacionCatalogo} y envia a la API, que
 * vuelve a validar y es la unica que sabe si el nombre ya existe. Al crear
 * algo avisa a quien escuche ({@link #alCrear}) para que las otras pestanas
 * se recarguen.
 */
public class ControladorCatalogo {

    private final ServicioAdministracion servicio;
    private Runnable alCrear = () -> {};

    @FXML private TextField nombreSabor;
    @FXML private ComboBox<CategoriaSabor> categoriaSabor;
    @FXML private TextField recargoSabor;
    @FXML private CheckBox disponibleSabor;
    @FXML private Button crearSabor;
    @FXML private TextField nombreTopping;
    @FXML private TextField precioTopping;
    @FXML private CheckBox disponibleTopping;
    @FXML private Button crearTopping;
    @FXML private Label aviso;

    public ControladorCatalogo(ServicioAdministracion servicio) {
        this.servicio = servicio;
    }

    /** Lo que se ejecuta despues de crear un sabor o un topping. */
    public void alCrear(Runnable accion) {
        this.alCrear = accion;
    }

    @FXML
    private void initialize() {
        categoriaSabor.getItems().setAll(CategoriaSabor.values());
        categoriaSabor.setConverter(new StringConverter<>() {
            @Override
            public String toString(CategoriaSabor categoria) {
                return categoria == null ? "" : categoria.etiqueta();
            }

            @Override
            public CategoriaSabor fromString(String texto) {
                return null;
            }
        });
        categoriaSabor.setValue(CategoriaSabor.ESTANDAR);
        Avisos.informar(aviso, "Lo que se crea aquí queda en la base y lo ven la web, el celular y las otras pestañas.");
    }

    @FXML
    private void crearSabor() {
        enviar(ValidacionCatalogo.sabor(nombreSabor.getText(), categoriaSabor.getValue(),
                        recargoSabor.getText(), disponibleSabor.isSelected()),
                crearSabor,
                nuevo -> () -> servicio.crearSabor(nuevo),
                creado -> {
                    nombreSabor.clear();
                    recargoSabor.clear();
                    disponibleSabor.setSelected(true);
                    categoriaSabor.setValue(CategoriaSabor.ESTANDAR);
                    return "Se creó el sabor " + creado.nombre() + " (id " + creado.id() + ")"
                            + (creado.disponible() ? ": ya está en la carta web." : ", agotado por ahora.");
                });
    }

    @FXML
    private void crearTopping() {
        enviar(ValidacionCatalogo.topping(nombreTopping.getText(), precioTopping.getText(),
                        disponibleTopping.isSelected()),
                crearTopping,
                nuevo -> () -> servicio.crearTopping(nuevo),
                creado -> {
                    nombreTopping.clear();
                    precioTopping.clear();
                    disponibleTopping.setSelected(true);
                    return "Se creó el topping " + creado.nombre() + " a " + Formato.pesos(creado.precio())
                            + " (id " + creado.id() + ").";
                });
    }

    /** Valida, llama a la API fuera del hilo de JavaFX y muestra el resultado. */
    private <N, C> void enviar(
            ValidacionCatalogo.Resultado<N> validacion,
            Button boton,
            Function<N, Supplier<C>> llamada,
            Function<C, String> mensajeDeExito) {
        if (validacion instanceof ValidacionCatalogo.Invalido<N> invalido) {
            Avisos.error(aviso, invalido.mensaje());
            return;
        }
        N nuevo = ((ValidacionCatalogo.Valido<N>) validacion).valor();
        boton.setDisable(true);
        Avisos.informar(aviso, "Guardando…");
        EnSegundoPlano.ejecutar(llamada.apply(nuevo), creado -> {
            boton.setDisable(false);
            Avisos.informar(aviso, mensajeDeExito.apply(creado));
            alCrear.run();
        }, (ErrorDeApi error) -> {
            boton.setDisable(false);
            Avisos.error(aviso, error.getMessage());
        });
    }
}
