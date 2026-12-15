"""Pruebas del motor de precios.

Estas son las pruebas del paso 2 de la ruta de construccion. No levantan
servidor ni base de datos: ejercitan Python puro, y por eso corren en
milisegundos. Esa velocidad es consecuencia directa de la arquitectura por
capas, no una casualidad.

Cada prueba lleva la cuenta explicita en un comentario para que la aritmetica
se pueda verificar a simple vista durante la sustentacion.
"""

from decimal import Decimal

import pytest

from app.dominio import (
    ExcedeMaximoDeBolas,
    Helado,
    HeladoSinSabores,
    SaborNoDisponible,
    ToppingNoDisponible,
)


class TestCalculoDePrecio:
    """El camino feliz: helados validos y su precio."""

    def test_cono_simple_sin_toppings_cuesta_el_precio_base(
        self, motor, cono_sencillo, vainilla
    ):
        # 6000 de base, una bola incluida, sin recargos ni toppings
        helado = Helado(presentacion=cono_sencillo, sabores=[vainilla])

        assert motor.cotizar(helado) == Decimal("6000")

    def test_sabor_premium_suma_su_recargo(self, motor, cono_sencillo, pistacho):
        # 6000 de base + 2500 de recargo premium = 8500
        helado = Helado(presentacion=cono_sencillo, sabores=[pistacho])

        assert motor.cotizar(helado) == Decimal("8500")

    def test_bola_adicional_se_cobra_sobre_las_incluidas(
        self, motor, cono_sencillo, vainilla, chocolate
    ):
        # 6000 de base + 3500 por la segunda bola = 9500
        # El cono incluye una sola bola, asi que la segunda se cobra aparte.
        helado = Helado(presentacion=cono_sencillo, sabores=[vainilla, chocolate])

        assert motor.cotizar(helado) == Decimal("9500")

    def test_toppings_incluidos_descuentan_los_mas_caros(
        self, motor, vaso_doble, vainilla, chocolate, chispas, brownie, fresa
    ):
        # El vaso doble incluye dos bolas y dos toppings.
        # Elegidos: brownie 3500, fresa 2500, chispas 1500.
        # Se regalan los DOS MAS CAROS (brownie y fresa) y se cobran 1500.
        # 11000 + 1500 = 12500
        #
        # Esta es la prueba que distingue la regla implementada de la ingenua:
        # si se regalaran "los dos primeros que el cliente toco", el resultado
        # seria 13500 y la prueba fallaria.
        helado = Helado(
            presentacion=vaso_doble,
            sabores=[vainilla, chocolate],
            toppings=[brownie, fresa, chispas],
        )

        assert motor.cotizar(helado) == Decimal("12500")

    def test_el_orden_en_que_se_eligen_los_toppings_no_cambia_el_precio(
        self, motor, vaso_doble, vainilla, chocolate, chispas, brownie, fresa
    ):
        # Mismo helado que la prueba anterior, con los toppings al reves.
        helado = Helado(
            presentacion=vaso_doble,
            sabores=[vainilla, chocolate],
            toppings=[chispas, fresa, brownie],
        )

        assert motor.cotizar(helado) == Decimal("12500")

    def test_helado_completo_combina_todas_las_reglas(
        self, motor, vaso_doble, vainilla, chocolate, pistacho, brownie, fresa, chispas
    ):
        # 11000 de base
        # + 2500 de recargo del pistacho
        # + 3500 por la tercera bola (el vaso incluye dos)
        # + 1500 de las chispas (brownie y fresa entran en el cupo)
        # = 18500
        helado = Helado(
            presentacion=vaso_doble,
            sabores=[vainilla, chocolate, pistacho],
            toppings=[brownie, fresa, chispas],
        )

        assert motor.cotizar(helado) == Decimal("18500")


class TestValidaciones:
    """Los helados que el sistema debe rechazar."""

    def test_sabor_no_disponible_es_rechazado(
        self, motor, cono_sencillo, maracuya_agotado
    ):
        helado = Helado(presentacion=cono_sencillo, sabores=[maracuya_agotado])

        with pytest.raises(SaborNoDisponible) as error:
            motor.cotizar(helado)

        assert error.value.nombre == "Maracuyá"

    def test_topping_no_disponible_es_rechazado(
        self, motor, vaso_doble, vainilla, chocolate, arequipe_agotado
    ):
        helado = Helado(
            presentacion=vaso_doble,
            sabores=[vainilla, chocolate],
            toppings=[arequipe_agotado],
        )

        with pytest.raises(ToppingNoDisponible):
            motor.cotizar(helado)

    def test_excede_max_bolas_es_rechazado(
        self, motor, cono_sencillo, vainilla, chocolate, pistacho
    ):
        # El cono sencillo admite dos bolas como maximo y aqui van tres.
        helado = Helado(
            presentacion=cono_sencillo,
            sabores=[vainilla, chocolate, pistacho],
        )

        with pytest.raises(ExcedeMaximoDeBolas) as error:
            motor.cotizar(helado)

        assert error.value.pedidas == 3
        assert error.value.maximo == 2

    def test_helado_sin_sabores_es_rechazado(self, motor, cono_sencillo):
        helado = Helado(presentacion=cono_sencillo, sabores=[])

        with pytest.raises(HeladoSinSabores):
            motor.cotizar(helado)


class TestTarifasModificables:
    """La razon de ser de la arquitectura Cliente-Servidor.

    Cambiar una tarifa cambia el precio sin tocar una sola linea de codigo.
    """

    def test_subir_el_precio_de_la_bola_adicional_cambia_el_total(
        self, cono_sencillo, vainilla, chocolate
    ):
        from app.dominio import MotorDePrecios

        helado = Helado(presentacion=cono_sencillo, sabores=[vainilla, chocolate])

        barato = MotorDePrecios(precio_bola_adicional=Decimal("3500"))
        caro = MotorDePrecios(precio_bola_adicional=Decimal("4000"))

        assert barato.cotizar(helado) == Decimal("9500")
        assert caro.cotizar(helado) == Decimal("10000")
