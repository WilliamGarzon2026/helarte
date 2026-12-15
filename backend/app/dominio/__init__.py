"""Capa de dominio: reglas de negocio puras, sin dependencias externas."""

from .errores import (
    ErrorDeDominio,
    ExcedeMaximoDeBolas,
    HeladoSinSabores,
    SaborNoDisponible,
    ToppingNoDisponible,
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
from .repositorios import RepositorioCatalogo, RepositorioTarifas

__all__ = [
    "CategoriaSabor",
    "ErrorDeDominio",
    "EstadoPedido",
    "ExcedeMaximoDeBolas",
    "Helado",
    "HeladoSinSabores",
    "LineaPedido",
    "MotorDePrecios",
    "Pedido",
    "Presentacion",
    "RepositorioCatalogo",
    "RepositorioTarifas",
    "Sabor",
    "SaborNoDisponible",
    "Topping",
    "ToppingNoDisponible",
]
