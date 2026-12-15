"""Implementacion de los repositorios del dominio con SQLAlchemy.

Cada repositorio recibe una sesion abierta y traduce entre filas ORM y
entidades del dominio. Las escrituras confirman la transaccion al terminar:
en un monolito pequeno, una operacion de negocio es una escritura.
"""

from __future__ import annotations

from decimal import Decimal

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.dominio.modelos import (
    CategoriaSabor,
    EstadoPedido,
    Helado,
    LineaPedido,
    Pedido,
    Presentacion,
    Sabor,
    Topping,
)
from app.dominio.repositorios import (
    RepositorioCatalogo,
    RepositorioPedidos,
    RepositorioTarifas,
)

from .modelos_orm import (
    HeladoORM,
    HeladoSaborORM,
    HeladoToppingORM,
    LineaPedidoORM,
    PedidoORM,
    PresentacionORM,
    SaborORM,
    TarifaORM,
    ToppingORM,
)

CLAVE_BOLA_ADICIONAL = "precio_bola_adicional"


# --- Traduccion ORM -> dominio --------------------------------------------


def presentacion_a_dominio(fila: PresentacionORM) -> Presentacion:
    """Convierte una fila de presentaciones en la entidad del dominio."""
    return Presentacion(
        id=fila.id,
        nombre=fila.nombre,
        precio_base=fila.precio_base,
        bolas_incluidas=fila.bolas_incluidas,
        toppings_incluidos=fila.toppings_incluidos,
        max_bolas=fila.max_bolas,
    )


def sabor_a_dominio(fila: SaborORM) -> Sabor:
    """Convierte una fila de sabores en la entidad del dominio."""
    return Sabor(
        id=fila.id,
        nombre=fila.nombre,
        categoria=CategoriaSabor(fila.categoria),
        recargo=fila.recargo,
        disponible=fila.disponible,
    )


def topping_a_dominio(fila: ToppingORM) -> Topping:
    """Convierte una fila de toppings en la entidad del dominio."""
    return Topping(
        id=fila.id,
        nombre=fila.nombre,
        precio=fila.precio,
        disponible=fila.disponible,
    )


def pedido_a_dominio(fila: PedidoORM) -> Pedido:
    """Reconstruye el pedido completo: lineas, helados, bolas y toppings."""
    return Pedido(
        codigo=fila.codigo,
        estado=EstadoPedido(fila.estado),
        creado_en=fila.creado_en,
        lineas=[
            LineaPedido(
                helado=Helado(
                    presentacion=presentacion_a_dominio(linea.helado.presentacion),
                    sabores=[sabor_a_dominio(bola.sabor) for bola in linea.helado.sabores],
                    toppings=[
                        topping_a_dominio(t.topping) for t in linea.helado.toppings
                    ],
                ),
                precio=linea.precio,
            )
            for linea in fila.lineas
        ],
    )


# --- Repositorios ---------------------------------------------------------


class RepositorioCatalogoSQL(RepositorioCatalogo):
    """Catalogo guardado en las tablas presentaciones, sabores y toppings."""

    def __init__(self, sesion: Session) -> None:
        self._sesion = sesion

    def listar_presentaciones(self) -> list[Presentacion]:
        """Todas las presentaciones, ordenadas por id."""
        filas = self._sesion.scalars(select(PresentacionORM).order_by(PresentacionORM.id))
        return [presentacion_a_dominio(fila) for fila in filas]

    def listar_sabores(self, solo_disponibles: bool = False) -> list[Sabor]:
        """Los sabores ordenados por id; opcionalmente, solo los no agotados."""
        consulta = select(SaborORM).order_by(SaborORM.id)
        if solo_disponibles:
            consulta = consulta.where(SaborORM.disponible.is_(True))
        return [sabor_a_dominio(fila) for fila in self._sesion.scalars(consulta)]

    def listar_toppings(self, solo_disponibles: bool = False) -> list[Topping]:
        """Los toppings ordenados por id; opcionalmente, solo los no agotados."""
        consulta = select(ToppingORM).order_by(ToppingORM.id)
        if solo_disponibles:
            consulta = consulta.where(ToppingORM.disponible.is_(True))
        return [topping_a_dominio(fila) for fila in self._sesion.scalars(consulta)]

    def obtener_presentacion(self, id: int) -> Presentacion | None:
        """La presentacion con ese id, o None si no existe."""
        fila = self._sesion.get(PresentacionORM, id)
        return presentacion_a_dominio(fila) if fila else None

    def obtener_sabor(self, id: int) -> Sabor | None:
        """El sabor con ese id, o None si no existe."""
        fila = self._sesion.get(SaborORM, id)
        return sabor_a_dominio(fila) if fila else None

    def obtener_topping(self, id: int) -> Topping | None:
        """El topping con ese id, o None si no existe."""
        fila = self._sesion.get(ToppingORM, id)
        return topping_a_dominio(fila) if fila else None

    def guardar_presentacion(self, presentacion: Presentacion) -> None:
        """Copia los valores de la entidad sobre su fila y confirma."""
        fila = self._fila_existente(PresentacionORM, presentacion.id)
        fila.nombre = presentacion.nombre
        fila.precio_base = presentacion.precio_base
        fila.bolas_incluidas = presentacion.bolas_incluidas
        fila.toppings_incluidos = presentacion.toppings_incluidos
        fila.max_bolas = presentacion.max_bolas
        self._sesion.commit()

    def guardar_sabor(self, sabor: Sabor) -> None:
        """Copia los valores de la entidad sobre su fila y confirma."""
        fila = self._fila_existente(SaborORM, sabor.id)
        fila.nombre = sabor.nombre
        fila.categoria = sabor.categoria.value
        fila.recargo = sabor.recargo
        fila.disponible = sabor.disponible
        self._sesion.commit()

    def guardar_topping(self, topping: Topping) -> None:
        """Copia los valores de la entidad sobre su fila y confirma."""
        fila = self._fila_existente(ToppingORM, topping.id)
        fila.nombre = topping.nombre
        fila.precio = topping.precio
        fila.disponible = topping.disponible
        self._sesion.commit()

    def agregar_sabor(
        self, nombre: str, categoria: CategoriaSabor, recargo: Decimal, disponible: bool
    ) -> Sabor:
        """Inserta la fila y confirma; la base asigna el id."""
        fila = SaborORM(
            nombre=nombre, categoria=categoria.value, recargo=recargo, disponible=disponible
        )
        self._sesion.add(fila)
        self._sesion.commit()
        return sabor_a_dominio(fila)

    def agregar_topping(self, nombre: str, precio: Decimal, disponible: bool) -> Topping:
        """Inserta la fila y confirma; la base asigna el id."""
        fila = ToppingORM(nombre=nombre, precio=precio, disponible=disponible)
        self._sesion.add(fila)
        self._sesion.commit()
        return topping_a_dominio(fila)

    def _fila_existente(self, modelo, id: int):
        """Busca la fila a actualizar. Guardar no crea productos nuevos."""
        fila = self._sesion.get(modelo, id)
        if fila is None:
            raise LookupError(f"No existe {modelo.__tablename__} con id {id}")
        return fila


