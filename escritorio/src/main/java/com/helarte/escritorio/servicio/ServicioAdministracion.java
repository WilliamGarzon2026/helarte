package com.helarte.escritorio.servicio;

import java.net.URI;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.helarte.escritorio.configuracion.ConfiguracionApi;
import com.helarte.escritorio.modelo.CambioDeTarifas;
import com.helarte.escritorio.modelo.EstadoPedido;
import com.helarte.escritorio.modelo.NuevoSabor;
import com.helarte.escritorio.modelo.NuevoTopping;
import com.helarte.escritorio.modelo.Pedido;
import com.helarte.escritorio.modelo.Sabor;
import com.helarte.escritorio.modelo.Tarifas;
import com.helarte.escritorio.modelo.Topping;

/**
 * Las operaciones del administrador sobre la API de Helarte.
 *
 * <p>La vista JavaFX solo habla con esta clase: no sabe de HTTP, de rutas ni
 * de JSON. Cada metodo es una llamada bloqueante; la vista se encarga de
 * llamarlos fuera del hilo de la interfaz. Todos lanzan {@link ErrorDeApi} si
 * algo falla.
 */
public class ServicioAdministracion {

    private static final TypeReference<Tarifas> TARIFAS = new TypeReference<>() {};
    private static final TypeReference<Sabor> SABOR = new TypeReference<>() {};
    private static final TypeReference<Topping> TOPPING = new TypeReference<>() {};
    private static final TypeReference<List<Sabor>> SABORES = new TypeReference<>() {};
    private static final TypeReference<List<Pedido>> PEDIDOS = new TypeReference<>() {};

    private final ClienteApi api;

    public ServicioAdministracion(ConfiguracionApi configuracion) {
        this.api = new ClienteApi(configuracion);
    }

    /** A donde se esta conectando, para mostrarlo en pantalla. */
    public URI urlBase() {
        return api.urlBase();
    }

    // --- Tarifas ------------------------------------------------------------

    /** Las tarifas vigentes: bola adicional, bases, recargos y toppings. */
    public Tarifas consultarTarifas() {
        return api.get("/api/tarifas", TARIFAS);
    }

    /**
     * Envia solo lo que cambio y devuelve las tarifas que quedaron vigentes.
     * Rige desde la siguiente cotizacion; los pedidos ya hechos no cambian.
     */
    public Tarifas actualizarTarifas(CambioDeTarifas cambio) {
        return api.put("/api/tarifas", cambio, TARIFAS);
    }

    // --- Sabores ------------------------------------------------------------

    /** Todos los sabores, incluidos los agotados. */
    public List<Sabor> listarSabores() {
        return api.get("/api/sabores", SABORES);
    }

    /** Marca un sabor como agotado ({@code false}) o lo repone ({@code true}). */
    public Sabor cambiarDisponibilidad(int idSabor, boolean disponible) {
        return api.patch("/api/sabores/" + idSabor, Map.of("disponible", disponible), SABOR);
    }

    // --- Catalogo -----------------------------------------------------------

    /**
     * Agrega un sabor al catalogo y lo devuelve con su id. Si llega
     * disponible, entra a la carta web en cuanto el cliente recarga. Un nombre
     * repetido se rechaza con un ErrorDeApi 409 ({@code NombreDuplicado}).
     */
    public Sabor crearSabor(NuevoSabor sabor) {
        return api.post("/api/sabores", sabor, SABOR);
    }

    /** Agrega un topping al catalogo y lo devuelve con su id. */
    public Topping crearTopping(NuevoTopping topping) {
        return api.post("/api/toppings", topping, TOPPING);
    }

    // --- Pedidos ------------------------------------------------------------

    /** La cola completa de pedidos, en orden de llegada. */
    public List<Pedido> listarPedidos() {
        return api.get("/api/pedidos", PEDIDOS);
    }

    /** Solo los pedidos que estan en un estado. */
    public List<Pedido> listarPedidos(EstadoPedido estado) {
        return api.get("/api/pedidos?estado=" + estado.valor(), PEDIDOS);
    }
}
