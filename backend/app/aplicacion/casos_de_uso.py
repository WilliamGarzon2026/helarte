"""Casos de uso del sistema.

Esta capa orquesta: recibe identificadores desde afuera, busca las entidades en
los repositorios, aplica las reglas del dominio y devuelve entidades. No sabe
de HTTP ni de SQL; solo conoce las interfaces que define el dominio.
"""

from __future__ import annotations

from dataclasses import dataclass, field, replace
from decimal import Decimal

from app.dominio import (
    CategoriaSabor,
    EstadoPedido,
    Helado,
    LineaPedido,
    MotorDePrecios,
    NoEncontrado,
    NombreDuplicado,
    Pedido,
    Presentacion,
    RepositorioCatalogo,
    RepositorioPedidos,
    RepositorioTarifas,
    Sabor,
    Topping,
    TransicionDeEstadoInvalida,
)


@dataclass
class Repositorios:
    """Los repositorios que necesita una peticion, abiertos sobre una misma sesion."""

    catalogo: RepositorioCatalogo
    tarifas: RepositorioTarifas
    pedidos: RepositorioPedidos


@dataclass(frozen=True)
class SolicitudHelado:
    """Un helado descrito por identificadores, tal como llega desde un cliente.

    `sabor_ids` lleva una entrada por bola, igual que `Helado.sabores`.
    """

    presentacion_id: int
    sabor_ids: list[int] = field(default_factory=list)
    topping_ids: list[int] = field(default_factory=list)


class ServicioCatalogo:
    """Consultas sobre lo que ofrece la heladeria."""

    def __init__(self, repositorios: Repositorios) -> None:
        self._catalogo = repositorios.catalogo

    def presentaciones(self) -> list[Presentacion]:
        """Todas las presentaciones."""
        return self._catalogo.listar_presentaciones()

    def sabores(self, solo_disponibles: bool = False) -> list[Sabor]:
        """Los sabores; con `solo_disponibles`, la carta que ve el cliente."""
        return self._catalogo.listar_sabores(solo_disponibles)

    def toppings(self, solo_disponibles: bool = False) -> list[Topping]:
        """Los toppings; con `solo_disponibles`, la carta que ve el cliente."""
        return self._catalogo.listar_toppings(solo_disponibles)

    def cambiar_disponibilidad_sabor(self, id: int, disponible: bool) -> Sabor:
        """Marca un sabor como agotado o lo repone. Lo usa el empleado desde el movil."""
        sabor = self._catalogo.obtener_sabor(id)
        if sabor is None:
            raise NoEncontrado("sabor", id)
        actualizado = replace(sabor, disponible=disponible)
        self._catalogo.guardar_sabor(actualizado)
        return actualizado

    def crear_sabor(
        self,
        nombre: str,
        categoria: CategoriaSabor,
        recargo: Decimal = Decimal("0"),
        disponible: bool = True,
    ) -> Sabor:
        """Agrega un sabor al catalogo. Lo usa el administrador desde el escritorio."""
        nombre = nombre.strip()
        _rechazar_repetido("sabor", nombre, self._catalogo.listar_sabores())
        return self._catalogo.agregar_sabor(nombre, categoria, recargo, disponible)

    def crear_topping(self, nombre: str, precio: Decimal, disponible: bool = True) -> Topping:
        """Agrega un topping al catalogo. Lo usa el administrador desde el escritorio."""
        nombre = nombre.strip()
        _rechazar_repetido("topping", nombre, self._catalogo.listar_toppings())
        return self._catalogo.agregar_topping(nombre, precio, disponible)


def _rechazar_repetido(entidad: str, nombre: str, existentes: list[Sabor] | list[Topping]) -> None:
    """Lanza NombreDuplicado si ya hay uno con ese nombre, sin mirar mayusculas."""
    clave = nombre.casefold()
    for existente in existentes:
        if existente.nombre.strip().casefold() == clave:
            raise NombreDuplicado(entidad, existente.nombre)


class ServicioCotizacion:
    """Arma helados a partir de identificadores y les pone precio."""

    def __init__(self, repositorios: Repositorios) -> None:
        self._catalogo = repositorios.catalogo
        self._tarifas = repositorios.tarifas

    def armar(self, solicitud: SolicitudHelado) -> Helado:
        """Convierte la solicitud en un Helado, o lanza NoEncontrado."""
        presentacion = self._catalogo.obtener_presentacion(solicitud.presentacion_id)
        if presentacion is None:
            raise NoEncontrado("presentación", solicitud.presentacion_id)
        return Helado(
            presentacion=presentacion,
            sabores=[self._sabor(id) for id in solicitud.sabor_ids],
            toppings=[self._topping(id) for id in solicitud.topping_ids],
        )

    def motor(self) -> MotorDePrecios:
        """Un motor de precios con las tarifas vigentes en este momento."""
        return MotorDePrecios(precio_bola_adicional=self._tarifas.precio_bola_adicional())

    def cotizar(self, solicitud: SolicitudHelado) -> Decimal:
        """El precio del helado segun las tarifas vigentes."""
        return self.motor().cotizar(self.armar(solicitud))

    def _sabor(self, id: int) -> Sabor:
        """Busca un sabor por id, o lanza NoEncontrado."""
        sabor = self._catalogo.obtener_sabor(id)
        if sabor is None:
            raise NoEncontrado("sabor", id)
        return sabor

    def _topping(self, id: int) -> Topping:
        """Busca un topping por id, o lanza NoEncontrado."""
        topping = self._catalogo.obtener_topping(id)
        if topping is None:
            raise NoEncontrado("topping", id)
        return topping


