"""Routers de la API REST.

Cada endpoint hace tres cosas y nada mas: valida el JSON con un esquema,
llama a un caso de uso y convierte el resultado en un esquema de salida. Las
reglas de negocio no viven aqui.
"""

from __future__ import annotations

from fastapi import APIRouter, status

from app.aplicacion.casos_de_uso import CambioDeTarifas, SolicitudHelado
from app.dominio import EstadoPedido

from .dependencias import CatalogoDep, CotizacionDep, PedidosDep, TarifasDep
from .esquemas import (
    CambioDeEstadoEntrada,
    CotizacionSalida,
    DisponibilidadEntrada,
    ErrorSalida,
    HeladoEntrada,
    PedidoEntrada,
    PedidoSalida,
    PresentacionSalida,
    SaborEntrada,
    SaborSalida,
    TarifasEntrada,
    TarifasSalida,
    ToppingEntrada,
    ToppingSalida,
)

router = APIRouter(prefix="/api")

ERRORES_DE_HELADO = {
    404: {"model": ErrorSalida, "description": "Presentacion, sabor o topping inexistente"},
    409: {"model": ErrorSalida, "description": "Sabor o topping agotado"},
    422: {"description": "Helado sin sabores, con demasiadas bolas o JSON invalido"},
}


def solicitud_desde(entrada: HeladoEntrada) -> SolicitudHelado:
    """Traduce el JSON de un helado al objeto que entienden los casos de uso."""
    return SolicitudHelado(
        presentacion_id=entrada.presentacion_id,
        sabor_ids=list(entrada.sabores),
        topping_ids=list(entrada.toppings),
    )


# --- Catalogo -------------------------------------------------------------


@router.get(
    "/presentaciones",
    response_model=list[PresentacionSalida],
    tags=["catalogo"],
    summary="Listar presentaciones",
)
def listar_presentaciones(catalogo: CatalogoDep):
    """Conos, vasos y barquillos, con lo que incluye cada uno."""
    return catalogo.presentaciones()


@router.get(
    "/sabores",
    response_model=list[SaborSalida],
    tags=["catalogo"],
    summary="Listar sabores",
)
def listar_sabores(catalogo: CatalogoDep, solo_disponibles: bool = False):
    """Todos los sabores. Con `solo_disponibles=true`, solo los que no estan agotados."""
    return catalogo.sabores(solo_disponibles)


@router.get(
    "/toppings",
    response_model=list[ToppingSalida],
    tags=["catalogo"],
    summary="Listar toppings",
)
def listar_toppings(catalogo: CatalogoDep, solo_disponibles: bool = False):
    """Todos los toppings. Con `solo_disponibles=true`, solo los que no estan agotados."""
    return catalogo.toppings(solo_disponibles)


# --- Cotizacion -----------------------------------------------------------


@router.post(
    "/cotizar",
    response_model=CotizacionSalida,
    responses=ERRORES_DE_HELADO,
    tags=["cotizacion"],
    summary="Cotizar un helado",
)
def cotizar(entrada: HeladoEntrada, cotizacion: CotizacionDep):
    """Calcula el precio de un helado con las tarifas vigentes. No guarda nada."""
    return CotizacionSalida(precio=cotizacion.cotizar(solicitud_desde(entrada)))


# --- Pedidos --------------------------------------------------------------


@router.post(
    "/pedidos",
    response_model=PedidoSalida,
    status_code=status.HTTP_201_CREATED,
    responses=ERRORES_DE_HELADO,
    tags=["pedidos"],
    summary="Registrar un pedido",
)
def crear_pedido(entrada: PedidoEntrada, pedidos: PedidosDep):
    """Cotiza cada helado con las tarifas vigentes y guarda el pedido en `recibido`.

    Los precios se congelan aqui: si despues cambia una tarifa, este pedido
    conserva lo que costo. Si un helado es invalido no se guarda ninguno.
    """
    pedido = pedidos.crear([solicitud_desde(linea) for linea in entrada.lineas])
    return PedidoSalida.desde(pedido)


