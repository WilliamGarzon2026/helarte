package com.helarte.escritorio.servicio;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.helarte.escritorio.configuracion.ConfiguracionApi;
import com.helarte.escritorio.modelo.CambioDeTarifas;
import com.helarte.escritorio.modelo.CategoriaSabor;
import com.helarte.escritorio.modelo.EstadoPedido;
import com.helarte.escritorio.modelo.LineaPedido;
import com.helarte.escritorio.modelo.NuevoSabor;
import com.helarte.escritorio.modelo.NuevoTopping;
import com.helarte.escritorio.modelo.Pedido;
import com.helarte.escritorio.modelo.Referencia;
import com.helarte.escritorio.modelo.Sabor;
import com.helarte.escritorio.modelo.Tarifas;
import com.helarte.escritorio.modelo.Topping;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Pruebas de la capa de servicio contra respuestas HTTP simuladas.
 *
 * <p>Los JSON de las respuestas copian lo que devuelve la API real de FastAPI
 * (ver backend/tests/test_api_*.py), asi que si el contrato cambia y el
 * cliente no, estas pruebas son el lugar donde se nota.
 */
class ServicioAdministracionTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final String TARIFAS = """
            {
              "precio_bola_adicional": 3500,
              "presentaciones": [
                {"id": 1, "nombre": "Cono sencillo", "precio_base": 6000},
                {"id": 2, "nombre": "Vaso doble", "precio_base": 11000}
              ],
              "sabores": [
                {"id": 1, "nombre": "Vainilla", "recargo": 0},
                {"id": 3, "nombre": "Pistacho", "recargo": 2750.5}
              ],
              "toppings": [
                {"id": 1, "nombre": "Chispas de colores", "precio": 1500}
              ]
            }
            """;

    private static final String SABORES = """
            [
              {"id": 3, "nombre": "Pistacho", "categoria": "premium", "recargo": 2500, "disponible": true},
              {"id": 4, "nombre": "Maracuyá", "categoria": "estandar", "recargo": 0, "disponible": false}
            ]
            """;

    private static final String PEDIDOS = """
            [
              {
                "codigo": "H-0001",
                "estado": "en_preparacion",
                "creado_en": "2026-12-14T15:30:12.345678",
                "total": 28000,
                "campo_nuevo_que_el_cliente_no_conoce": true,
                "lineas": [
                  {
                    "presentacion": {"id": 2, "nombre": "Vaso doble"},
                    "sabores": [{"id": 1, "nombre": "Vainilla"}, {"id": 1, "nombre": "Vainilla"}],
                    "toppings": [{"id": 2, "nombre": "Trozos de brownie"}],
                    "precio": 18500
                  },
                  {
                    "presentacion": {"id": 1, "nombre": "Cono sencillo"},
                    "sabores": [{"id": 2, "nombre": "Chocolate"}],
                    "toppings": [],
                    "precio": 9500
                  }
                ]
              }
            ]
            """;

    private ServidorFalso servidor;
    private ServicioAdministracion servicio;

    @BeforeEach
    void iniciar() throws Exception {
        servidor = ServidorFalso.iniciar();
        servicio = new ServicioAdministracion(configuracionHacia(servidor));
    }

    @AfterEach
    void detener() {
        servidor.close();
    }

    private static ConfiguracionApi configuracionHacia(ServidorFalso servidor) {
        return ConfiguracionApi.resolver(
                Map.of(ConfiguracionApi.VARIABLE_ENTORNO, servidor.url().toString()),
                new Properties(),
                List.of());
    }

    private static JsonNode json(String texto) throws Exception {
        return JSON.readTree(texto);
    }

    @Nested
    @DisplayName("Tarifas")
    class Tarifas_ {

        @Test
        @DisplayName("Consultar hace GET /api/tarifas y mapea todo el JSON")
        void consultar() {
            servidor.responder("GET", "/api/tarifas", 200, TARIFAS);

            Tarifas tarifas = servicio.consultarTarifas();

            assertEquals("GET", servidor.ultima().metodo());
            assertEquals("/api/tarifas", servidor.ultima().ruta());
            assertAll(
                    () -> assertEquals(new BigDecimal("3500"), tarifas.precioBolaAdicional()),
                    () -> assertEquals(2, tarifas.presentaciones().size()),
                    () -> assertEquals("Vaso doble", tarifas.presentaciones().get(1).nombre()),
                    () -> assertEquals(new BigDecimal("11000"), tarifas.presentaciones().get(1).precioBase()),
                    () -> assertEquals(new BigDecimal("2750.5"), tarifas.sabores().get(1).recargo()),
                    () -> assertEquals(1, tarifas.toppings().get(0).id()),
                    () -> assertEquals(new BigDecimal("1500"), tarifas.toppings().get(0).precio()));
        }

        @Test
        @DisplayName("Actualizar solo un topping no envia el precio de la bola adicional")
        void actualizarSoloUnTopping() throws Exception {
            servidor.responder("PUT", "/api/tarifas", 200, TARIFAS);

            servicio.actualizarTarifas(
                    CambioDeTarifas.nuevo().precioTopping(1, new BigDecimal("1800")));

            assertEquals("PUT", servidor.ultima().metodo());
            assertEquals(
                    json("{\"toppings\": [{\"id\": 1, \"precio\": 1800}]}"),
                    json(servidor.ultima().cuerpo()));
        }

        @Test
        @DisplayName("Actualizar todo envia los cuatro campos en snake_case")
        void actualizarTodo() throws Exception {
            servidor.responder("PUT", "/api/tarifas", 200, TARIFAS);

            servicio.actualizarTarifas(CambioDeTarifas.nuevo()
                    .precioBolaAdicional(new BigDecimal("4000"))
                    .precioBase(1, new BigDecimal("6500"))
                    .recargo(3, new BigDecimal("3000.50"))
                    .precioTopping(2, new BigDecimal("3800")));

            assertEquals(
                    json("""
                            {
                              "precio_bola_adicional": 4000,
                              "presentaciones": [{"id": 1, "precio_base": 6500}],
                              "sabores": [{"id": 3, "recargo": 3000.50}],
                              "toppings": [{"id": 2, "precio": 3800}]
                            }
                            """),
                    json(servidor.ultima().cuerpo()));
        }

        @Test
        @DisplayName("Actualizar devuelve las tarifas que responde el servidor")
        void actualizarDevuelveLaRespuesta() {
            servidor.responder("PUT", "/api/tarifas", 200, TARIFAS);

            Tarifas tarifas = servicio.actualizarTarifas(
                    CambioDeTarifas.nuevo().precioBolaAdicional(new BigDecimal("3500")));

            assertEquals(new BigDecimal("3500"), tarifas.precioBolaAdicional());
        }

        @Test
        @DisplayName("Un cambio vacio no se considera un cambio")
        void cambioVacio() {
            assertTrue(CambioDeTarifas.nuevo().estaVacio());
            assertFalse(CambioDeTarifas.nuevo().recargo(1, BigDecimal.ONE).estaVacio());
        }
    }

    @Nested
    @DisplayName("Crear sabores y toppings")
    class Crear {

        @Test
        @DisplayName("Crear un sabor hace POST /api/sabores con el JSON del contrato")
        void crearSabor() throws Exception {
            servidor.responder("POST", "/api/sabores", 201, """
                    {"id": 5, "nombre": "Mango biche", "categoria": "premium", "recargo": 1800, "disponible": true}
                    """);

            Sabor creado = servicio.crearSabor(
                    new NuevoSabor("Mango biche", CategoriaSabor.PREMIUM, new BigDecimal("1800"), true));

            assertEquals("POST", servidor.ultima().metodo());
            assertEquals("/api/sabores", servidor.ultima().ruta());
            assertTrue(servidor.ultima().cabeceras().getFirst("Content-Type").startsWith("application/json"));
            assertEquals(
                    json("{\"nombre\": \"Mango biche\", \"categoria\": \"premium\", \"recargo\": 1800, \"disponible\": true}"),
                    json(servidor.ultima().cuerpo()));
            assertEquals(5, creado.id());
            assertEquals(CategoriaSabor.PREMIUM, creado.categoria());
        }

        @Test
        @DisplayName("Crear un topping hace POST /api/toppings y devuelve el topping con su id")
        void crearTopping() throws Exception {
            servidor.responder("POST", "/api/toppings", 201, """
                    {"id": 5, "nombre": "Coco rallado", "precio": 1200.5, "disponible": false}
                    """);

            Topping creado = servicio.crearTopping(new NuevoTopping("Coco rallado", new BigDecimal("1200.5"), false));

            assertEquals("/api/toppings", servidor.ultima().ruta());
            assertEquals(
                    json("{\"nombre\": \"Coco rallado\", \"precio\": 1200.5, \"disponible\": false}"),
                    json(servidor.ultima().cuerpo()));
            assertEquals(new Topping(5, "Coco rallado", new BigDecimal("1200.5"), false), creado);
        }

        @Test
        @DisplayName("Un nombre repetido llega como ErrorDeApi 409 con el mensaje de la API")
        void nombreRepetido() {
            servidor.responder("POST", "/api/sabores", 409, """
                    {"detail": "Ya existe un sabor llamado 'Vainilla'", "codigo": "NombreDuplicado"}
                    """);

            ErrorDeApi error = assertThrows(ErrorDeApi.class, () -> servicio.crearSabor(
                    new NuevoSabor("vainilla", CategoriaSabor.ESTANDAR, BigDecimal.ZERO, true)));

            assertEquals(409, error.estado());
            assertEquals("NombreDuplicado", error.codigo());
            assertEquals("Ya existe un sabor llamado 'Vainilla'", error.getMessage());
        }
    }

    @Nested
    @DisplayName("Sabores")
    class Sabores {

        @Test
        @DisplayName("Listar hace GET /api/sabores con todos, incluidos los agotados")
        void listar() {
            servidor.responder("GET", "/api/sabores", 200, SABORES);

            List<Sabor> sabores = servicio.listarSabores();

            assertNull(servidor.ultima().consulta());
            assertEquals(2, sabores.size());
            assertEquals(CategoriaSabor.PREMIUM, sabores.get(0).categoria());
            assertEquals(new BigDecimal("2500"), sabores.get(0).recargo());
            assertEquals("Maracuyá", sabores.get(1).nombre());
            assertFalse(sabores.get(1).disponible());
        }

        @Test
        @DisplayName("Marcar agotado hace PATCH /api/sabores/{id} con {disponible: false}")
        void marcarAgotado() throws Exception {
            servidor.responder("PATCH", "/api/sabores/3", 200, """
                    {"id": 3, "nombre": "Pistacho", "categoria": "premium", "recargo": 2500, "disponible": false}
                    """);

            Sabor sabor = servicio.cambiarDisponibilidad(3, false);

            assertEquals("PATCH", servidor.ultima().metodo());
            assertEquals(json("{\"disponible\": false}"), json(servidor.ultima().cuerpo()));
            assertFalse(sabor.disponible());
        }
    }

    @Nested
    @DisplayName("Pedidos")
    class Pedidos {

        @Test
        @DisplayName("Listar sin filtro hace GET /api/pedidos y mapea lineas, fecha y estado")
        void listarTodos() {
            servidor.responder("GET", "/api/pedidos", 200, PEDIDOS);

            List<Pedido> pedidos = servicio.listarPedidos();

            assertNull(servidor.ultima().consulta());
            Pedido pedido = pedidos.get(0);
            LineaPedido primera = pedido.lineas().get(0);
            assertAll(
                    () -> assertEquals("H-0001", pedido.codigo()),
                    () -> assertEquals(EstadoPedido.EN_PREPARACION, pedido.estado()),
                    () -> assertEquals(LocalDateTime.of(2026, 12, 14, 15, 30, 12, 345_678_000), pedido.creadoEn()),
                    () -> assertEquals(new BigDecimal("28000"), pedido.total()),
                    () -> assertEquals(new Referencia(2, "Vaso doble"), primera.presentacion()),
                    () -> assertEquals(2, primera.sabores().size()),
                    () -> assertEquals(new BigDecimal("18500"), primera.precio()),
                    () -> assertTrue(pedido.lineas().get(1).toppings().isEmpty()));
        }

        @Test
        @DisplayName("Listar por estado envia ?estado= con el valor del contrato")
        void listarPorEstado() {
            servidor.responder("GET", "/api/pedidos", 200, "[]");

            List<Pedido> pedidos = servicio.listarPedidos(EstadoPedido.EN_PREPARACION);

            assertEquals("estado=en_preparacion", servidor.ultima().consulta());
            assertTrue(pedidos.isEmpty());
        }

        @Test
        @DisplayName("Cada estado tiene una etiqueta legible en espanol")
        void etiquetas() {
            assertEquals("Recibido", EstadoPedido.RECIBIDO.etiqueta());
            assertEquals("En preparación", EstadoPedido.EN_PREPARACION.etiqueta());
            assertEquals("Listo", EstadoPedido.LISTO.etiqueta());
            assertEquals("Entregado", EstadoPedido.ENTREGADO.etiqueta());
        }
    }

    @Nested
    @DisplayName("Errores")
    class Errores {

        @Test
        @DisplayName("Un error de dominio llega con su estado, su codigo y su mensaje con tildes")
        void errorDeDominio() {
            servidor.responder("PATCH", "/api/sabores/99", 404, """
                    {"detail": "No existe sabor con identificador '99'", "codigo": "NoEncontrado"}
                    """);

            ErrorDeApi error = assertThrows(
                    ErrorDeApi.class, () -> servicio.cambiarDisponibilidad(99, false));

            assertEquals(404, error.estado());
            assertEquals("NoEncontrado", error.codigo());
            assertEquals("No existe sabor con identificador '99'", error.getMessage());
        }

        @Test
        @DisplayName("Las tildes de los mensajes llegan intactas")
        void tildes() {
            servidor.responder("GET", "/api/tarifas", 409, """
                    {"detail": "El sabor 'Maracuyá' no está disponible", "codigo": "SaborNoDisponible"}
                    """);

            ErrorDeApi error = assertThrows(ErrorDeApi.class, () -> servicio.consultarTarifas());

            assertEquals("El sabor 'Maracuyá' no está disponible", error.getMessage());
        }

        @Test
        @DisplayName("Un 422 de validacion se resume nombrando el campo")
        void errorDeValidacion() {
            servidor.responder("PUT", "/api/tarifas", 422, """
                    {"detail": [{"type": "greater_than_equal", "loc": ["body", "toppings", 0, "precio"],
                                 "msg": "Input should be greater than or equal to 0", "input": -1}]}
                    """);

            ErrorDeApi error = assertThrows(
                    ErrorDeApi.class,
                    () -> servicio.actualizarTarifas(
                            CambioDeTarifas.nuevo().precioTopping(1, new BigDecimal("-1"))));

            assertEquals(422, error.estado());
            assertEquals("ErrorDeValidacion", error.codigo());
            assertTrue(error.getMessage().contains("toppings.0.precio"), error.getMessage());
        }

        @Test
        @DisplayName("Una respuesta de error sin JSON no revienta el cliente")
        void errorSinJson() {
            servidor.responder("GET", "/api/sabores", 502, "<html>Bad Gateway</html>");

            ErrorDeApi error = assertThrows(ErrorDeApi.class, () -> servicio.listarSabores());

            assertEquals(502, error.estado());
            assertTrue(error.getMessage().contains("502"), error.getMessage());
        }

        @Test
        @DisplayName("Si la API esta apagada el error lo dice y nombra la URL")
        void sinConexion() {
            ConfiguracionApi configuracion = configuracionHacia(servidor);
            servidor.close();
            ServicioAdministracion sinServidor = new ServicioAdministracion(configuracion);

            ErrorDeApi error = assertThrows(ErrorDeApi.class, sinServidor::listarSabores);

            assertEquals(0, error.estado());
            assertEquals("SinConexion", error.codigo());
            assertTrue(error.getMessage().contains(configuracion.urlBase().toString()), error.getMessage());
        }
    }

    @Test
    @DisplayName("Las peticiones no intentan pasar a HTTP/2: uvicorn responde 400 a los PUT y PATCH que lo piden")
    void sinNegociacionHttp2() {
        // Regresion: el HttpClient de Java usa HTTP/2 por defecto y, sobre
        // http:// sin TLS, manda "Upgrade: h2c". Uvicorn no lo soporta y
        // rechaza con 400 las peticiones con cuerpo. Se detecto al probar la
        // consola contra el backend real.
        servidor.responder("PATCH", "/api/sabores/3", 200, """
                {"id": 3, "nombre": "Pistacho", "categoria": "premium", "recargo": 2500, "disponible": false}
                """);

        servicio.cambiarDisponibilidad(3, false);

        var cabeceras = servidor.ultima().cabeceras();
        assertNull(cabeceras.getFirst("Upgrade"), "No debe pedir Upgrade: " + cabeceras.getFirst("Upgrade"));
        assertNull(cabeceras.getFirst("HTTP2-Settings"));
    }

    @Test
    @DisplayName("Todas las peticiones piden JSON y las que llevan cuerpo lo declaran")
    void cabeceras() {
        servidor.responder("PUT", "/api/tarifas", 200, TARIFAS);

        servicio.actualizarTarifas(CambioDeTarifas.nuevo().precioBolaAdicional(BigDecimal.TEN));

        var cabeceras = servidor.ultima().cabeceras();
        assertEquals("application/json", cabeceras.getFirst("Accept"));
        assertTrue(cabeceras.getFirst("Content-Type").startsWith("application/json"));
    }
}
