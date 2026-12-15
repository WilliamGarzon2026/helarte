"""Esquemas Pydantic: la forma exacta del JSON que entra y sale de la API.

Estos modelos son el contrato que FastAPI publica en /docs y que consumen los
clientes de Java y Kotlin. Si cambia un campo aqui, cambia el contrato.
"""

from __future__ import annotations

from datetime import datetime
from decimal import Decimal
from typing import Annotated

from pydantic import BaseModel, ConfigDict, Field, PlainSerializer, StringConstraints

from app.dominio import CategoriaSabor, EstadoPedido, LineaPedido, Pedido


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


# --- Pedidos --------------------------------------------------------------


class PedidoEntrada(BaseModel):
    """Un pedido nuevo: uno o mas helados. El precio NO se envia; lo pone el servidor."""

    lineas: list[HeladoEntrada] = Field(min_length=1)


class CambioDeEstadoEntrada(BaseModel):
    """A que estado mover el pedido. Si se omite, pasa al siguiente."""

    estado: EstadoPedido | None = None


class ReferenciaSalida(_DesdeEntidad):
    """Un elemento del catalogo nombrado dentro de un pedido."""

    id: int
    nombre: str


class LineaSalida(BaseModel):
    """Un helado del pedido con el precio que quedo congelado al pedirlo."""

    presentacion: ReferenciaSalida
    sabores: list[ReferenciaSalida] = Field(description="Una entrada por bola.")
    toppings: list[ReferenciaSalida]
    precio: Dinero

    @classmethod
    def desde(cls, linea: LineaPedido) -> "LineaSalida":
        """Construye la salida a partir de una linea del dominio."""
        helado = linea.helado
        return cls(
            presentacion=ReferenciaSalida.model_validate(helado.presentacion),
            sabores=[ReferenciaSalida.model_validate(s) for s in helado.sabores],
            toppings=[ReferenciaSalida.model_validate(t) for t in helado.toppings],
            precio=linea.precio,
        )


class PedidoSalida(BaseModel):
    """Un pedido completo, como lo ven el sitio web y la cola del movil."""

    codigo: str
    estado: EstadoPedido
    creado_en: datetime
    total: Dinero
    lineas: list[LineaSalida]

    @classmethod
    def desde(cls, pedido: Pedido) -> "PedidoSalida":
        """Construye la salida a partir de un pedido del dominio."""
        return cls(
            codigo=pedido.codigo,
            estado=pedido.estado,
            creado_en=pedido.creado_en,
            total=pedido.total,
            lineas=[LineaSalida.desde(linea) for linea in pedido.lineas],
        )


# --- Administracion -------------------------------------------------------

PrecioNoNegativo = Annotated[Decimal, Field(ge=0)]
"""Un valor en pesos que llega desde un cliente: nunca negativo."""


class DisponibilidadEntrada(BaseModel):
    """Marca un sabor como agotado (`false`) o lo repone (`true`)."""

    disponible: bool


NombreDeCatalogo = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=80)]
"""Nombre de un sabor o topping: sin espacios sobrantes, ni vacio ni mas largo que la columna."""


class SaborEntrada(BaseModel):
    """Un sabor nuevo. El recargo es cero si no se indica, como en los estandar."""

    nombre: NombreDeCatalogo
    categoria: CategoriaSabor
    recargo: PrecioNoNegativo = Decimal("0")
    disponible: bool = True


class ToppingEntrada(BaseModel):
    """Un topping nuevo."""

    nombre: NombreDeCatalogo
    precio: PrecioNoNegativo
    disponible: bool = True


class PrecioBaseEntrada(BaseModel):
    """Nuevo precio base de una presentacion."""

    id: int
    precio_base: PrecioNoNegativo


class RecargoEntrada(BaseModel):
    """Nuevo recargo de un sabor."""

    id: int
    recargo: PrecioNoNegativo


class PrecioToppingEntrada(BaseModel):
    """Nuevo precio de un topping."""

    id: int
    precio: PrecioNoNegativo


class TarifasEntrada(BaseModel):
    """Tarifas a modificar. Todo es opcional: lo que no viene no se toca.

    Asi un cliente con datos desactualizados que solo cambia un topping no
    pisa sin querer la bola adicional ni los demas precios.
    """

    precio_bola_adicional: PrecioNoNegativo | None = None
    presentaciones: list[PrecioBaseEntrada] = Field(default_factory=list)
    sabores: list[RecargoEntrada] = Field(default_factory=list)
    toppings: list[PrecioToppingEntrada] = Field(default_factory=list)


class PrecioBaseSalida(_DesdeEntidad):
    """Una presentacion con su precio base."""

    id: int
    nombre: str
    precio_base: Dinero


class RecargoSalida(_DesdeEntidad):
    """Un sabor con su recargo."""

    id: int
    nombre: str
    recargo: Dinero


class PrecioToppingSalida(_DesdeEntidad):
    """Un topping con su precio."""

    id: int
    nombre: str
    precio: Dinero


class TarifasSalida(_DesdeEntidad):
    """Todas las tarifas vigentes, para la pantalla de administracion."""

    precio_bola_adicional: Dinero
    presentaciones: list[PrecioBaseSalida]
    sabores: list[RecargoSalida]
    toppings: list[PrecioToppingSalida]


class ErrorSalida(BaseModel):
    """Cuerpo de las respuestas de error de negocio."""

    detail: str = Field(description="Mensaje legible del error.")
    codigo: str = Field(description="Nombre del error de dominio, estable para los clientes.")
