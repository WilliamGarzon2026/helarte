package com.helarte.escritorio.modelo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * El cuerpo de {@code PUT /api/tarifas}: solo lo que cambia.
 *
 * <p>Lo que no se agrega no viaja en el JSON, y la API lo deja como esta. En
 * particular, si no se llama a {@link #precioBolaAdicional} el campo no se
 * envia: asi una pantalla con datos viejos no pisa una tarifa que otro
 * administrador acaba de cambiar.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public final class CambioDeTarifas {

    /** Nuevo precio base de una presentacion. */
    public record NuevoPrecioBase(int id, BigDecimal precioBase) {}

    /** Nuevo recargo de un sabor. */
    public record NuevoRecargo(int id, BigDecimal recargo) {}

    /** Nuevo precio de un topping. */
    public record NuevoPrecioTopping(int id, BigDecimal precio) {}

    private BigDecimal precioBolaAdicional;
    private final List<NuevoPrecioBase> presentaciones = new ArrayList<>();
    private final List<NuevoRecargo> sabores = new ArrayList<>();
    private final List<NuevoPrecioTopping> toppings = new ArrayList<>();

    private CambioDeTarifas() {}

    /** Un cambio vacio, para ir agregandole lo que cambia. */
    public static CambioDeTarifas nuevo() {
        return new CambioDeTarifas();
    }

    public CambioDeTarifas precioBolaAdicional(BigDecimal precio) {
        this.precioBolaAdicional = precio;
        return this;
    }

    public CambioDeTarifas precioBase(int idPresentacion, BigDecimal precio) {
        presentaciones.add(new NuevoPrecioBase(idPresentacion, precio));
        return this;
    }

    public CambioDeTarifas recargo(int idSabor, BigDecimal recargo) {
        sabores.add(new NuevoRecargo(idSabor, recargo));
        return this;
    }

    public CambioDeTarifas precioTopping(int idTopping, BigDecimal precio) {
        toppings.add(new NuevoPrecioTopping(idTopping, precio));
        return this;
    }

    /** Verdadero si no hay nada que enviar. */
    public boolean estaVacio() {
        return precioBolaAdicional == null
                && presentaciones.isEmpty()
                && sabores.isEmpty()
                && toppings.isEmpty();
    }

    // Getters que lee Jackson para armar el JSON.

    public BigDecimal getPrecioBolaAdicional() {
        return precioBolaAdicional;
    }

    public List<NuevoPrecioBase> getPresentaciones() {
        return List.copyOf(presentaciones);
    }

    public List<NuevoRecargo> getSabores() {
        return List.copyOf(sabores);
    }

    public List<NuevoPrecioTopping> getToppings() {
        return List.copyOf(toppings);
    }
}
