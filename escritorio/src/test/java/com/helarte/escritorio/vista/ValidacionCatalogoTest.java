package com.helarte.escritorio.vista;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.math.BigDecimal;

import com.helarte.escritorio.modelo.CategoriaSabor;
import com.helarte.escritorio.modelo.NuevoSabor;
import com.helarte.escritorio.modelo.NuevoTopping;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Lo que valida el formulario antes de llamar a la API. La API vuelve a
 * validar todo; esto solo evita un viaje para errores obvios y da mensajes en
 * los terminos del formulario.
 */
class ValidacionCatalogoTest {

    @SuppressWarnings("unchecked")
    private static <T> T valido(ValidacionCatalogo.Resultado<T> resultado) {
        ValidacionCatalogo.Valido<T> valido = assertInstanceOf(ValidacionCatalogo.Valido.class, resultado,
                () -> "Se esperaba valido y fue: " + resultado);
        return valido.valor();
    }

    private static String mensaje(ValidacionCatalogo.Resultado<?> resultado) {
        return assertInstanceOf(ValidacionCatalogo.Invalido.class, resultado).mensaje();
    }

    @Nested
    @DisplayName("Sabor")
    class Sabor {

        @Test
        @DisplayName("Un sabor premium con recargo escrito como en Colombia")
        void premium() {
            NuevoSabor sabor = valido(ValidacionCatalogo.sabor("  Mango biche ", CategoriaSabor.PREMIUM, "$ 1.800", true));

            assertEquals(new NuevoSabor("Mango biche", CategoriaSabor.PREMIUM, new BigDecimal("1800"), true), sabor);
        }

        @Test
        @DisplayName("Sin recargo escrito, el recargo es cero")
        void sinRecargo() {
            NuevoSabor sabor = valido(ValidacionCatalogo.sabor("Coco", CategoriaSabor.ESTANDAR, "  ", false));

            assertEquals(BigDecimal.ZERO, sabor.recargo());
            assertEquals(false, sabor.disponible());
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        @DisplayName("El nombre es obligatorio")
        void sinNombre(String nombre) {
            assertEquals("Escribe el nombre del sabor.",
                    mensaje(ValidacionCatalogo.sabor(nombre, CategoriaSabor.ESTANDAR, "", true)));
        }

        @Test
        @DisplayName("El nombre no puede pasar de 80 caracteres")
        void nombreLargo() {
            assertEquals("El nombre puede tener hasta 80 caracteres.",
                    mensaje(ValidacionCatalogo.sabor("x".repeat(81), CategoriaSabor.ESTANDAR, "", true)));
        }

        @Test
        @DisplayName("La categoria es obligatoria")
        void sinCategoria() {
            assertEquals("Elige la categoría: Estándar o Premium.",
                    mensaje(ValidacionCatalogo.sabor("Coco", null, "", true)));
        }

        @ParameterizedTest
        @ValueSource(strings = {"mil", "-500", "1,2,3"})
        @DisplayName("Un recargo que no es un valor en pesos se rechaza")
        void recargoInvalido(String recargo) {
            assertEquals("El recargo debe ser un valor en pesos, por ejemplo 2.500.",
                    mensaje(ValidacionCatalogo.sabor("Coco", CategoriaSabor.PREMIUM, recargo, true)));
        }
    }

    @Nested
    @DisplayName("Topping")
    class Topping {

        @Test
        @DisplayName("Un topping con precio con decimales")
        void valido_() {
            NuevoTopping topping = valido(ValidacionCatalogo.topping(" Coco rallado", "1.200,50", true));

            assertEquals(new NuevoTopping("Coco rallado", new BigDecimal("1200.50"), true), topping);
        }

        @Test
        @DisplayName("El precio es obligatorio")
        void sinPrecio() {
            assertEquals("Escribe el precio del topping, por ejemplo 1.500.",
                    mensaje(ValidacionCatalogo.topping("Coco rallado", "", true)));
        }

        @Test
        @DisplayName("Un precio que no es un valor en pesos se rechaza")
        void precioInvalido() {
            assertEquals("El precio debe ser un valor en pesos, por ejemplo 1.500.",
                    mensaje(ValidacionCatalogo.topping("Coco rallado", "gratis", true)));
        }

        @Test
        @DisplayName("El nombre es obligatorio")
        void sinNombre() {
            assertEquals("Escribe el nombre del topping.",
                    mensaje(ValidacionCatalogo.topping(" ", "1500", true)));
        }
    }
}
