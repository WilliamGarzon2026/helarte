"""Esquemas Pydantic: la forma exacta del JSON que entra y sale de la API.

Estos modelos son el contrato que FastAPI publica en /docs y que consumen los
clientes de Java y Kotlin. Si cambia un campo aqui, cambia el contrato.
"""

from __future__ import annotations

from decimal import Decimal
from typing import Annotated

from pydantic import BaseModel, ConfigDict, Field, PlainSerializer

from app.dominio import CategoriaSabor


def _dinero_a_json(valor: Decimal) -> int | float:
    """Los pesos viajan como numero JSON: entero si no tienen decimales."""
    return int(valor) if valor == valor.to_integral_value() else float(valor)


Dinero = Annotated[
    Decimal,
    PlainSerializer(_dinero_a_json, return_type=int | float, when_used="json"),
]
"""Un valor en pesos. Internamente es Decimal; en el JSON es un numero."""


class _DesdeEntidad(BaseModel):
    """Permite construir el esquema directamente desde una entidad del dominio."""

    model_config = ConfigDict(from_attributes=True)


# --- Catalogo -------------------------------------------------------------


class PresentacionSalida(_DesdeEntidad):
    """Una presentacion del catalogo con sus reglas de precio."""

    id: int
    nombre: str
    precio_base: Dinero
    bolas_incluidas: int
    toppings_incluidos: int
    max_bolas: int


class SaborSalida(_DesdeEntidad):
    """Un sabor del catalogo."""

    id: int
    nombre: str
    categoria: CategoriaSabor
    recargo: Dinero
    disponible: bool


class ToppingSalida(_DesdeEntidad):
    """Un topping del catalogo."""

    id: int
    nombre: str
    precio: Dinero
    disponible: bool


# --- Cotizacion -----------------------------------------------------------


class HeladoEntrada(BaseModel):
    """Un helado descrito por identificadores.

    `sabores` lleva un id por bola: dos bolas de vainilla son `[1, 1]`. No se
    exige aqui que haya al menos uno: esa regla es del dominio, que responde
    con HeladoSinSabores.
    """

    presentacion_id: int
    sabores: list[int]
    toppings: list[int] = Field(default_factory=list)


class CotizacionSalida(BaseModel):
    """El precio calculado por el servidor."""

    precio: Dinero


class ErrorSalida(BaseModel):
    """Cuerpo de las respuestas de error de negocio."""

    detail: str = Field(description="Mensaje legible del error.")
    codigo: str = Field(description="Nombre del error de dominio, estable para los clientes.")