class RepositorioTarifasSQL(RepositorioTarifas):
    """Tarifas generales guardadas en la tabla clave-valor `tarifas`."""

    def __init__(self, sesion: Session) -> None:
        self._sesion = sesion

    def precio_bola_adicional(self) -> Decimal:
        """Lee la tarifa vigente. Falla si la base no fue sembrada."""
        fila = self._sesion.get(TarifaORM, CLAVE_BOLA_ADICIONAL)
        if fila is None:
            raise LookupError(f"La tarifa '{CLAVE_BOLA_ADICIONAL}' no esta configurada")
        return fila.valor

    def guardar_precio_bola_adicional(self, precio: Decimal) -> None:
        """Crea o actualiza la tarifa y confirma."""
        fila = self._sesion.get(TarifaORM, CLAVE_BOLA_ADICIONAL)
        if fila is None:
            self._sesion.add(TarifaORM(clave=CLAVE_BOLA_ADICIONAL, valor=precio))
        else:
            fila.valor = precio
        self._sesion.commit()


class RepositorioPedidosSQL(RepositorioPedidos):
    """Pedidos guardados en pedidos, lineas_pedido, helados y sus asociaciones."""

    PREFIJO = "H-"

    def __init__(self, sesion: Session) -> None:
        self._sesion = sesion

    def siguiente_codigo(self) -> str:
        """H- seguido del consecutivo de cuatro digitos: H-0001, H-0002..."""
        ultimo = self._sesion.scalar(select(func.max(PedidoORM.id))) or 0
        return f"{self.PREFIJO}{ultimo + 1:04d}"

    def guardar(self, pedido: Pedido) -> None:
        """Inserta el pedido completo, o solo actualiza el estado si ya existe.

        Las lineas son inmutables: el precio congelado no se reescribe nunca.
        """
        fila = self._buscar(pedido.codigo)
        if fila is not None:
            fila.estado = pedido.estado.value
        else:
            self._sesion.add(
                PedidoORM(
                    codigo=pedido.codigo,
                    estado=pedido.estado.value,
                    creado_en=pedido.creado_en,
                    lineas=[
                        LineaPedidoORM(
                            posicion=posicion,
                            precio=linea.precio,
                            helado=self._helado_a_orm(linea.helado),
                        )
                        for posicion, linea in enumerate(pedido.lineas)
                    ],
                )
            )
        self._sesion.commit()

    def obtener(self, codigo: str) -> Pedido | None:
        """El pedido con ese codigo, o None si no existe."""
        fila = self._buscar(codigo)
        return pedido_a_dominio(fila) if fila else None

    def listar(self, estado: EstadoPedido | None = None) -> list[Pedido]:
        """Los pedidos en orden de llegada; opcionalmente, solo los de un estado."""
        consulta = select(PedidoORM).order_by(PedidoORM.creado_en, PedidoORM.id)
        if estado is not None:
            consulta = consulta.where(PedidoORM.estado == estado.value)
        return [pedido_a_dominio(fila) for fila in self._sesion.scalars(consulta)]

    def _buscar(self, codigo: str) -> PedidoORM | None:
        """La fila del pedido con ese codigo."""
        return self._sesion.scalars(
            select(PedidoORM).where(PedidoORM.codigo == codigo)
        ).first()

    @staticmethod
    def _helado_a_orm(helado: Helado) -> HeladoORM:
        """Una fila por bola y una por topping, numeradas en el orden elegido."""
        return HeladoORM(
            presentacion_id=helado.presentacion.id,
            sabores=[
                HeladoSaborORM(posicion=i, sabor_id=sabor.id)
                for i, sabor in enumerate(helado.sabores)
            ],
            toppings=[
                HeladoToppingORM(posicion=i, topping_id=topping.id)
                for i, topping in enumerate(helado.toppings)
            ],
        )
