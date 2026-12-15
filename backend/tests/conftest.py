"""Catalogo de prueba compartido por toda la suite.

Los precios estan en pesos colombianos y son los mismos que usa el script de
datos de ejemplo de la base de datos, para que lo que se prueba y lo que se
demuestra en el video sean la misma cosa.
"""

from decimal import Decimal

import pytest

from app.dominio import CategoriaSabor, MotorDePrecios, Presentacion, Sabor, Topping

PRECIO_BOLA_ADICIONAL = Decimal("3500")


# --- Presentaciones -------------------------------------------------------


@pytest.fixture
def cono_sencillo() -> Presentacion:
    """Una bola incluida, ningun topping incluido, maximo dos bolas."""
    return Presentacion(
        id=1,
        nombre="Cono sencillo",
        precio_base=Decimal("6000"),
        bolas_incluidas=1,
        toppings_incluidos=0,
        max_bolas=2,
    )


@pytest.fixture
def vaso_doble() -> Presentacion:
    """Dos bolas y dos toppings incluidos, maximo cuatro bolas."""
    return Presentacion(
        id=2,
        nombre="Vaso doble",
        precio_base=Decimal("11000"),
        bolas_incluidas=2,
        toppings_incluidos=2,
        max_bolas=4,
    )


# --- Sabores --------------------------------------------------------------


@pytest.fixture
def vainilla() -> Sabor:
    return Sabor(id=1, nombre="Vainilla", categoria=CategoriaSabor.ESTANDAR)


@pytest.fixture
def chocolate() -> Sabor:
    return Sabor(id=2, nombre="Chocolate", categoria=CategoriaSabor.ESTANDAR)


@pytest.fixture
def pistacho() -> Sabor:
    """Premium: suma 2500 sobre el precio base."""
    return Sabor(
        id=3,
        nombre="Pistacho",
        categoria=CategoriaSabor.PREMIUM,
        recargo=Decimal("2500"),
    )


@pytest.fixture
def maracuya_agotado() -> Sabor:
    return Sabor(
        id=4,
        nombre="Maracuya",
        categoria=CategoriaSabor.ESTANDAR,
        disponible=False,
    )


# --- Toppings -------------------------------------------------------------


@pytest.fixture
def chispas() -> Topping:
    return Topping(id=1, nombre="Chispas de colores", precio=Decimal("1500"))


@pytest.fixture
def brownie() -> Topping:
    return Topping(id=2, nombre="Trozos de brownie", precio=Decimal("3500"))


@pytest.fixture
def fresa() -> Topping:
    return Topping(id=3, nombre="Fresa en trozos", precio=Decimal("2500"))


@pytest.fixture
def arequipe_agotado() -> Topping:
    return Topping(
        id=4,
        nombre="Salsa de arequipe",
        precio=Decimal("2000"),
        disponible=False,
    )


# --- Motor ----------------------------------------------------------------


@pytest.fixture
def motor() -> MotorDePrecios:
    return MotorDePrecios(precio_bola_adicional=PRECIO_BOLA_ADICIONAL)