@router.get(
    "/pedidos",
    response_model=list[PedidoSalida],
    tags=["pedidos"],
    summary="Cola de pedidos",
)
def listar_pedidos(pedidos: PedidosDep, estado: EstadoPedido | None = None):
    """Los pedidos en orden de llegada. Con `estado`, solo los que esten en el."""
    return [PedidoSalida.desde(pedido) for pedido in pedidos.listar(estado)]


@router.patch(
    "/pedidos/{codigo}",
    response_model=PedidoSalida,
    responses={
        404: {"model": ErrorSalida, "description": "No existe un pedido con ese codigo"},
        409: {"model": ErrorSalida, "description": "Retroceso, o pedido ya entregado"},
    },
    tags=["pedidos"],
    summary="Avanzar el estado de un pedido",
)
def avanzar_pedido(
    codigo: str, pedidos: PedidosDep, cambio: CambioDeEstadoEntrada | None = None
):
    """Sin cuerpo (o con `estado` nulo) pasa al siguiente estado.

    Con `estado` puede saltar hacia adelante, por ejemplo de `recibido` a
    `listo`. Nunca hacia atras.
    """
    destino = cambio.estado if cambio else None
    return PedidoSalida.desde(pedidos.avanzar(codigo, destino))


# --- Administracion -------------------------------------------------------


@router.patch(
    "/sabores/{id}",
    response_model=SaborSalida,
    responses={404: {"model": ErrorSalida, "description": "No existe un sabor con ese id"}},
    tags=["administracion"],
    summary="Marcar un sabor agotado o disponible",
)
def cambiar_disponibilidad_sabor(id: int, entrada: DisponibilidadEntrada, catalogo: CatalogoDep):
    """Lo usa el empleado desde el movil. Un sabor agotado sale de la carta web
    (`GET /api/sabores?solo_disponibles=true`) y no se puede cotizar ni pedir."""
    return catalogo.cambiar_disponibilidad_sabor(id, entrada.disponible)


@router.post(
    "/sabores",
    response_model=SaborSalida,
    status_code=status.HTTP_201_CREATED,
    responses={409: {"model": ErrorSalida, "description": "Ya existe un sabor con ese nombre"}},
    tags=["administracion"],
    summary="Crear un sabor",
)
def crear_sabor(entrada: SaborEntrada, catalogo: CatalogoDep):
    """Lo usa el administrador desde el escritorio. Si llega disponible, entra
    de inmediato a la carta web. El nombre no puede repetirse (sin distinguir
    mayusculas)."""
    return catalogo.crear_sabor(entrada.nombre, entrada.categoria, entrada.recargo, entrada.disponible)


@router.post(
    "/toppings",
    response_model=ToppingSalida,
    status_code=status.HTTP_201_CREATED,
    responses={409: {"model": ErrorSalida, "description": "Ya existe un topping con ese nombre"}},
    tags=["administracion"],
    summary="Crear un topping",
)
def crear_topping(entrada: ToppingEntrada, catalogo: CatalogoDep):
    """Lo usa el administrador desde el escritorio. El nombre no puede repetirse."""
    return catalogo.crear_topping(entrada.nombre, entrada.precio, entrada.disponible)


@router.get(
    "/tarifas",
    response_model=TarifasSalida,
    tags=["administracion"],
    summary="Consultar tarifas",
)
def consultar_tarifas(tarifas: TarifasDep):
    """Todo lo que interviene en un precio: bola adicional, bases, recargos y toppings."""
    return tarifas.consultar()


@router.put(
    "/tarifas",
    response_model=TarifasSalida,
    responses={404: {"model": ErrorSalida, "description": "Algun id no existe; no se cambio nada"}},
    tags=["administracion"],
    summary="Actualizar tarifas",
)
def actualizar_tarifas(entrada: TarifasEntrada, tarifas: TarifasDep):
    """Lo usa el administrador desde el escritorio. Todos los campos son
    opcionales: solo cambia lo que viene en el cuerpo. El cambio rige desde la
    siguiente cotizacion; los pedidos ya registrados conservan su precio."""
    cambio = CambioDeTarifas(
        precio_bola_adicional=entrada.precio_bola_adicional,
        precios_base={p.id: p.precio_base for p in entrada.presentaciones},
        recargos={s.id: s.recargo for s in entrada.sabores},
        precios_toppings={t.id: t.precio for t in entrada.toppings},
    )
    return tarifas.actualizar(cambio)
