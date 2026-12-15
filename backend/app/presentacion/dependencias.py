"""Dependencias de FastAPI: de donde sacan los routers sus casos de uso.

La presentacion no sabe que los repositorios son de SQLAlchemy. Le pide a la
aplicacion una funcion `abrir_repositorios` (un context manager) que se
configura en `app/main.py`, el unico modulo que conoce todas las capas.
"""

from __future__ import annotations

from collections.abc import Iterator
from typing import Annotated

from fastapi import Depends, Request

from app.aplicacion.casos_de_uso import (
    Repositorios,
    ServicioCatalogo,
    ServicioCotizacion,
    ServicioPedidos,
    ServicioTarifas,
)


def obtener_repositorios(request: Request) -> Iterator[Repositorios]:
    """Abre los repositorios para la peticion y los cierra al terminar."""
    with request.app.state.abrir_repositorios() as repositorios:
        yield repositorios


RepositoriosDep = Annotated[Repositorios, Depends(obtener_repositorios)]


def servicio_catalogo(repositorios: RepositoriosDep) -> ServicioCatalogo:
    """El caso de uso de consulta del catalogo."""
    return ServicioCatalogo(repositorios)


def servicio_cotizacion(repositorios: RepositoriosDep) -> ServicioCotizacion:
    """El caso de uso de cotizacion."""
    return ServicioCotizacion(repositorios)


def servicio_pedidos(repositorios: RepositoriosDep) -> ServicioPedidos:
    """El caso de uso de pedidos."""
    return ServicioPedidos(repositorios)


def servicio_tarifas(repositorios: RepositoriosDep) -> ServicioTarifas:
    """El caso de uso de administracion de tarifas."""
    return ServicioTarifas(repositorios)


CatalogoDep = Annotated[ServicioCatalogo, Depends(servicio_catalogo)]
CotizacionDep = Annotated[ServicioCotizacion, Depends(servicio_cotizacion)]
PedidosDep = Annotated[ServicioPedidos, Depends(servicio_pedidos)]
TarifasDep = Annotated[ServicioTarifas, Depends(servicio_tarifas)]
