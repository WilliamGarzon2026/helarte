package com.helarte.escritorio.servicio;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Un servidor HTTP de mentira para las pruebas.
 *
 * <p>Responde lo que cada prueba le programe y guarda las peticiones que
 * recibe, para verificar metodo, ruta, consulta, cabeceras y cuerpo. Usa el
 * HttpServer que trae el JDK: no hace falta ninguna libreria de mocks, y el
 * cliente se ejercita con HTTP real.
 */
final class ServidorFalso implements AutoCloseable {

    /** Una peticion tal como llego al servidor. */
    record Peticion(String metodo, String ruta, String consulta, Headers cabeceras, String cuerpo) {}

    private record Respuesta(int estado, String cuerpo) {}

    private final HttpServer servidor;
    private final Map<String, Respuesta> respuestas = new ConcurrentHashMap<>();
    private final List<Peticion> recibidas = new CopyOnWriteArrayList<>();

    private ServidorFalso(HttpServer servidor) {
        this.servidor = servidor;
        servidor.createContext("/", this::atender);
        servidor.start();
    }

    /** Arranca en un puerto libre de localhost. */
    static ServidorFalso iniciar() throws IOException {
        return new ServidorFalso(HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0));
    }

    /** La URL base del servidor, como la configuraria el usuario. */
    URI url() {
        return URI.create("http://127.0.0.1:" + servidor.getAddress().getPort());
    }

    /** Programa la respuesta para un metodo y una ruta (sin la consulta). */
    void responder(String metodo, String ruta, int estado, String json) {
        respuestas.put(metodo + " " + ruta, new Respuesta(estado, json));
    }

    /** La ultima peticion recibida. */
    Peticion ultima() {
        if (recibidas.isEmpty()) {
            throw new AssertionError("El servidor falso no recibio ninguna peticion");
        }
        return recibidas.get(recibidas.size() - 1);
    }

    int cantidadDePeticiones() {
        return recibidas.size();
    }

    private void atender(HttpExchange intercambio) throws IOException {
        String cuerpo;
        try (InputStream entrada = intercambio.getRequestBody()) {
            cuerpo = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
        URI uri = intercambio.getRequestURI();
        recibidas.add(new Peticion(
                intercambio.getRequestMethod(),
                uri.getPath(),
                uri.getRawQuery(),
                intercambio.getRequestHeaders(),
                cuerpo));

        Respuesta respuesta = respuestas.getOrDefault(
                intercambio.getRequestMethod() + " " + uri.getPath(),
                new Respuesta(404, "{\"detail\":\"Not Found\"}"));

        byte[] bytes = respuesta.cuerpo().getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "application/json");
        intercambio.sendResponseHeaders(respuesta.estado(), bytes.length == 0 ? -1 : bytes.length);
        try (OutputStream salida = intercambio.getResponseBody()) {
            salida.write(bytes);
        }
    }

    @Override
    public void close() {
        servidor.stop(0);
    }
}
