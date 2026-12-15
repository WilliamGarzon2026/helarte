"""Pruebas del paso 3: catalogo y tarifas leidos desde la base de datos.

El criterio de terminado del paso 3 es que las cuentas del paso 2 sigan dando
lo mismo cuando las tarifas salen de la base y no de las fixtures. Por eso las
cotizaciones de abajo repiten, una por una, las de test_motor_precios.py.
"""

import ast
from decimal import Decimal
from pathlib import Path

import pytest

from app.dominio import Helado, MotorDePrecios

from conftest import PRECIO_BOLA_ADICIONAL

CARPETA_DOMINIO = Path(__file__).resolve().parent.parent / "app" / "dominio"
LIBRERIAS_PROHIBIDAS_EN_EL_DOMINIO = {"sqlalchemy", "fastapi", "pydantic", "starlette"}


def _repositorios(sesion):
    from app.infraestructura.repositorios_sql import (
        RepositorioCatalogoSQL,
        RepositorioTarifasSQL,
    )

    return RepositorioCatalogoSQL(sesion), RepositorioTarifasSQL(sesion)


class TestReglaDeDependencia:
    """La arquitectura se rompe si el dominio importa infraestructura."""

    def test_el_dominio_no_importa_librerias_de_infraestructura(self):
        infracciones = []
        for archivo in CARPETA_DOMINIO.glob("*.py"):
            arbol = ast.parse(archivo.read_text(encoding="utf-8"))
            for nodo in ast.walk(arbol):
                if isinstance(nodo, ast.Import):
                    modulos = [alias.name for alias in nodo.names]
                elif isinstance(nodo, ast.ImportFrom) and nodo.module:
                    modulos = [nodo.module]
                else:
                    continue
                for modulo in modulos:
                    if modulo.split(".")[0] in LIBRERIAS_PROHIBIDAS_EN_EL_DOMINIO:
                        infracciones.append(f"{archivo.name}: {modulo}")

        assert infracciones == []


class TestDatosDeEjemplo:
    """La semilla de la base usa los mismos valores que las fixtures."""

    def test_presentaciones_coinciden_con_el_conftest(
        self, sesion, cono_sencillo, vaso_doble
    ):
        catalogo, _ = _repositorios(sesion)

        assert catalogo.listar_presentaciones() == [cono_sencillo, vaso_doble]

    def test_sabores_coinciden_con_el_conftest(
        self, sesion, vainilla, chocolate, pistacho, maracuya_agotado
    ):
        catalogo, _ = _repositorios(sesion)

        assert catalogo.listar_sabores() == [
            vainilla,
            chocolate,
            pistacho,
            maracuya_agotado,
        ]

    def test_toppings_coinciden_con_el_conftest(
        self, sesion, chispas, brownie, fresa, arequipe_agotado
    ):
        catalogo, _ = _repositorios(sesion)

        assert catalogo.listar_toppings() == [
            chispas,
            brownie,
            fresa,
            arequipe_agotado,
        ]

    def test_precio_de_bola_adicional_coincide_con_el_conftest(self, sesion):
        _, tarifas = _repositorios(sesion)

        assert tarifas.precio_bola_adicional() == PRECIO_BOLA_ADICIONAL

    def test_sembrar_dos_veces_no_duplica_el_catalogo(self, sesion):
        from app.infraestructura.datos_ejemplo import sembrar_datos_de_ejemplo

        sembrar_datos_de_ejemplo(sesion)
        catalogo, _ = _repositorios(sesion)

        assert len(catalogo.listar_sabores()) == 4


class TestConsultasDelCatalogo:
    def test_obtener_por_id(self, sesion, vaso_doble, pistacho, brownie):
        catalogo, _ = _repositorios(sesion)

        assert catalogo.obtener_presentacion(2) == vaso_doble
        assert catalogo.obtener_sabor(3) == pistacho
        assert catalogo.obtener_topping(2) == brownie

    def test_obtener_un_id_inexistente_devuelve_none(self, sesion):
        catalogo, _ = _repositorios(sesion)

        assert catalogo.obtener_presentacion(99) is None
        assert catalogo.obtener_sabor(99) is None
        assert catalogo.obtener_topping(99) is None

    def test_listar_solo_disponibles_omite_los_agotados(self, sesion):
        catalogo, _ = _repositorios(sesion)

        sabores = [s.nombre for s in catalogo.listar_sabores(solo_disponibles=True)]
        toppings = [t.nombre for t in catalogo.listar_toppings(solo_disponibles=True)]

        assert "Maracuyá" not in sabores
        assert "Salsa de arequipe" not in toppings
        assert len(sabores) == 3
        assert len(toppings) == 3


