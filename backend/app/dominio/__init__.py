"""Capa de dominio: reglas de negocio puras, sin dependencias externas."""

from .errores import (
    ErrorDeDominio,
    ExcedeMaximoDeBolas,
    HeladoSinSabores,
    NoEncontrado,
    NombreDuplicado,
    SaborNoDisponible,
    ToppingNoDisponible,
    TransicionDeEstadoInvalida,
)
from .modelos import (
    CategoriaSabor,
    EstadoPedido,
    Helado,
    LineaPedido,
    Pedido,
    Presentacion,
    Sabor,
    Topping,
)
from .precios import MotorDePrecios
from .repositorios import RepositorioCatalogo, RepositorioPedidos, RepositorioTarifas

__all__ = [
    "CategoriaSabor",
    "ErrorDeDominio",
    "EstadoPedido",
    "ExcedeMaximoDeBolas",
    "Helado",
    "HeladoSinSabores",
    "LineaPedido",
    "MotorDePrecios",
    "NoEncontrado",
    "NombreDuplicado",
    "Pedido",
    "Presentacion",
    "RepositorioCatalogo",
    "RepositorioPedidos",
    "RepositorioTarifas",
    "Sabor",
    "SaborNoDisponible",
    "Topping",
    "ToppingNoDisponible",
    "TransicionDeEstadoInvalida",
]
