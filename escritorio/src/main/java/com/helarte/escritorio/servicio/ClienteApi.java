package com.helarte.escritorio.servicio;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.helarte.escritorio.configuracion.ConfiguracionApi;

/**
 * Cliente HTTP generico de la API de Helarte: envia y recibe JSON.
 *
 * <p>Es la unica clase que conoce {@link HttpClient} y Jackson. Traduce los
 * nombres snake_case del contrato a camelCase de Java, y convierte cualquier
 * fallo (respuesta de error, servidor apagado, JSON raro) en {@link ErrorDeApi}.
 */
final class ClienteApi {

    private static final Duration ESPERA_CONEXION = Duration.ofSeconds(5);
    private static final Duration ESPERA_RESPUESTA = Duration.ofSeconds(15);
    private static final String JSON = "application/json";

    private final ConfiguracionApi configuracion;
    private final HttpClient http;
    private final ObjectMapper mapeador;

    ClienteApi(ConfiguracionApi configuracion) {
        this.configuracion = configuracion;
        this.http = HttpClient.newBuilder()
                // HTTP/1.1 explicito: por defecto el cliente intenta pasar a
                // HTTP/2 con "Upgrade: h2c", y uvicorn responde 400 a los PUT y
                // PATCH que lo piden.
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(ESPERA_CONEXION)
                .build();
        this.mapeador = crearMapeador();
    }

    /** El ObjectMapper configurado para el contrato de la API. */
    static ObjectMapper crearMapeador() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                // Un campo nuevo en la API no debe romper a un cliente viejo.
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .configure(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS, true)
                .configure(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN, true);
    }

    <T> T get(String ruta, TypeReference<T> tipo) {
        return enviar(peticion(ruta).GET().build(), tipo);
    }

    <T> T post(String ruta, Object cuerpo, TypeReference<T> tipo) {
        return enviar(peticion(ruta).POST(cuerpoJson(cuerpo)).header("Content-Type", JSON).build(), tipo);
    }

    <T> T put(String ruta, Object cuerpo, TypeReference<T> tipo) {
        return enviar(peticion(ruta).PUT(cuerpoJson(cuerpo)).header("Content-Type", JSON).build(), tipo);
    }

    <T> T patch(String ruta, Object cuerpo, TypeReference<T> tipo) {
        return enviar(
                peticion(ruta).method("PATCH", cuerpoJson(cuerpo)).header("Content-Type", JSON).build(),
                tipo);
    }

    // --- Detalles -----------------------------------------------------------

    private HttpRequest.Builder peticion(String ruta) {
        return HttpRequest.newBuilder(configuracion.ruta(ruta))
                .timeout(ESPERA_RESPUESTA)
                .header("Accept", JSON);
    }

    private HttpRequest.BodyPublisher cuerpoJson(Object cuerpo) {
        try {
            return HttpRequest.BodyPublishers.ofString(
                    mapeador.writeValueAsString(cuerpo), StandardCharsets.UTF_8);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("No se pudo convertir la petición a JSON", e);
        }
    }

    private <T> T enviar(HttpRequest peticion, TypeReference<T> tipo) {
        HttpResponse<String> respuesta = intercambiar(peticion);
        if (respuesta.statusCode() / 100 != 2) {
            throw errorDesde(respuesta);
        }
        try {
            return mapeador.readValue(respuesta.body(), tipo);
        } catch (JsonProcessingException e) {
            throw new ErrorDeApi(
                    respuesta.statusCode(),
                    "RespuestaInvalida",
                    "La API respondió algo que este programa no entiende en " + peticion.uri().getPath(),
                    e);
        }
    }

    private HttpResponse<String> intercambiar(HttpRequest peticion) {
        try {
            return http.send(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new ErrorDeApi(
                    ErrorDeApi.SIN_RESPUESTA,
                    "SinRespuesta",
                    "La API en " + configuracion.urlBase() + " no respondió a tiempo.",
                    e);
        } catch (IOException e) {
            throw new ErrorDeApi(
                    ErrorDeApi.SIN_RESPUESTA,
                    "SinConexion",
                    "No se pudo conectar con la API en " + configuracion.urlBase()
                            + ". Revisa que el servidor esté encendido y que la URL sea la correcta.",
                    e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ErrorDeApi(ErrorDeApi.SIN_RESPUESTA, "Interrumpido", "La operación se canceló.", e);
        }
    }

    /**
     * Convierte una respuesta de error en ErrorDeApi.
     *
     * <p>Los errores de dominio traen {@code {"detail": "...", "codigo": "..."}};
     * los de validacion de FastAPI traen {@code detail} como lista de problemas.
     */
    private ErrorDeApi errorDesde(HttpResponse<String> respuesta) {
        int estado = respuesta.statusCode();
        JsonNode cuerpo;
        try {
            cuerpo = mapeador.readTree(respuesta.body());
        } catch (JsonProcessingException e) {
            cuerpo = null;
        }
        JsonNode detalle = cuerpo == null ? null : cuerpo.get("detail");

        if (detalle != null && detalle.isTextual()) {
            String codigo = cuerpo.path("codigo").asText("Http" + estado);
            return new ErrorDeApi(estado, codigo, detalle.asText());
        }
        if (detalle != null && detalle.isArray()) {
            List<String> problemas = new ArrayList<>();
            for (JsonNode problema : detalle) {
                problemas.add(campo(problema.path("loc")) + ": " + problema.path("msg").asText());
            }
            return new ErrorDeApi(estado, "ErrorDeValidacion",
                    "La API rechazó los datos. " + String.join("; ", problemas));
        }
        return new ErrorDeApi(estado, "Http" + estado,
                "La API respondió con un error " + estado + ".");
    }

    /** ["body", "toppings", 0, "precio"] -> "toppings.0.precio". */
    private static String campo(JsonNode ubicacion) {
        List<String> partes = new ArrayList<>();
        for (JsonNode parte : ubicacion) {
            partes.add(parte.asText());
        }
        if (!partes.isEmpty() && partes.get(0).equals("body")) {
            partes.remove(0);
        }
        return partes.isEmpty() ? "(petición)" : String.join(".", partes);
    }

    URI urlBase() {
        return configuracion.urlBase();
    }
}
