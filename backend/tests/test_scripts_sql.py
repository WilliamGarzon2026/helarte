"""Los scripts SQL de scripts/ salen de los modelos y levantan una base usable.

Si alguien cambia un modelo ORM o los datos de ejemplo y no regenera los
scripts, la primera prueba falla y dice como regenerarlos.
"""

import sqlite3
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.infraestructura.scripts_sql import (
    ARCHIVOS,
    datos_de_ejemplo,
    esquema,
)
from app.main import crear_aplicacion

CARPETA_SCRIPTS = Path(__file__).resolve().parents[2] / "scripts"


@pytest.mark.parametrize("nombre", sorted(ARCHIVOS))
def test_el_script_del_repositorio_coincide_con_los_modelos(nombre):
    archivo = CARPETA_SCRIPTS / nombre
    assert archivo.exists(), f"Falta {archivo}"
    esperado = ARCHIVOS[nombre]()
    assert archivo.read_text(encoding="utf-8") == esperado, (
        f"{nombre} esta desactualizado. Regeneralo desde backend/ con: "
        "python -m app.infraestructura.scripts_sql"
    )


def test_el_esquema_sqlite_crea_todas_las_tablas():
    con = sqlite3.connect(":memory:")
    con.executescript(esquema("sqlite"))
    tablas = {f for (f,) in con.execute("SELECT name FROM sqlite_master WHERE type='table'")}
    assert tablas == {
        "presentaciones",
        "sabores",
        "toppings",
        "tarifas",
        "pedidos",
        "helados",
        "lineas_pedido",
        "helado_sabores",
        "helado_toppings",
    }


def test_el_esquema_postgresql_usa_tipos_de_postgresql():
    ddl = esquema("postgresql")
    assert "SERIAL" in ddl
    assert "NUMERIC(12, 2)" in ddl
    assert "TIMESTAMP WITHOUT TIME ZONE" in ddl


def test_los_datos_no_fijan_ids_autoincrementales():
    """Sin ids explicitos, la secuencia de PostgreSQL queda bien posicionada."""
    datos = datos_de_ejemplo()
    assert "INSERT INTO sabores (nombre, categoria, recargo, disponible)" in datos
    assert "(id," not in datos


@pytest.fixture
def base_desde_scripts(tmp_path) -> str:
    """Una base SQLite creada solo con los dos scripts, sin SQLAlchemy."""
    ruta = tmp_path / "desde_scripts.db"
    con = sqlite3.connect(ruta)
    con.executescript((CARPETA_SCRIPTS / "esquema_sqlite.sql").read_text(encoding="utf-8"))
    con.executescript((CARPETA_SCRIPTS / "datos_ejemplo.sql").read_text(encoding="utf-8"))
    con.close()
    return f"sqlite:///{ruta.as_posix()}"


class TestBaseCreadaConLosScripts:
    def test_la_api_lee_el_catalogo_completo(self, base_desde_scripts):
        with TestClient(crear_aplicacion(base_desde_scripts)) as cliente:
            presentaciones = cliente.get("/api/presentaciones").json()
            sabores = cliente.get("/api/sabores").json()
            toppings = cliente.get("/api/toppings").json()
            tarifas = cliente.get("/api/tarifas").json()

        assert [(p["id"], p["nombre"], p["precio_base"]) for p in presentaciones] == [
            (1, "Cono sencillo", 6000),
            (2, "Vaso doble", 11000),
        ]
        assert [(s["id"], s["nombre"], s["disponible"]) for s in sabores] == [
            (1, "Vainilla", True),
            (2, "Chocolate", True),
            (3, "Pistacho", True),
            (4, "Maracuyá", False),
        ]
        assert sabores[2]["categoria"] == "premium"
        assert sabores[2]["recargo"] == 2500
        assert len(toppings) == 4
        assert tarifas["precio_bola_adicional"] == 3500

    def test_cotiza_y_registra_pedidos(self, base_desde_scripts):
        with TestClient(crear_aplicacion(base_desde_scripts)) as cliente:
            cotizacion = cliente.post(
                "/api/cotizar", json={"presentacion_id": 1, "sabores": [3], "toppings": [1]}
            )
            pedido = cliente.post(
                "/api/pedidos",
                json={"lineas": [{"presentacion_id": 2, "sabores": [1, 2], "toppings": []}]},
            )
            avance = cliente.patch(f"/api/pedidos/{pedido.json()['codigo']}")

        assert cotizacion.json() == {"precio": 10000}
        assert pedido.status_code == 201
        assert pedido.json()["codigo"] == "H-0001"
        assert avance.json()["estado"] == "en_preparacion"

    def test_arrancar_la_api_no_duplica_los_datos(self, base_desde_scripts):
        with TestClient(crear_aplicacion(base_desde_scripts)) as cliente:
            assert len(cliente.get("/api/presentaciones").json()) == 2
        with TestClient(crear_aplicacion(base_desde_scripts)) as cliente:
            assert len(cliente.get("/api/presentaciones").json()) == 2
