"""Conexion a la base de datos.

SQLite en desarrollo y en las pruebas; PostgreSQL es posible cambiando solo la
URL, porque nada fuera de esta carpeta sabe con que motor se esta hablando.
"""

from __future__ import annotations

from sqlalchemy import Engine, create_engine
from sqlalchemy.orm import Session, sessionmaker
from sqlalchemy.pool import StaticPool

from .modelos_orm import Base


def crear_engine(url: str) -> Engine:
    """Crea el engine de SQLAlchemy para la URL dada.

    Con SQLite en memoria (`sqlite://`) se usa StaticPool para que todas las
    sesiones compartan una unica conexion: de lo contrario cada conexion veria
    una base vacia distinta. `check_same_thread` se desactiva porque FastAPI
    atiende las peticiones en hilos distintos del que creo la conexion.
    """
    if url.startswith("sqlite"):
        opciones: dict = {"connect_args": {"check_same_thread": False}}
        if url in ("sqlite://", "sqlite:///:memory:"):
            opciones["poolclass"] = StaticPool
        return create_engine(url, **opciones)
    return create_engine(url)


def crear_tablas(engine: Engine) -> None:
    """Crea las tablas que falten. No borra ni altera las que ya existen."""
    Base.metadata.create_all(engine)


def crear_fabrica_sesiones(engine: Engine) -> sessionmaker[Session]:
    """Devuelve la fabrica con la que se abre una sesion por unidad de trabajo."""
    return sessionmaker(bind=engine, expire_on_commit=False)