# (presentacion_id, sabor_ids, topping_ids, precio esperado)
# Son exactamente los casos de test_motor_precios.py, armados desde la base.
COTIZACIONES_DEL_PASO_2 = [
    pytest.param(1, [1], [], "6000", id="cono_simple"),
    pytest.param(1, [3], [], "8500", id="sabor_premium"),
    pytest.param(1, [1, 2], [], "9500", id="bola_adicional"),
    pytest.param(2, [1, 2], [2, 3, 1], "12500", id="toppings_mas_caros_gratis"),
    pytest.param(2, [1, 2], [1, 3, 2], "12500", id="orden_de_toppings"),
    pytest.param(2, [1, 2, 3], [2, 3, 1], "18500", id="helado_completo"),
]


class TestCotizarConTarifasDeLaBase:
    """El motor de precios, sin cambios, alimentado desde la base de datos."""

    @pytest.mark.parametrize(
        "presentacion_id, sabor_ids, topping_ids, esperado", COTIZACIONES_DEL_PASO_2
    )
    def test_las_cuentas_del_paso_2_se_mantienen(
        self, sesion, presentacion_id, sabor_ids, topping_ids, esperado
    ):
        catalogo, tarifas = _repositorios(sesion)
        helado = Helado(
            presentacion=catalogo.obtener_presentacion(presentacion_id),
            sabores=[catalogo.obtener_sabor(i) for i in sabor_ids],
            toppings=[catalogo.obtener_topping(i) for i in topping_ids],
        )
        motor = MotorDePrecios(precio_bola_adicional=tarifas.precio_bola_adicional())

        assert motor.cotizar(helado) == Decimal(esperado)


class TestTarifasModificablesEnLaBase:
    """Cambiar una tarifa en la base cambia el precio sin tocar el codigo."""

    def test_subir_la_bola_adicional_persiste_y_cambia_el_total(
        self, fabrica_sesiones
    ):
        with fabrica_sesiones() as sesion:
            _, tarifas = _repositorios(sesion)
            tarifas.guardar_precio_bola_adicional(Decimal("4000"))

        with fabrica_sesiones() as sesion:
            catalogo, tarifas = _repositorios(sesion)
            helado = Helado(
                presentacion=catalogo.obtener_presentacion(1),
                sabores=[catalogo.obtener_sabor(1), catalogo.obtener_sabor(2)],
            )
            motor = MotorDePrecios(tarifas.precio_bola_adicional())

            assert motor.cotizar(helado) == Decimal("10000")

    def test_guardar_un_sabor_persiste_sus_cambios(self, fabrica_sesiones, vainilla):
        from dataclasses import replace

        with fabrica_sesiones() as sesion:
            catalogo, _ = _repositorios(sesion)
            catalogo.guardar_sabor(replace(vainilla, disponible=False))

        with fabrica_sesiones() as sesion:
            catalogo, _ = _repositorios(sesion)

            assert catalogo.obtener_sabor(1).disponible is False

    def test_guardar_precios_del_catalogo_persiste(
        self, fabrica_sesiones, cono_sencillo, brownie, pistacho
    ):
        from dataclasses import replace

        with fabrica_sesiones() as sesion:
            catalogo, _ = _repositorios(sesion)
            catalogo.guardar_presentacion(replace(cono_sencillo, precio_base=Decimal("6500")))
            catalogo.guardar_topping(replace(brownie, precio=Decimal("3800")))
            catalogo.guardar_sabor(replace(pistacho, recargo=Decimal("2750.50")))

        with fabrica_sesiones() as sesion:
            catalogo, _ = _repositorios(sesion)

            assert catalogo.obtener_presentacion(1).precio_base == Decimal("6500")
            assert catalogo.obtener_topping(2).precio == Decimal("3800")
            assert catalogo.obtener_sabor(3).recargo == Decimal("2750.50")


class TestAgregarAlCatalogo:
    def test_agregar_un_sabor_le_asigna_el_siguiente_id_y_persiste(self, fabrica_sesiones):
        from app.dominio import CategoriaSabor

        with fabrica_sesiones() as sesion:
            catalogo, _ = _repositorios(sesion)
            nuevo = catalogo.agregar_sabor("Mango biche", CategoriaSabor.PREMIUM, Decimal("1800"), True)

        with fabrica_sesiones() as sesion:
            catalogo, _ = _repositorios(sesion)
            guardado = catalogo.obtener_sabor(nuevo.id)

        assert nuevo.id == 5
        assert guardado == nuevo
        assert guardado.recargo == Decimal("1800")

    def test_agregar_un_topping_le_asigna_el_siguiente_id_y_persiste(self, fabrica_sesiones):
        with fabrica_sesiones() as sesion:
            catalogo, _ = _repositorios(sesion)
            nuevo = catalogo.agregar_topping("Coco rallado", Decimal("1200"), False)

        with fabrica_sesiones() as sesion:
            catalogo, _ = _repositorios(sesion)
            guardado = catalogo.obtener_topping(nuevo.id)

        assert nuevo.id == 5
        assert guardado.nombre == "Coco rallado"
        assert guardado.disponible is False
