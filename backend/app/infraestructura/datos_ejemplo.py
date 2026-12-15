"""Datos de ejemplo para una base nueva.

Los valores son exactamente los de `tests/conftest.py`, para que lo que se
prueba y lo que se demuestra sean la misma cosa. La prueba
`TestDatosDeEjemplo` verifica que no se desincronicen.
"""

from __future__ import annotations

from decimal import Decimal

from sqlalchemy import select
from sqlalchemy.orm import Session

from .modelos_orm import PresentacionORM, SaborORM, TarifaORM, ToppingORM
from .repositorios_sql import CLAVE_BOLA_ADICIONAL


def sembrar_datos_de_ejemplo(sesion: Session) -> None:
    """Carga el catalogo y las tarifas si la base esta vacia.

    Es idempotente: si ya hay presentaciones, asume que la base esta sembrada y
    no hace nada. Asi se puede llamar en cada arranque sin duplicar datos ni
    pisar los precios que el administrador haya cambiado.
    """
    if sesion.scalars(select(PresentacionORM).limit(1)).first() is not None:
        return

    sesion.add_all(
        [
            PresentacionORM(
                id=1,
                nombre="Cono sencillo",
                precio_base=Decimal("6000"),
                bolas_incluidas=1,
                toppings_incluidos=0,
                max_bolas=2,
            ),
            PresentacionORM(
                id=2,
                nombre="Vaso doble",
                precio_base=Decimal("11000"),
                bolas_incluidas=2,
                toppings_incluidos=2,
                max_bolas=4,
            ),
            SaborORM(id=1, nombre="Vainilla", categoria="estandar", recargo=Decimal("0")),
            SaborORM(id=2, nombre="Chocolate", categoria="estandar", recargo=Decimal("0")),
            SaborORM(id=3, nombre="Pistacho", categoria="premium", recargo=Decimal("2500")),
            SaborORM(
                id=4,
                nombre="Maracuyá",
                categoria="estandar",
                recargo=Decimal("0"),
                disponible=False,
            ),
            ToppingORM(id=1, nombre="Chispas de colores", precio=Decimal("1500")),
            ToppingORM(id=2, nombre="Trozos de brownie", precio=Decimal("3500")),
            ToppingORM(id=3, nombre="Fresa en trozos", precio=Decimal("2500")),
            ToppingORM(
                id=4,
                nombre="Salsa de arequipe",
                precio=Decimal("2000"),
                disponible=False,
            ),
            TarifaORM(clave=CLAVE_BOLA_ADICIONAL, valor=Decimal("3500")),
        ]
    )
    sesion.commit()
