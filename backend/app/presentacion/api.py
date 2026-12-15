"""Routers de la API REST.

Cada endpoint hace tres cosas y nada mas: valida el JSON con un esquema,
llama a un caso de uso y convierte el resultado en un esquema de salida. Las
reglas de negocio no viven aqui.
"""

from __future__ import annotations

from fastapi import APIRouter

from app.aplicacion.casos_de_uso import SolicitudHelado

from .dependencias import CatalogoDep, CotizacionDep
from .esquemas import (
    CotizacionSalida,
    ErrorSalida,
    HeladoEntrada,
    PresentacionSalida,
    SaborSalida,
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
