package com.helarte.escritorio;

/**
 * Punto de entrada del .jar.
 *
 * <p>Existe porque JavaFX se niega a arrancar desde un jar "gordo" si la
 * clase principal hereda de {@code Application}: comprueba que los modulos de
 * JavaFX esten en el module path y falla con "JavaFX runtime components are
 * missing". Una clase principal que no hereda de Application evita ese chequeo.
 */
public final class Lanzador {

    private Lanzador() {}

    public static void main(String[] argumentos) {
        AplicacionEscritorio.main(argumentos);
    }
}
