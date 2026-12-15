package com.helarte.escritorio.configuracion;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Donde esta la API de Helarte.
 *
 * <p>La URL base nunca va quemada en el codigo: cambiar de servidor no debe
 * obligar a recompilar el .jar. Se busca en este orden y gana la primera que
 * tenga un valor:
 *
 * <ol>
 *   <li>La propiedad del sistema {@code helarte.api.url}
 *       ({@code java -Dhelarte.api.url=http://... -jar helarte-escritorio.jar}).</li>
 *   <li>La variable de entorno {@code HELARTE_API_URL}.</li>
 *   <li>La clave {@code api.url} del archivo {@code helarte.properties}, buscado
 *       primero en la carpeta actual y luego junto al .jar.</li>
 *   <li>{@code http://localhost:8000}.</li>
 * </ol>
 *
 * @param urlBase la URL base, sin barra final
 * @param origen  de donde salio el valor, para mostrarlo en la ventana
 */
public record ConfiguracionApi(URI urlBase, String origen) {

    public static final String PROPIEDAD_SISTEMA = "helarte.api.url";
    public static final String VARIABLE_ENTORNO = "HELARTE_API_URL";
    public static final String NOMBRE_ARCHIVO = "helarte.properties";
    public static final String CLAVE_ARCHIVO = "api.url";
    public static final String URL_POR_DEFECTO = "http://localhost:8000";

    /** Resuelve la configuracion con el entorno real del proceso. */
    public static ConfiguracionApi desdeElEntorno() {
        return resolver(System.getenv(), System.getProperties(), archivosCandidatos());
    }

    /**
     * Resuelve la configuracion a partir de las fuentes recibidas.
     *
     * <p>Recibir las fuentes como parametros, en lugar de leer
     * {@code System.getenv()} aqui adentro, es lo que permite probar el orden
     * de prioridad sin tocar el entorno real.
     *
     * @throws IllegalArgumentException si la URL encontrada no es http o https
     */
    public static ConfiguracionApi resolver(
            Map<String, String> entorno, Properties propiedadesSistema, List<Path> archivos) {

        Optional<String> propiedad = conValor(propiedadesSistema.getProperty(PROPIEDAD_SISTEMA));
        if (propiedad.isPresent()) {
            return crear(propiedad.get(), "propiedad del sistema " + PROPIEDAD_SISTEMA);
        }

        Optional<String> variable = conValor(entorno.get(VARIABLE_ENTORNO));
        if (variable.isPresent()) {
            return crear(variable.get(), "variable de entorno " + VARIABLE_ENTORNO);
        }

        for (Path archivo : archivos) {
            Optional<String> valor = leerArchivo(archivo);
            if (valor.isPresent()) {
                return crear(valor.get(), "archivo " + archivo.toAbsolutePath());
            }
        }

        return crear(URL_POR_DEFECTO, "valor por defecto");
    }

    /** La URL completa de una ruta de la API, por ejemplo {@code /api/tarifas}. */
    public URI ruta(String ruta) {
        String conBarra = ruta.startsWith("/") ? ruta : "/" + ruta;
        return URI.create(urlBase.toString() + conBarra);
    }

    // --- Detalles -----------------------------------------------------------

    /** {@code helarte.properties} en la carpeta actual y en la carpeta del .jar. */
    static List<Path> archivosCandidatos() {
        List<Path> candidatos = new ArrayList<>();
        candidatos.add(Path.of(NOMBRE_ARCHIVO));
        carpetaDelJar().ifPresent(carpeta -> candidatos.add(carpeta.resolve(NOMBRE_ARCHIVO)));
        return candidatos;
    }

    private static Optional<Path> carpetaDelJar() {
        try {
            var fuente = ConfiguracionApi.class.getProtectionDomain().getCodeSource();
            if (fuente == null) {
                return Optional.empty();
            }
            Path ubicacion = Path.of(fuente.getLocation().toURI());
            return Optional.ofNullable(Files.isDirectory(ubicacion) ? ubicacion : ubicacion.getParent());
        } catch (URISyntaxException | SecurityException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static Optional<String> leerArchivo(Path archivo) {
        if (!Files.isRegularFile(archivo)) {
            return Optional.empty();
        }
        Properties propiedades = new Properties();
        try (Reader lector = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            propiedades.load(lector);
        } catch (IOException e) {
            throw new IllegalArgumentException(
                    "No se pudo leer el archivo de configuración " + archivo.toAbsolutePath(), e);
        }
        return conValor(propiedades.getProperty(CLAVE_ARCHIVO));
    }

    private static Optional<String> conValor(String valor) {
        return valor == null || valor.isBlank() ? Optional.empty() : Optional.of(valor.strip());
    }

    private static ConfiguracionApi crear(String valor, String origen) {
        String sinBarra = valor.replaceAll("/+$", "");
        URI uri;
        try {
            uri = new URI(sinBarra);
        } catch (URISyntaxException e) {
            throw urlInvalida(valor, origen);
        }
        String esquema = uri.getScheme();
        boolean esHttp = "http".equalsIgnoreCase(esquema) || "https".equalsIgnoreCase(esquema);
        if (!esHttp || uri.getHost() == null) {
            throw urlInvalida(valor, origen);
        }
        return new ConfiguracionApi(uri, origen);
    }

    private static IllegalArgumentException urlInvalida(String valor, String origen) {
        return new IllegalArgumentException(
                "La URL de la API '" + valor + "' (" + origen + ") no es válida: "
                        + "debe empezar por http:// o https://, por ejemplo " + URL_POR_DEFECTO);
    }
}
