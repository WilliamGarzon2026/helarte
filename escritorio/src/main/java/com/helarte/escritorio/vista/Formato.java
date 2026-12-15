package com.helarte.escritorio.vista;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.helarte.escritorio.modelo.LineaPedido;
import com.helarte.escritorio.modelo.Referencia;

/**
 * Conversiones de texto para la vista. Sin JavaFX, para poder probarlas.
 *
 * <p>Los pesos se escriben como en Colombia: punto para los miles y coma para
 * los decimales ($6.500, $2.750,50), igual que en el sitio web.
 */
public final class Formato {

    private static final DecimalFormatSymbols SIMBOLOS = new DecimalFormatSymbols();

    static {
        SIMBOLOS.setGroupingSeparator('.');
        SIMBOLOS.setDecimalSeparator(',');
    }

    /** 1.234.567 o 1.234,5: puntos de miles en grupos de tres, coma decimal opcional. */
    private static final Pattern CON_PUNTOS_DE_MILES = Pattern.compile("\\d{1,3}(\\.\\d{3})*(,\\d+)?");
    /** 2750,5: sin miles, coma decimal. */
    private static final Pattern CON_COMA_DECIMAL = Pattern.compile("\\d+(,\\d+)?");
    /** 2750.5: sin miles, punto decimal (como se escribe en Java o en la API). */
    private static final Pattern CON_PUNTO_DECIMAL = Pattern.compile("\\d+(\\.\\d+)?");

    private Formato() {}

    /** 6000 -> "$6.000"; 2750.5 -> "$2.750,50". */
    public static String pesos(BigDecimal valor) {
        boolean entero = valor.stripTrailingZeros().scale() <= 0;
        DecimalFormat formato = new DecimalFormat(entero ? "#,##0" : "#,##0.00", SIMBOLOS);
        return "$" + formato.format(valor);
    }

    /**
     * Interpreta lo que el administrador escribio como precio.
     *
     * <p>Acepta "6500", "6.500", "$ 6.500", "2750,5" y "2750.5". Un punto
     * seguido de grupos de tres digitos se toma como separador de miles. Los
     * negativos y el texto que no es un numero devuelven vacio.
     */
    public static Optional<BigDecimal> interpretarPesos(String texto) {
        if (texto == null) {
            return Optional.empty();
        }
        String limpio = texto.strip().replaceFirst("^\\$", "").replaceAll("[\\s\\u00A0]", "");
        if (limpio.isEmpty()) {
            return Optional.empty();
        }
        String normalizado;
        if (CON_PUNTOS_DE_MILES.matcher(limpio).matches()) {
            normalizado = limpio.replace(".", "").replace(',', '.');
        } else if (CON_COMA_DECIMAL.matcher(limpio).matches()) {
            normalizado = limpio.replace(',', '.');
        } else if (CON_PUNTO_DECIMAL.matcher(limpio).matches()) {
            normalizado = limpio;
        } else {
            return Optional.empty();
        }
        return Optional.of(new BigDecimal(normalizado));
    }

    /** "Vaso doble: Vainilla ×2, Chocolate + Trozos de brownie". */
    public static String resumir(LineaPedido linea) {
        Map<String, Integer> bolas = new LinkedHashMap<>();
        for (Referencia sabor : linea.sabores()) {
            bolas.merge(sabor.nombre(), 1, Integer::sum);
        }
        String sabores = bolas.entrySet().stream()
                .map(e -> e.getValue() == 1 ? e.getKey() : e.getKey() + " ×" + e.getValue())
                .collect(Collectors.joining(", "));
        String toppings = linea.toppings().stream()
                .map(Referencia::nombre)
                .collect(Collectors.joining(", "));
        String resumen = linea.presentacion().nombre() + ": " + sabores;
        return toppings.isEmpty() ? resumen : resumen + " + " + toppings;
    }
}
