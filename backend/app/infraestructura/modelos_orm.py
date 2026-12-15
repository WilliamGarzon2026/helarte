"""Tablas de la base de datos, mapeadas con SQLAlchemy.

Estos modelos NO son las entidades del dominio. Son su representacion en
filas y columnas, y los repositorios se encargan de traducir en ambos
sentidos. Mantenerlos separados es lo que deja al dominio libre de SQLAlchemy.
"""

from __future__ import annotations

from decimal import Decimal

from sqlalchemy import Boolean, Integer, Numeric, String
from sqlalchemy.engine import Dialect
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column
from sqlalchemy.types import TypeDecorator


class Dinero(TypeDecorator):
    """Guarda un Decimal sin perder precision en ningun motor.

    SQLite no tiene un tipo decimal nativo: si se usa Numeric, los valores se
    guardan como flotantes y SQLAlchemy avisa que puede perder precision. Por
    eso en SQLite se guarda el texto exacto del Decimal, y en los motores que
    si lo soportan (PostgreSQL) se usa Numeric.
    """

    impl = String(32)
    cache_ok = True

    def load_dialect_impl(self, dialect: Dialect):
        """Elige el tipo de columna segun el motor de base de datos."""
        if dialect.name == "sqlite":
            return dialect.type_descriptor(String(32))
        return dialect.type_descriptor(Numeric(12, 2))

    def process_bind_param(self, valor: Decimal | None, dialect: Dialect):
        """Convierte el Decimal al valor que se escribe en la columna."""
        if valor is None:
            return None
        return str(valor) if dialect.name == "sqlite" else valor

    def process_result_value(self, valor, dialect: Dialect) -> Decimal | None:
        """Convierte lo leido de la columna de vuelta a Decimal."""
        return None if valor is None else Decimal(str(valor))


class Base(DeclarativeBase):
    """Base comun de todas las tablas."""


class PresentacionORM(Base):
    """Tabla de presentaciones: cono, vaso, barquillo."""

    __tablename__ = "presentaciones"

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    nombre: Mapped[str] = mapped_column(String(80), unique=True)
    precio_base: Mapped[Decimal] = mapped_column(Dinero)
    bolas_incluidas: Mapped[int] = mapped_column(Integer)
    toppings_incluidos: Mapped[int] = mapped_column(Integer)
    max_bolas: Mapped[int] = mapped_column(Integer)


class SaborORM(Base):
    """Tabla de sabores, con su categoria y su recargo."""

    __tablename__ = "sabores"

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    nombre: Mapped[str] = mapped_column(String(80), unique=True)
    categoria: Mapped[str] = mapped_column(String(20))
    recargo: Mapped[Decimal] = mapped_column(Dinero, default=Decimal("0"))
    disponible: Mapped[bool] = mapped_column(Boolean, default=True)


class ToppingORM(Base):
    """Tabla de toppings, con su precio unitario."""

    __tablename__ = "toppings"

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    nombre: Mapped[str] = mapped_column(String(80), unique=True)
    precio: Mapped[Decimal] = mapped_column(Dinero)
    disponible: Mapped[bool] = mapped_column(Boolean, default=True)


class TarifaORM(Base):
    """Tarifas generales como pares clave-valor.

    Hoy solo existe `precio_bola_adicional`, pero una tabla clave-valor deja
    agregar otras tarifas sin migrar el esquema.
    """

    __tablename__ = "tarifas"

    clave: Mapped[str] = mapped_column(String(50), primary_key=True)
    valor: Mapped[Decimal] = mapped_column(Dinero)
