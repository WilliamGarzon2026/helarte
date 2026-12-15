package com.helarte.escritorio.vista;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.helarte.escritorio.modelo.LineaPedido;
import com.helarte.escritorio.modelo.Referencia;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Conversion de pesos entre texto y numero, y resumen de lineas de pedido. */
class FormatoTest {

    @ParameterizedTest(name = "{0} se muestra como {1}")
    @CsvSource(delimiter = '|', value = {
        "6000      | $6.000",
        "0         | $0",
        "1234567   | $1.234.567",
        "2750.5    | $2.750,50",
        "3500.00   | $3.500",
    })
    void formatear(String valor, String esperado) {
        assertEquals(esperado, Formato.pesos(new BigDecimal(valor)));
    }

    @ParameterizedTest(name = "\"{0}\" se interpreta como {1}")
    @CsvSource(delimiter = '|', value = {
        "6500        | 6500",
        "6.500       | 6500",
        "$ 6.500     | 6500",
        "$6.500      | 6500",
        "1.234.567   | 1234567",
        "2750,5      | 2750.5",
        "2.750,50    | 2750.50",
        "2750.5      | 2750.5",
        "0           | 0",
    })
    void interpretar(String texto, String esperado) {
        assertEquals(Optional.of(new BigDecimal(esperado)), Formato.interpretarPesos(texto));
    }

    @ParameterizedTest(name = "\"{0}\" no es un precio valido")
    @ValueSource(strings = {"", "   ", "abc", "-100", "6.5.0,0", "12,34,56"})
    void rechazar(String texto) {
        assertEquals(Optional.empty(), Formato.interpretarPesos(texto));
    }

    @Test
    @DisplayName("Un helado se resume con sus bolas agrupadas y sus toppings")
    void resumirLinea() {
        LineaPedido linea = new LineaPedido(
                new Referencia(2, "Vaso doble"),
                List.of(new Referencia(1, "Vainilla"), new Referencia(2, "Chocolate"), new Referencia(1, "Vainilla")),
                List.of(new Referencia(2, "Trozos de brownie"), new Referencia(3, "Fresa en trozos")),
                new BigDecimal("18500"));

        assertEquals(
                "Vaso doble: Vainilla ×2, Chocolate + Trozos de brownie, Fresa en trozos",
                Formato.resumir(linea));
    }

    @Test
    @DisplayName("Un helado sin toppings no lleva el signo +")
    void resumirSinToppings() {
        LineaPedido linea = new LineaPedido(
                new Referencia(1, "Cono sencillo"),
                List.of(new Referencia(2, "Chocolate")),
                List.of(),
                new BigDecimal("6000"));

        assertEquals("Cono sencillo: Chocolate", Formato.resumir(linea));
    }
}
