# Escritorio — Consola del administrador

**Paso 6 de la ruta.** Aplicación JavaFX que consume la API REST del backend.
Es el entorno que hace realidad el requerimiento de "precios modificables":
el administrador cambia una tarifa aquí y la siguiente cotización del sitio
web ya la usa, sin recompilar ni reiniciar nada.

## Qué hace

| Pestaña | Qué permite | Endpoints |
| --- | --- | --- |
| Precios | Editar el precio de la bola adicional, el precio base de cada presentación, el recargo de cada sabor y el precio de cada topping. Solo se envía lo que cambió. | `GET /api/tarifas`, `PUT /api/tarifas` |
| Sabores | Marcar un sabor agotado o reponerlo. Un sabor agotado sale de la carta web. | `GET /api/sabores`, `PATCH /api/sabores/{id}` |
| Nuevo producto | Crear sabores (estándar o premium, con su recargo) y toppings (con su precio), disponibles o agotados desde el inicio. Valida el formulario antes de enviar; un nombre repetido lo rechaza la API con 409. Al crear, las pestañas Sabores y Precios se recargan solas (Precios no pisa ediciones sin guardar). | `POST /api/sabores`, `POST /api/toppings` |
| Pedidos | Ver la cola con su estado, filtrable por estado. Se refresca sola cada 15 s. Es de solo lectura: los estados los avanza el empleado desde el móvil. | `GET /api/pedidos?estado=` |

La consola nunca calcula el precio de un helado: eso solo lo hace el servidor.

## Ejecutar el `.jar`

El ejecutable ya compilado está en [`releases/helarte-escritorio.jar`](../releases/).
Necesita Java 17 o superior y el backend encendido.

```bash
java -jar releases/helarte-escritorio.jar
```

Corre en Windows, Linux y macOS Intel. En un Mac con Apple Silicon hay que
ejecutarlo con un JDK x64 (Rosetta): las librerías nativas de JavaFX para ARM
usan las mismas rutas que las de Intel y no pueden ir las dos en un solo jar.

## Configurar la URL de la API

La URL nunca está quemada en el código. Se busca en este orden y gana la
primera que tenga valor:

1. Propiedad del sistema: `java -Dhelarte.api.url=http://192.168.1.20:8000 -jar helarte-escritorio.jar`
2. Variable de entorno `HELARTE_API_URL`
3. Clave `api.url` del archivo `helarte.properties`, buscado primero en la
   carpeta desde donde se ejecuta y luego junto al `.jar`. Hay un ejemplo en
   [`releases/helarte.properties.ejemplo`](../releases/helarte.properties.ejemplo).
4. `http://localhost:8000`

La cabecera de la ventana muestra la URL en uso y de dónde salió.

## Compilar y probar

No hace falta tener Maven instalado: el proyecto trae Maven Wrapper, que
descarga la versión correcta y verifica su suma SHA-256.

```bash
cd escritorio
./mvnw test          # pruebas (Windows: mvnw.cmd test)
./mvnw package       # pruebas + jar en target/helarte-escritorio.jar
```

Para publicar una versión nueva, copia `target/helarte-escritorio.jar` a
`releases/` y commitéalo.

## Estructura

```
escritorio/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/helarte/escritorio/
    │   │   ├── Lanzador.java            # main del .jar
    │   │   ├── AplicacionEscritorio.java # arma configuración, servicio y vista
    │   │   ├── configuracion/  # URL de la API: propiedad, entorno o archivo
    │   │   ├── servicio/       # Cliente HTTP (HttpClient + Jackson). Único que sabe de HTTP
    │   │   ├── modelo/         # DTOs que reflejan el contrato OpenAPI
    │   │   └── vista/          # Controladores JavaFX. No hablan HTTP
    │   └── resources/
    │       ├── fxml/
    │       └── css/
    └── test/java/com/helarte/escritorio/
```

Las capas siguen la misma regla que el backend: la vista solo conoce el
servicio; el servicio es el único que sabe de HTTP y JSON.

## Pruebas

65 pruebas JUnit 5 sobre la capa de servicio, la configuración, el formato de
pesos y la validación de los formularios de producto nuevo.
Las respuestas HTTP se simulan con un servidor falso hecho con el `HttpServer`
del JDK: así se verifica el método, la ruta, la consulta y el JSON exacto
que se envía, no solo lo que se recibe. La interfaz gráfica no tiene pruebas
automáticas.

## Decisiones que conviene conocer

- **HTTP/1.1 explícito.** Por defecto `HttpClient` intenta pasar a HTTP/2 con
  `Upgrade: h2c`, y uvicorn responde 400 a los PUT y PATCH que lo piden. Hay
  una prueba de regresión.
- **Solo se envía lo que cambió.** Si nadie tocó la bola adicional, ese campo
  no viaja en el `PUT`, y una pantalla con datos viejos no pisa un cambio
  reciente de otro administrador.
- **Clase `Lanzador`.** JavaFX no arranca desde un jar "gordo" si la clase
  principal hereda de `Application`; `Lanzador` evita ese chequeo.

## Criterio para darlo por terminado

Cambiar el precio de un topping desde esta aplicación y ver el cambio reflejado
al recargar el sitio web, sin reiniciar nada. ✅
