"""Guardas de la regla de dependencia entre capas.

presentacion -> aplicacion -> dominio; infraestructura implementa el dominio.
Solo app/main.py, la raiz de composicion, puede conocer todas las capas.
Estas pruebas pasan desde el dia uno: su trabajo es fallar si alguien rompe
la regla mas adelante.
"""

import ast
from pathlib import Path

import pytest

CARPETA_APP = Path(__file__).resolve().parent.parent / "app"

PROHIBIDOS = {
    "aplicacion": {"sqlalchemy", "fastapi", "starlette", "app.infraestructura", "app.presentacion"},
    "presentacion": {"sqlalchemy", "app.infraestructura"},
    "infraestructura": {"fastapi", "starlette", "app.presentacion", "app.aplicacion"},
}


def _importaciones(archivo: Path) -> list[str]:
    arbol = ast.parse(archivo.read_text(encoding="utf-8"))
    modulos = []
    for nodo in ast.walk(arbol):
        if isinstance(nodo, ast.Import):
            modulos += [alias.name for alias in nodo.names]
        elif isinstance(nodo, ast.ImportFrom) and nodo.module and nodo.level == 0:
            modulos.append(nodo.module)
    return modulos


@pytest.mark.parametrize("capa", sorted(PROHIBIDOS))
def test_la_capa_no_importa_lo_que_no_le_corresponde(capa):
    infracciones = [
        f"{archivo.name}: {modulo}"
        for archivo in (CARPETA_APP / capa).glob("*.py")
        for modulo in _importaciones(archivo)
        if any(modulo == p or modulo.startswith(p + ".") for p in PROHIBIDOS[capa])
    ]

    assert infracciones == []
