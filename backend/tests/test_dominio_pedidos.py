"""Pruebas del ciclo de vida del pedido en el dominio, sin base ni HTTP."""

from decimal import Decimal

import pytest

from app.dominio import EstadoPedido, Helado, LineaPedido, Pedido


@pytest.fixture
def pedido(cono_sencillo, vainilla) -> Pedido:
    return Pedido(
        codigo="H-0001",
        lineas=[LineaPedido(Helado(cono_sencillo, [vainilla]), Decimal("6000"))],
    )


class TestSiguienteEstado:
    def test_cada_estado_conoce_el_siguiente(self):
        assert EstadoPedido.RECIBIDO.siguiente() is EstadoPedido.EN_PREPARACION
        assert EstadoPedido.EN_PREPARACION.siguiente() is EstadoPedido.LISTO
        assert EstadoPedido.LISTO.siguiente() is EstadoPedido.ENTREGADO

    def test_entregado_es_el_ultimo(self):
        assert EstadoPedido.ENTREGADO.siguiente() is None


class TestTransiciones:
    def test_retroceder_lanza_un_error_de_dominio(self, pedido):
        from app.dominio import ErrorDeDominio, TransicionDeEstadoInvalida

        pedido.avanzar_a(EstadoPedido.LISTO)

        with pytest.raises(TransicionDeEstadoInvalida) as error:
            pedido.avanzar_a(EstadoPedido.RECIBIDO)

        assert isinstance(error.value, ErrorDeDominio)
        assert error.value.actual is EstadoPedido.LISTO
        assert pedido.estado is EstadoPedido.LISTO

    def test_sigue_siendo_un_value_error_para_no_romper_a_quien_lo_capture(self, pedido):
        with pytest.raises(ValueError):
            pedido.avanzar_a(EstadoPedido.RECIBIDO)
