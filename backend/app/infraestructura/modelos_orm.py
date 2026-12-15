"""Tablas de la base de datos, mapeadas con SQLAlchemy.

Estos modelos NO son las entidades del dominio. Son su representacion en
filas y columnas, y los repositorios se encargan de traducir en ambos
sentidos. Mantenerlos separados es lo que deja al dominio libre de SQLAlchemy.
"""

from __future__ import annotations

from datetime import datetime
from decimal import Decimal

from sqlalchemy import Boolean, DateTime, ForeignKey, Integer, Numeric, String
from sqlalchemy.engine import Dialect
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column, relationship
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


# --- Pedidos --------------------------------------------------------------
#
# Un pedido tiene lineas; cada linea tiene un helado y su precio congelado.
# El helado guarda sus sabores y toppings en tablas de asociacion con una
# columna `posicion`: asi dos bolas de vainilla son dos filas distintas y el
# orden en que el cliente las eligio se conserva.


class PedidoORM(Base):
    """Tabla de pedidos."""

    __tablename__ = "pedidos"

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    codigo: Mapped[str] = mapped_column(String(20), unique=True, index=True)
    estado: Mapped[str] = mapped_column(String(20), index=True)
    creado_en: Mapped[datetime] = mapped_column(DateTime)

    lineas: Mapped[list["LineaPedidoORM"]] = relationship(
        order_by="LineaPedidoORM.posicion",
        cascade="all, delete-orphan",
        lazy="selectin",
    )


class HeladoORM(Base):
    """Tabla de helados. Solo existen como parte de una linea de pedido."""

    __tablename__ = "helados"

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    presentacion_id: Mapped[int] = mapped_column(ForeignKey("presentaciones.id"))

    presentacion: Mapped[PresentacionORM] = relationship(lazy="selectin")
    sabores: Mapped[list["HeladoSaborORM"]] = relationship(
        order_by="HeladoSaborORM.posicion",
        cascade="all, delete-orphan",
        lazy="selectin",
    )
    toppings: Mapped[list["HeladoToppingORM"]] = relationship(
        order_by="HeladoToppingORM.posicion",
        cascade="all, delete-orphan",
        lazy="selectin",
    )


class LineaPedidoORM(Base):
    """Tabla de lineas de pedido. Aqui se congela el precio."""

    __tablename__ = "lineas_pedido"

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    pedido_id: Mapped[int] = mapped_column(ForeignKey("pedidos.id"), index=True)
    posicion: Mapped[int] = mapped_column(Integer)
    helado_id: Mapped[int] = mapped_column(ForeignKey("helados.id"))
    precio: Mapped[Decimal] = mapped_column(Dinero)

    helado: Mapped[HeladoORM] = relationship(cascade="all", lazy="selectin")


class HeladoSaborORM(Base):
    """Una bola de un helado: una fila por bola, aunque se repita el sabor."""

    __tablename__ = "helado_sabores"

    helado_id: Mapped[int] = mapped_column(ForeignKey("helados.id"), primary_key=True)
    posicion: Mapped[int] = mapped_column(Integer, primary_key=True)
    sabor_id: Mapped[int] = mapped_column(ForeignKey("sabores.id"))

    sabor: Mapped[SaborORM] = relationship(lazy="selectin")


class HeladoToppingORM(Base):
    """Un topping de un helado, en el orden en que se eligio."""

    __tablename__ = "helado_toppings"

    helado_id: Mapped[int] = mapped_column(ForeignKey("helados.id"), primary_key=True)
    posicion: Mapped[int] = mapped_column(Integer, primary_key=True)
    topping_id: Mapped[int] = mapped_column(ForeignKey("toppings.id"))

    topping: Mapped[ToppingORM] = relationship(lazy="selectin")
