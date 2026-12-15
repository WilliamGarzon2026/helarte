package com.helarte.escritorio.configuracion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La URL base de la API nunca va quemada en el codigo: sale de una propiedad
 * del sistema, de una variable de entorno o de un archivo, en ese orden, y
 * solo si no hay ninguna se usa http://localhost:8000.
 */
class ConfiguracionApiTest {

    @TempDir
    Path carpeta;

    private static final Map<String, String> SIN_ENTORNO = Map.of();
    private static final Properties SIN_PROPIEDADES = new Properties();

    private Path archivo(String nombre, String contenido) throws IOException {
        Path ruta = carpeta.resolve(nombre);
        Files.writeString(ruta, contenido, StandardCharsets.UTF_8);
        return ruta;
    }

    private static Properties propiedad(String valor) {
        Properties propiedades = new Properties();
        propiedades.setProperty(ConfiguracionApi.PROPIEDAD_SISTEMA, valor);
        return propiedades;
    }

    @Test
    @DisplayName("Sin ninguna configuracion se usa http://localhost:8000")
    void porDefecto() {
        ConfiguracionApi configuracion =
                ConfiguracionApi.resolver(SIN_ENTORNO, SIN_PROPIEDADES, List.of());

        assertEquals(URI.create("http://localhost:8000"), configuracion.urlBase());
        assertEquals("valor por defecto", configuracion.origen());
    }

    @Test
    @DisplayName("Se lee api.url del archivo helarte.properties")
    void desdeArchivo() throws IOException {
        Path ruta = archivo("helarte.properties", "api.url=http://192.168.1.20:8000\n");

        ConfiguracionApi configuracion =
                ConfiguracionApi.resolver(SIN_ENTORNO, SIN_PROPIEDADES, List.of(ruta));

        assertEquals(URI.create("http://192.168.1.20:8000"), configuracion.urlBase());
        assertTrue(configuracion.origen().contains(ruta.toString()), configuracion.origen());
    }

    @Test
    @DisplayName("Se usa el primer archivo que exista y se saltan los que no")
    void primerArchivoExistente() throws IOException {
        Path inexistente = carpeta.resolve("no-existe.properties");
        Path segundo = archivo("segundo.properties", "api.url=http://segundo:8000");
        Path tercero = archivo("tercero.properties", "api.url=http://tercero:8000");

        ConfiguracionApi configuracion = ConfiguracionApi.resolver(
                SIN_ENTORNO, SIN_PROPIEDADES, List.of(inexistente, segundo, tercero));

        assertEquals(URI.create("http://segundo:8000"), configuracion.urlBase());
    }

    @Test
    @DisplayName("Un archivo sin la clave api.url no cuenta")
    void archivoSinClave() throws IOException {
        Path ruta = archivo("helarte.properties", "# solo comentarios\notra.clave=1\n");

        ConfiguracionApi configuracion =
                ConfiguracionApi.resolver(SIN_ENTORNO, SIN_PROPIEDADES, List.of(ruta));

        assertEquals(URI.create("http://localhost:8000"), configuracion.urlBase());
    }

    @Test
    @DisplayName("La variable de entorno gana sobre el archivo")
    void entornoSobreArchivo() throws IOException {
        Path ruta = archivo("helarte.properties", "api.url=http://archivo:8000");

        ConfiguracionApi configuracion = ConfiguracionApi.resolver(
                Map.of(ConfiguracionApi.VARIABLE_ENTORNO, "http://entorno:9000"),
                SIN_PROPIEDADES,
                List.of(ruta));

        assertEquals(URI.create("http://entorno:9000"), configuracion.urlBase());
        assertEquals("variable de entorno HELARTE_API_URL", configuracion.origen());
    }

    @Test
    @DisplayName("La propiedad -Dhelarte.api.url gana sobre todo lo demas")
    void propiedadSobreEntorno() throws IOException {
        Path ruta = archivo("helarte.properties", "api.url=http://archivo:8000");

        ConfiguracionApi configuracion = ConfiguracionApi.resolver(
                Map.of(ConfiguracionApi.VARIABLE_ENTORNO, "http://entorno:9000"),
                propiedad("https://propiedad.example"),
                List.of(ruta));

        assertEquals(URI.create("https://propiedad.example"), configuracion.urlBase());
        assertEquals("propiedad del sistema helarte.api.url", configuracion.origen());
    }

    @Test
    @DisplayName("Los valores en blanco se ignoran y se pasa a la siguiente fuente")
    void blancosIgnorados() {
        ConfiguracionApi configuracion = ConfiguracionApi.resolver(
                Map.of(ConfiguracionApi.VARIABLE_ENTORNO, "   "), propiedad(""), List.of());

        assertEquals(URI.create("http://localhost:8000"), configuracion.urlBase());
    }

    @Test
    @DisplayName("Se quitan espacios y la barra final de la URL")
    void normalizaLaUrl() {
        ConfiguracionApi configuracion = ConfiguracionApi.resolver(
                Map.of(ConfiguracionApi.VARIABLE_ENTORNO, "  http://servidor:8000/  "),
                SIN_PROPIEDADES,
                List.of());

        assertEquals(URI.create("http://servidor:8000"), configuracion.urlBase());
    }

    @Test
    @DisplayName("Una URL sin http o https se rechaza nombrando de donde salio")
    void urlInvalida() {
        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> ConfiguracionApi.resolver(
                        Map.of(ConfiguracionApi.VARIABLE_ENTORNO, "localhost:8000"),
                        SIN_PROPIEDADES,
                        List.of()));

        assertTrue(error.getMessage().contains("HELARTE_API_URL"), error.getMessage());
        assertTrue(error.getMessage().contains("localhost:8000"), error.getMessage());
    }

    @Test
    @DisplayName("La configuracion arma las rutas de la API sobre la URL base")
    void armaRutas() {
        ConfiguracionApi configuracion = ConfiguracionApi.resolver(
                Map.of(ConfiguracionApi.VARIABLE_ENTORNO, "http://servidor:8000/"),
                SIN_PROPIEDADES,
                List.of());

        assertEquals(
                URI.create("http://servidor:8000/api/tarifas"),
                configuracion.ruta("/api/tarifas"));
    }
}
