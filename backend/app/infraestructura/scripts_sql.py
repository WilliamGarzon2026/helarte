"""Genera los scripts SQL de la carpeta scripts/ a partir de los modelos.

La aplicacion crea su esquema en tiempo de ejecucion con SQLAlchemy; estos
scripts son la misma definicion escrita como SQL, para crear la base sin
Python o para revisarla. Se generan, no se escriben a mano: asi no pueden
desincronizarse de los modelos, y `tests/test_scripts_sql.py` falla si alguien
olvida regenerarlos.

Para regenerarlos, desde backend/:

    python -m app.infraestructura.scripts_sql
"""

from __future__ import annotations

from collections.abc import Callable
from decimal import Decimal
from pathlib import Path

from sqlalchemy import Table, select
from sqlalchemy.dialects import postgresql, sqlite
from sqlalchemy.schema import CreateIndex, CreateTable

from .base_de_datos import crear_engine, crear_fabrica_sesiones, crear_tablas
from .datos_ejemplo import sembrar_datos_de_ejemplo
from .modelos_orm import Base, PresentacionORM, SaborORM, TarifaORM, ToppingORM

_DIALECTOS = {"sqlite": sqlite.dialect(), "postgresql": postgresql.dialect()}

# Tablas con datos de ejemplo, en orden de insercion. Los pedidos arrancan vacios.
_TABLAS_DE_CATALOGO: list[Table] = [
    PresentacionORM.__table__,
    SaborORM.__table__,
    ToppingORM.__table__,
    TarifaORM.__table__,
]

_AVISO = (
    "-- Generado por app/infraestructura/scripts_sql.py a partir de los modelos\n"
    "-- SQLAlchemy. No lo edites a mano: regeneralo desde backend/ con\n"
    "--     python -m app.infraestructura.scripts_sql\n"
)


def esquema(dialecto: str) -> str:
    """DDL completo (tablas e indices) para 'sqlite' o 'postgresql'."""
    motor = _DIALECTOS[dialecto]
    titulo = {"sqlite": "SQLite", "postgresql": "PostgreSQL"}[dialecto]
    partes = [f"-- Helarte: esquema de la base de datos para {titulo}.\n{_AVISO}"]
    for tabla in Base.metadata.sorted_tables:
        sentencias = [str(CreateTable(tabla).compile(dialect=motor)).strip()]
        for indice in sorted(tabla.indexes, key=lambda i: i.name or ""):
            sentencias.append(str(CreateIndex(indice).compile(dialect=motor)).strip())
        partes.append(";\n\n".join(sentencias) + ";\n")
    # SQLAlchemy deja un espacio tras cada coma de columna: se recorta.
    return "\n".join(linea.rstrip() for linea in "\n".join(partes).split("\n"))


def datos_de_ejemplo() -> str:
    """INSERT del catalogo y las tarifas que siembra la aplicacion.

    Los valores se leen de una base en memoria sembrada con
    `sembrar_datos_de_ejemplo`, la misma funcion que usa la aplicacion al
    arrancar. Las columnas de id autoincremental se omiten: en una base nueva
    toman 1, 2, 3... en el mismo orden, y en PostgreSQL la secuencia queda
    lista para los registros que se creen despues. El SQL es valido en SQLite
    y en PostgreSQL.
    """
    engine = crear_engine("sqlite://")
    crear_tablas(engine)
    fabrica = crear_fabrica_sesiones(engine)
    with fabrica() as sesion:
        sembrar_datos_de_ejemplo(sesion)

    partes = [f"-- Helarte: catalogo y tarifas de ejemplo (SQLite y PostgreSQL).\n{_AVISO}"]
    partes.append("-- Ejecutar sobre una base recien creada con el script de esquema.\n")
    with engine.connect() as conexion:
        for tabla in _TABLAS_DE_CATALOGO:
            autoincremental = tabla.autoincrement_column
            columnas = [c for c in tabla.columns if c is not autoincremental]
            consulta = select(tabla).order_by(*tabla.primary_key.columns)
            filas = conexion.execute(consulta).mappings().all()
            if autoincremental is not None:
                ids = [fila[autoincremental.name] for fila in filas]
                if ids != list(range(1, len(ids) + 1)):
                    raise ValueError(
                        f"Los ids de {tabla.name} no son 1..n: {ids}. Omitirlos "
                        "cambiaria las referencias."
                    )
            nombres = ", ".join(c.name for c in columnas)
            valores = ",\n".join(
                "  (" + ", ".join(_literal(fila[c.name]) for c in columnas) + ")" for fila in filas
            )
            partes.append(f"INSERT INTO {tabla.name} ({nombres}) VALUES\n{valores};\n")
    engine.dispose()
    return "\n".join(partes)


def _literal(valor: object) -> str:
    """Un valor como literal SQL comun a SQLite y PostgreSQL."""
    if valor is None:
        return "NULL"
    if isinstance(valor, bool):
        return "TRUE" if valor else "FALSE"
    if isinstance(valor, int):
        return str(valor)
    if isinstance(valor, Decimal):
        # Entre comillas: en SQLite la columna es texto (ver Dinero) y en
        # PostgreSQL el literal se convierte a NUMERIC.
        return f"'{valor}'"
    texto = str(valor).replace("'", "''")
    return f"'{texto}'"


ARCHIVOS: dict[str, Callable[[], str]] = {
    "esquema_sqlite.sql": lambda: esquema("sqlite"),
    "esquema_postgresql.sql": lambda: esquema("postgresql"),
    "datos_ejemplo.sql": datos_de_ejemplo,
}


def escribir(carpeta: Path) -> list[Path]:
    """Escribe los tres scripts en la carpeta y devuelve sus rutas."""
    carpeta.mkdir(parents=True, exist_ok=True)
    escritos = []
    for nombre, generar in ARCHIVOS.items():
        ruta = carpeta / nombre
        ruta.write_text(generar(), encoding="utf-8", newline="\n")
        escritos.append(ruta)
    return escritos


if __name__ == "__main__":
    destino = Path(__file__).resolve().parents[3] / "scripts"
    for ruta in escribir(destino):
        print(f"Escrito {ruta}")
