package com.helarte.escritorio.vista;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.helarte.escritorio.servicio.ErrorDeApi;

import javafx.application.Platform;

/**
 * Ejecuta llamadas a la API fuera del hilo de JavaFX.
 *
 * <p>Si una llamada HTTP corriera en el hilo de la interfaz, la ventana se
 * congelaria mientras espera al servidor. Aqui el trabajo corre en un hilo
 * aparte y el resultado (o el error) vuelve al hilo de JavaFX para pintarse.
 */
final class EnSegundoPlano {

    private static final ExecutorService HILOS = Executors.newCachedThreadPool(tarea -> {
        Thread hilo = new Thread(tarea, "helarte-api");
        hilo.setDaemon(true); // no impide cerrar la aplicacion
        return hilo;
    });

    private EnSegundoPlano() {}

    static <T> void ejecutar(Supplier<T> trabajo, Consumer<T> alTerminar, Consumer<ErrorDeApi> alFallar) {
        CompletableFuture.supplyAsync(trabajo, HILOS).whenComplete((resultado, falla) ->
                Platform.runLater(() -> {
                    if (falla == null) {
                        alTerminar.accept(resultado);
                    } else {
                        alFallar.accept(comoErrorDeApi(falla));
                    }
                }));
    }

    private static ErrorDeApi comoErrorDeApi(Throwable falla) {
        Throwable causa = falla instanceof CompletionException && falla.getCause() != null
                ? falla.getCause()
                : falla;
        if (causa instanceof ErrorDeApi error) {
            return error;
        }
        return new ErrorDeApi(ErrorDeApi.SIN_RESPUESTA, "ErrorInesperado",
                "Ocurrió un error inesperado: " + causa.getMessage(), causa);
    }
}
