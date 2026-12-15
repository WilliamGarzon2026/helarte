"""Entidades del dominio de Helarte.

Python puro: ni FastAPI, ni SQLAlchemy, ni nada de infraestructura. Esta es la
capa que se prueba sin levantar un servidor ni una base de datos, y es la razon
por la que las pruebas del motor de precios corren en milisegundos.

Decision de modelado: la lista `sabores` de un Helado tiene UNA entrada POR BOLA.
Dos bolas de vainilla son dos elementos iguales en la lista. Asi `len(sabores)`
es directamente el numero de bolas y no hace falta un campo aparte.
"""

from __future__ import annotations

from dataclasses import dataclass, field
from datetime import datetime
from decimal import Decimal
from enum import Enum

from .errores import TransicionDeEstadoInvalida


class CategoriaSabor(str, Enum):
    """Los sabores premium llevan recargo; los estandar no."""

    ESTANDAR = "estandar"
    PREMIUM = "premium"


class EstadoPedido(str, Enum):
    """El ciclo de vida de un pedido. Solo avanza hacia adelante."""

    RECIBIDO = "recibido"
    EN_PREPARACION = "en_preparacion"
    LISTO = "listo"
    ENTREGADO = "entregado"

    @classmethod
    def orden(cls) -> list["EstadoPedido"]:
        return [cls.RECIBIDO, cls.EN_PREPARACION, cls.LISTO, cls.ENTREGADO]

    def puede_avanzar_a(self, siguiente: "EstadoPedido") -> bool:
        secuencia = EstadoPedido.orden()
        return secuencia.index(siguiente) > secuencia.index(self)

    def siguiente(self) -> "EstadoPedido | None":
        """El estado que sigue en el orden, o None si este es el ultimo."""
        secuencia = EstadoPedido.orden()
        posicion = secuencia.index(self)
        return secuencia[posicion + 1] if posicion + 1 < len(secuencia) else None


@dataclass(frozen=True)
class Sabor:
    """Un sabor del catalogo.

    El `recargo` es lo que se suma por elegir este sabor en una bola. Vale cero
    en los estandar y es positivo en los premium.
    """

    id: int
    nombre: str
    categoria: CategoriaSabor
    recargo: Decimal = Decimal("0")
    disponible: bool = True


@dataclass(frozen=True)
class Topping:
    """Un topping del catalogo, con su precio unitario."""

    id: int
    nombre: str
    precio: Decimal
    disponible: bool = True


@dataclass(frozen=True)
class Presentacion:
    """El recipiente y las reglas de lo que incluye.

    `bolas_incluidas` y `toppings_incluidos` son lo que ya viene pagado dentro
    del `precio_base`. Lo que exceda esos cupos se cobra aparte.
    """

    id: int
    nombre: str
    precio_base: Decimal
    bolas_incluidas: int
    toppings_incluidos: int
    max_bolas: int


@dataclass
class Helado:
    """Un helado armado por el cliente.

    No guarda su precio: el precio se deriva del catalogo vigente cada vez que
    se cotiza. Guardarlo aqui seria duplicar una verdad que vive en otro lado.
    """

    presentacion: Presentacion
    sabores: list[Sabor] = field(default_factory=list)
    toppings: list[Topping] = field(default_factory=list)

    @property
    def bolas(self) -> int:
        return len(self.sabores)


@dataclass
class LineaPedido:
    """Un helado dentro de un pedido, con el precio congelado al momento de pedir.

    Aqui si se persiste el precio, y a proposito: un pedido ya hecho no puede
    cambiar de valor porque manana el administrador suba una tarifa.
    """

    helado: Helado
    precio: Decimal


@dataclass
class Pedido:
    """Un pedido con sus lineas y su estado."""

    codigo: str
    lineas: list[LineaPedido] = field(default_factory=list)
    estado: EstadoPedido = EstadoPedido.RECIBIDO
    creado_en: datetime = field(default_factory=datetime.now)

    @property
    def total(self) -> Decimal:
        return sum((linea.precio for linea in self.lineas), Decimal("0"))

    def avanzar_a(self, siguiente: EstadoPedido) -> None:
        if not self.estado.puede_avanzar_a(siguiente):
            raise TransicionDeEstadoInvalida(self.estado, siguiente)
        self.estado = siguiente
