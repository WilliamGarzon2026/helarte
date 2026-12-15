package com.helarte.escritorio.servicio;

/**
 * Algo salio mal al hablar con la API.
 *
 * <p>El mensaje es el {@code detail} que manda el servidor, listo para
 * mostrarselo al administrador. El codigo es el nombre del error de dominio
 * ({@code NoEncontrado}, {@code SaborNoDisponible}...) o uno de los propios del
 * cliente: {@code SinConexion}, {@code ErrorDeValidacion}, {@code RespuestaInvalida}.
 */
public class ErrorDeApi extends RuntimeException {

    /** Estado usado cuando ni siquiera hubo respuesta HTTP. */
    public static final int SIN_RESPUESTA = 0;

    private final int estado;
    private final String codigo;

    public ErrorDeApi(int estado, String codigo, String mensaje) {
        this(estado, codigo, mensaje, null);
    }

    public ErrorDeApi(int estado, String codigo, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.estado = estado;
        this.codigo = codigo;
    }

    /** El estado HTTP de la respuesta, o {@link #SIN_RESPUESTA} si no la hubo. */
    public int estado() {
        return estado;
    }

    /** Nombre estable del error, para decidir que hacer sin leer el mensaje. */
    public String codigo() {
        return codigo;
    }
}
