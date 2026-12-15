package com.helarte.escritorio.vista;

import java.math.BigDecimal;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;

/**
 * Una fila editable de la pantalla de precios: recuerda el valor original
 * para saber si el administrador la modifico y enviar solo lo que cambio.
 */
public final class FilaPrecio {

    private final int id;
    private final String nombre;
    private final ObjectProperty<BigDecimal> valor;
    private final BooleanBinding modificada;

    FilaPrecio(int id, String nombre, BigDecimal original) {
        this.id = id;
        this.nombre = nombre;
        this.valor = new SimpleObjectProperty<>(original);
        this.modificada = Bindings.createBooleanBinding(
                () -> valor.get() != null && valor.get().compareTo(original) != 0, valor);
    }

    public int id() {
        return id;
    }

    public String nombre() {
        return nombre;
    }

    public BigDecimal valor() {
        return valor.get();
    }

    public ObjectProperty<BigDecimal> valorProperty() {
        return valor;
    }

    public boolean estaModificada() {
        return modificada.get();
    }

    public BooleanBinding modificadaProperty() {
        return modificada;
    }
}
