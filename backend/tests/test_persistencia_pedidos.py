"""Pruebas del paso 3: pedidos guardados en la base de datos.

Un pedido se guarda con sus lineas, y cada linea con su helado (presentacion,
una entrada de sabor por bola y sus toppings) y el precio congelado.
"""

from datetime import datetime
from decimal import Decimal

import pytest

from app.dominio import EstadoPedido, Helado, LineaPedido, Pedido


def _repositorio(sesion):
    from app.infraestructura.repositorios_sql import RepositorioPedidosSQL

    return RepositorioPedidosSQL(sesion)


@pytest.fixture
def pedido_de_dos_lineas(vaso_doble, cono_sencillo, vainilla, chocolate, pistacho, brownie, fresa, chispas):
    """Un pedido con un helado completo de 18500 y un cono doble vainilla de 9500."""
    completo = Helado(
        presentacion=vaso_doble,
        sabores=[vainilla, chocolate, pistacho],
        toppings=[brownie, fresa, chispas],
    )
    doble_vainilla = Helado(presentacion=cono_sencillo, sabores=[vainilla, vainilla])
    return Pedido(
        codigo="H-0001",
        lineas=[
            LineaPedido(helado=completo, precio=Decimal("18500")),
            LineaPedido(helado=doble_vainilla, precio=Decimal("9500")),
        ],
        creado_en=datetime(2026, 12, 14, 15, 30),
    )


class TestGuardarYRecuperar:
    def test_un_pedido_guardado_se_recupera_igual(self, fabrica_sesiones, pedido_de_dos_lineas):
        with fabrica_sesiones() as sesion:
            _repositorio(sesion).guardar(pedido_de_dos_lineas)

        with fabrica_sesiones() as sesion:
            recuperado = _repositorio(sesion).obtener("H-0001")

        assert recuperado == pedido_de_dos_lineas
        assert recuperado.total == Decimal("28000")

    def test_se_conservan_las_bolas_repetidas_y_el_orden(
        self, fabrica_sesiones, pedido_de_dos_lineas, vainilla
    ):
        # La convencion del dominio: una entrada por bola. Dos bolas de
        # vainilla tienen que volver como dos elementos, no como uno.
        with fabrica_sesiones() as sesion:
            _repositorio(sesion).guardar(pedido_de_dos_lineas)

        with fabrica_sesiones() as sesion:
            segunda = _repositorio(sesion).obtener("H-0001").lineas[1]

        assert segunda.helado.sabores == [vainilla, vainilla]
        assert segunda.helado.bolas == 2

    def test_obtener_un_codigo_inexistente_devuelve_none(self, sesion):
        assert _repositorio(sesion).obtener("NO-EXISTE") is None


class TestPrecioCongelado:
    def test_cambiar_las_tarifas_no_cambia_un_pedido_ya_hecho(
        self, fabrica_sesiones, pedido_de_dos_lineas, vaso_doble
    ):
        from dataclasses import replace

        from app.infraestructura.repositorios_sql import (
            RepositorioCatalogoSQL,
            RepositorioTarifasSQL,
        )

        with fabrica_sesiones() as sesion:
            _repositorio(sesion).guardar(pedido_de_dos_lineas)
            RepositorioTarifasSQL(sesion).guardar_precio_bola_adicional(Decimal("9000"))
            RepositorioCatalogoSQL(sesion).guardar_presentacion(
                replace(vaso_doble, precio_base=Decimal("20000"))
            )

        with fabrica_sesiones() as sesion:
            recuperado = _repositorio(sesion).obtener("H-0001")

        assert [linea.precio for linea in recuperado.lineas] == [
            Decimal("18500"),
            Decimal("9500"),
        ]


class TestEstados:
    def test_guardar_de_nuevo_actualiza_el_estado(self, fabrica_sesiones, pedido_de_dos_lineas):
        with fabrica_sesiones() as sesion:
            repositorio = _repositorio(sesion)
            repositorio.guardar(pedido_de_dos_lineas)
            pedido_de_dos_lineas.avanzar_a(EstadoPedido.EN_PREPARACION)
            repositorio.guardar(pedido_de_dos_lineas)

        with fabrica_sesiones() as sesion:
            recuperado = _repositorio(sesion).obtener("H-0001")

        assert recuperado.estado is EstadoPedido.EN_PREPARACION
        assert len(recuperado.lineas) == 2

    def test_listar_filtra_por_estado_y_ordena_por_llegada(
        self, sesion, cono_sencillo, vainilla
    ):
        repositorio = _repositorio(sesion)
        for numero, estado in [(1, EstadoPedido.LISTO), (2, EstadoPedido.RECIBIDO), (3, EstadoPedido.RECIBIDO)]:
            repositorio.guardar(
                Pedido(
                    codigo=f"H-000{numero}",
                    lineas=[LineaPedido(Helado(cono_sencillo, [vainilla]), Decimal("6000"))],
                    estado=estado,
                    creado_en=datetime(2026, 12, 14, 10, numero),
                )
            )

        recibidos = repositorio.listar(estado=EstadoPedido.RECIBIDO)
        todos = repositorio.listar()

        assert [p.codigo for p in recibidos] == ["H-0002", "H-0003"]
        assert [p.codigo for p in todos] == ["H-0001", "H-0002", "H-0003"]


class TestCodigos:
    def test_los_codigos_son_consecutivos(self, sesion, cono_sencillo, vainilla):
        repositorio = _repositorio(sesion)

        primero = repositorio.siguiente_codigo()
        repositorio.guardar(
            Pedido(
                codigo=primero,
                lineas=[LineaPedido(Helado(cono_sencillo, [vainilla]), Decimal("6000"))],
            )
        )
        segundo = repositorio.siguiente_codigo()

        assert primero == "H-0001"
        assert segundo == "H-0002"
