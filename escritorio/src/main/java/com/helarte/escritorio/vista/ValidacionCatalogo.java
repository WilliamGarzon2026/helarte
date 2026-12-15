package com.helarte.escritorio.vista;

import java.math.BigDecimal;
import java.util.Optional;

import com.helarte.escritorio.modelo.CategoriaSabor;
import com.helarte.escritorio.modelo.NuevoSabor;
import com.helarte.escritorio.modelo.NuevoTopping;

/**
 * Valida los formularios de sabor y topping nuevos antes de llamar a la API.
 * Sin JavaFX, para poder probarla.
 *
 * <p>La API vuelve a validar todo (y es la unica que sabe si un nombre ya
 * existe); esto solo ahorra un viaje en los errores obvios y los explica con
 * las palabras del formulario.
 */
public final class ValidacionCatalogo {

    /** Igual que la columna {@code nombre} de la base. */
    static final int LARGO_MAXIMO_NOMBRE = 80;

    /** El resultado de validar: el valor listo para enviar, o por que no. */
    public sealed interface Resultado<T> permits Valido, Invalido {}

    public record Valido<T>(T valor) implements Resultado<T> {}

    public record Invalido<T>(String mensaje) implements Resultado<T> {}

    private ValidacionCatalogo() {}

    /** Un recargo vacio vale cero, que es lo normal en los sabores estandar. */
    public static Resultado<NuevoSabor> sabor(
            String nombre, CategoriaSabor categoria, String recargo, boolean disponible) {
        Optional<String> problema = problemaDeNombre(nombre, "sabor");
        if (problema.isPresent()) {
            return new Invalido<>(problema.get());
        }
        if (categoria == null) {
            return new Invalido<>("Elige la categoría: Estándar o Premium.");
        }
        BigDecimal valor = BigDecimal.ZERO;
        if (recargo != null && !recargo.isBlank()) {
            Optional<BigDecimal> interpretado = Formato.interpretarPesos(recargo);
            if (interpretado.isEmpty()) {
                return new Invalido<>("El recargo debe ser un valor en pesos, por ejemplo 2.500.");
            }
            valor = interpretado.get();
        }
        return new Valido<>(new NuevoSabor(nombre.strip(), categoria, valor, disponible));
    }

    public static Resultado<NuevoTopping> topping(String nombre, String precio, boolean disponible) {
        Optional<String> problema = problemaDeNombre(nombre, "topping");
        if (problema.isPresent()) {
            return new Invalido<>(problema.get());
        }
        if (precio == null || precio.isBlank()) {
            return new Invalido<>("Escribe el precio del topping, por ejemplo 1.500.");
        }
        Optional<BigDecimal> valor = Formato.interpretarPesos(precio);
        if (valor.isEmpty()) {
            return new Invalido<>("El precio debe ser un valor en pesos, por ejemplo 1.500.");
        }
        return new Valido<>(new NuevoTopping(nombre.strip(), valor.get(), disponible));
    }

    private static Optional<String> problemaDeNombre(String nombre, String entidad) {
        if (nombre == null || nombre.isBlank()) {
            return Optional.of("Escribe el nombre del " + entidad + ".");
        }
        if (nombre.strip().length() > LARGO_MAXIMO_NOMBRE) {
            return Optional.of("El nombre puede tener hasta " + LARGO_MAXIMO_NOMBRE + " caracteres.");
        }
        return Optional.empty();
    }
}