class ServicioPedidos:
    """Registro de pedidos y avance de su estado."""

    def __init__(self, repositorios: Repositorios) -> None:
        self._pedidos = repositorios.pedidos
        self._cotizacion = ServicioCotizacion(repositorios)

    def crear(self, solicitudes: list[SolicitudHelado]) -> Pedido:
        """Cotiza cada helado y guarda el pedido con los precios congelados.

        Todas las lineas se arman y se cotizan antes de guardar: si una sola
        falla (un sabor agotado, por ejemplo) no se guarda nada.
        """
        motor = self._cotizacion.motor()
        helados = [self._cotizacion.armar(solicitud) for solicitud in solicitudes]
        lineas = [LineaPedido(helado=h, precio=motor.cotizar(h)) for h in helados]

        pedido = Pedido(codigo=self._pedidos.siguiente_codigo(), lineas=lineas)
        self._pedidos.guardar(pedido)
        return pedido

    def listar(self, estado: EstadoPedido | None = None) -> list[Pedido]:
        """La cola de pedidos, opcionalmente filtrada por estado."""
        return self._pedidos.listar(estado)

    def avanzar(self, codigo: str, estado: EstadoPedido | None = None) -> Pedido:
        """Mueve el pedido al estado indicado, o al siguiente si no se indica."""
        pedido = self._pedidos.obtener(codigo)
        if pedido is None:
            raise NoEncontrado("pedido", codigo)

        destino = estado or pedido.estado.siguiente()
        if destino is None:
            raise TransicionDeEstadoInvalida(pedido.estado)

        pedido.avanzar_a(destino)
        self._pedidos.guardar(pedido)
        return pedido


@dataclass(frozen=True)
class VistaTarifas:
    """Todo lo que determina un precio, reunido para la pantalla de administracion."""

    precio_bola_adicional: Decimal
    presentaciones: list[Presentacion]
    sabores: list[Sabor]
    toppings: list[Topping]


@dataclass(frozen=True)
class CambioDeTarifas:
    """Las tarifas a modificar. Lo que no aparece no cambia.

    `precio_bola_adicional` en None deja la tarifa como esta. Cada diccionario
    va de id a nuevo valor: precio base, recargo o precio.
    """

    precio_bola_adicional: Decimal | None = None
    precios_base: dict[int, Decimal] = field(default_factory=dict)
    recargos: dict[int, Decimal] = field(default_factory=dict)
    precios_toppings: dict[int, Decimal] = field(default_factory=dict)


class ServicioTarifas:
    """Consulta y modificacion de tarifas. Lo usa el administrador desde el escritorio."""

    def __init__(self, repositorios: Repositorios) -> None:
        self._catalogo = repositorios.catalogo
        self._tarifas = repositorios.tarifas

    def consultar(self) -> VistaTarifas:
        """Las tarifas vigentes."""
        return VistaTarifas(
            precio_bola_adicional=self._tarifas.precio_bola_adicional(),
            presentaciones=self._catalogo.listar_presentaciones(),
            sabores=self._catalogo.listar_sabores(),
            toppings=self._catalogo.listar_toppings(),
        )

    def actualizar(self, cambio: CambioDeTarifas) -> VistaTarifas:
        """Aplica el cambio y devuelve las tarifas resultantes.

        Primero busca TODO lo que se va a modificar y solo despues escribe: si
        un id no existe se lanza NoEncontrado sin haber cambiado ninguna tarifa.
        """
        presentaciones = [
            replace(self._existente("presentación", self._catalogo.obtener_presentacion, id), precio_base=precio)
            for id, precio in cambio.precios_base.items()
        ]
        sabores = [
            replace(self._existente("sabor", self._catalogo.obtener_sabor, id), recargo=recargo)
            for id, recargo in cambio.recargos.items()
        ]
        toppings = [
            replace(self._existente("topping", self._catalogo.obtener_topping, id), precio=precio)
            for id, precio in cambio.precios_toppings.items()
        ]

        if cambio.precio_bola_adicional is not None:
            self._tarifas.guardar_precio_bola_adicional(cambio.precio_bola_adicional)
        for presentacion in presentaciones:
            self._catalogo.guardar_presentacion(presentacion)
        for sabor in sabores:
            self._catalogo.guardar_sabor(sabor)
        for topping in toppings:
            self._catalogo.guardar_topping(topping)
        return self.consultar()

    @staticmethod
    def _existente(entidad: str, buscar, id: int):
        """Devuelve lo que encuentre `buscar(id)`, o lanza NoEncontrado."""
        encontrado = buscar(id)
        if encontrado is None:
            raise NoEncontrado(entidad, id)
        return encontrado
