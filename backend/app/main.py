"""Punto de entrada y raiz de composicion de la aplicacion.

Este es el unico modulo que conoce las cuatro capas a la vez: crea la conexion
de infraestructura, arma los repositorios concretos y se los entrega a la
presentacion detras de las interfaces del dominio.

Para levantar el servidor, desde la carpeta backend/:

    uvicorn app.main:app --reload

El sitio web queda en http://127.0.0.1:8000/ y el contrato de la API en /docs.

La base de datos se toma de la variable de entorno HELARTE_BD_URL; si no esta
definida se usa un archivo SQLite local, `helarte.db`.
"""

from __future__ import annotations

import os
from collections.abc import AsyncIterator, Iterator
from contextlib import asynccontextmanager, contextmanager

from fastapi import FastAPI

from app import __version__
from app.aplicacion.casos_de_uso import Repositorios
from app.infraestructura.base_de_datos import (
    crear_engine,
    crear_fabrica_sesiones,
    crear_tablas,
)
from app.infraestructura.datos_ejemplo import sembrar_datos_de_ejemplo
from app.infraestructura.repositorios_sql import (
    RepositorioCatalogoSQL,
    RepositorioPedidosSQL,
    RepositorioTarifasSQL,
)
from app.presentacion.api import router
from app.presentacion.errores_http import registrar_manejadores
from app.presentacion.web import registrar_sitio_web

URL_POR_DEFECTO = "sqlite:///./helarte.db"


def crear_aplicacion(url_bd: str | None = None) -> FastAPI:
    """Construye la aplicacion FastAPI conectada a la base indicada.

    Al arrancar crea las tablas que falten y siembra los datos de ejemplo si la
    base esta vacia. Las pruebas la llaman con `sqlite://` (base en memoria).
    """
    engine = crear_engine(url_bd or os.environ.get("HELARTE_BD_URL", URL_POR_DEFECTO))
    fabrica_sesiones = crear_fabrica_sesiones(engine)

    @contextmanager
    def abrir_repositorios() -> Iterator[Repositorios]:
        """Una sesion por peticion, compartida por los tres repositorios."""
        with fabrica_sesiones() as sesion:
            yield Repositorios(
                catalogo=RepositorioCatalogoSQL(sesion),
                tarifas=RepositorioTarifasSQL(sesion),
                pedidos=RepositorioPedidosSQL(sesion),
            )

    @asynccontextmanager
    async def ciclo_de_vida(_: FastAPI) -> AsyncIterator[None]:
        """Prepara la base al arrancar y libera las conexiones al apagar."""
        crear_tablas(engine)
        with fabrica_sesiones() as sesion:
            sembrar_datos_de_ejemplo(sesion)
        yield
        engine.dispose()

    aplicacion = FastAPI(
        title="Helarte API",
        version=__version__,
        description=(
            "Contrato unico entre el sitio web, la aplicacion de escritorio y la "
            "aplicacion movil. Ningun cliente calcula precios: todos los piden aqui."
        ),
        lifespan=ciclo_de_vida,
    )
    aplicacion.state.abrir_repositorios = abrir_repositorios
    aplicacion.include_router(router)
    registrar_sitio_web(aplicacion)
    registrar_manejadores(aplicacion)
    return aplicacion


app = crear_aplicacion()
