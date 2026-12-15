"""Interfaces de los repositorios.

El dominio dice QUE necesita guardar y consultar; la infraestructura decide
COMO. Estas clases abstractas son el punto donde se invierte la dependencia:
`app/infraestructura/` importa este modulo y lo implementa con SQLAlchemy, y
el dominio nunca se entera de que existe una base de datos.

Convencion: las consultas por id devuelven None cuando no encuentran nada.
Decidir si eso es un error le toca a la capa de aplicacion, no al repositorio.
"""

from __future__ import annotations

from abc import ABC, abstractmethod
from decimal import Decimal

from .modelos import CategoriaSabor, EstadoPedido, Pedido, Presentacion, Sabor, Topping


class RepositorioCatalogo(ABC):
    """Presentaciones, sabores y toppings que ofrece la heladeria."""

    @abstractmethod
    def listar_presentaciones(self) -> list[Presentacion]:
        """Todas las presentaciones, ordenadas por id."""

    @abstractmethod
    def listar_sabores(self, solo_disponibles: bool = False) -> list[Sabor]:
        """Los sabores ordenados por id; opcionalmente, solo los no agotados."""

    @abstractmethod
    def listar_toppings(self, solo_disponibles: bool = False) -> list[Topping]:
        """Los toppings ordenados por id; opcionalmente, solo los no agotados."""

    @abstractmethod
    def obtener_presentacion(self, id: int) -> Presentacion | None:
        """La presentacion con ese id, o None si no existe."""

    @abstractmethod
    def obtener_sabor(self, id: int) -> Sabor | None:
        """El sabor con ese id, o None si no existe."""

    @abstractmethod
    def obtener_topping(self, id: int) -> Topping | None:
        """El topping con ese id, o None si no existe."""

    @abstractmethod
    def guardar_presentacion(self, presentacion: Presentacion) -> None:
        """Actualiza una presentacion existente con los valores recibidos."""

    @abstractmethod
    def guardar_sabor(self, sabor: Sabor) -> None:
        """Actualiza un sabor existente (recargo, disponibilidad, etc.)."""

    @abstractmethod
    def guardar_topping(self, topping: Topping) -> None:
        """Actualiza un topping existente (precio, disponibilidad, etc.)."""

    @abstractmethod
    def agregar_sabor(
        self, nombre: str, categoria: CategoriaSabor, recargo: Decimal, disponible: bool
    ) -> Sabor:
        """Crea un sabor nuevo y lo devuelve con el id que le asigno el almacen."""

    @abstractmethod
    def agregar_topping(self, nombre: str, precio: Decimal, disponible: bool) -> Topping:
        """Crea un topping nuevo y lo devuelve con el id que le asigno el almacen."""


class RepositorioTarifas(ABC):
    """Las tarifas generales que no pertenecen a un producto puntual."""

    @abstractmethod
    def precio_bola_adicional(self) -> Decimal:
        """Lo que se cobra por cada bola que excede las incluidas."""

    @abstractmethod
    def guardar_precio_bola_adicional(self, precio: Decimal) -> None:
        """Cambia el precio de la bola adicional."""


class RepositorioPedidos(ABC):
    """Pedidos con sus lineas. Las lineas no cambian despues de creadas."""

    @abstractmethod
    def siguiente_codigo(self) -> str:
        """El codigo que le corresponde al proximo pedido, por ejemplo H-0042."""

    @abstractmethod
    def guardar(self, pedido: Pedido) -> None:
        """Crea el pedido si es nuevo; si ya existe, actualiza su estado."""

    @abstractmethod
    def obtener(self, codigo: str) -> Pedido | None:
        """El pedido con ese codigo, o None si no existe."""

    @abstractmethod
    def listar(self, estado: EstadoPedido | None = None) -> list[Pedido]:
        """Los pedidos en orden de llegada; opcionalmente, solo los de un estado."""
