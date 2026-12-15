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


# --- Base de datos --------------------------------------------------------
#
# Las importaciones de infraestructura van dentro de las fixtures a proposito:
# asi las pruebas del dominio siguen corriendo sin tocar SQLAlchemy.


@pytest.fixture
def fabrica_sesiones():
    """Una base SQLite en memoria, con el esquema creado y los datos de ejemplo.

    Cada prueba recibe una base nueva. StaticPool hace que todas las sesiones
    compartan la misma conexion, que es lo que mantiene viva la base en memoria.
    """
    from app.infraestructura.base_de_datos import (
        crear_engine,
        crear_fabrica_sesiones,
        crear_tablas,
    )
    from app.infraestructura.datos_ejemplo import sembrar_datos_de_ejemplo

    engine = crear_engine("sqlite://")
    crear_tablas(engine)
    fabrica = crear_fabrica_sesiones(engine)
    with fabrica() as sesion:
        sembrar_datos_de_ejemplo(sesion)
    yield fabrica
    engine.dispose()


@pytest.fixture
def sesion(fabrica_sesiones):
    """Una sesion abierta sobre la base de prueba."""
    with fabrica_sesiones() as sesion:
        yield sesion


# --- API ------------------------------------------------------------------


@pytest.fixture
def cliente():
    """Un cliente HTTP contra la aplicacion completa, sobre una base en memoria.

    Entrar al bloque `with` ejecuta el arranque de la aplicacion, que crea las
    tablas y siembra los datos de ejemplo.
    """
    from fastapi.testclient import TestClient

    from app.main import crear_aplicacion

    with TestClient(crear_aplicacion("sqlite://")) as cliente:
        yield cliente
