"""Traduccion de errores de dominio a respuestas HTTP.

El dominio lanza excepciones de negocio sin saber que existe HTTP. Este modulo
es el unico lugar donde se decide que codigo de estado le corresponde a cada
una. Si manana la API cambiara de protocolo, el dominio no se enteraria.
"""

from __future__ import annotations

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.dominio import (
    ErrorDeDominio,
    ExcedeMaximoDeBolas,
    HeladoSinSabores,
    NoEncontrado,
    NombreDuplicado,
    SaborNoDisponible,
    ToppingNoDisponible,
    TransicionDeEstadoInvalida,
)

# El orden importa: se usa el primer tipo que coincida con la excepcion.
CODIGOS_HTTP: list[tuple[type[ErrorDeDominio], int]] = [
    # Se pidio algo que no existe.
    (NoEncontrado, 404),
    # La peticion es valida, pero choca con el estado actual del catalogo.
    (SaborNoDisponible, 409),
    (ToppingNoDisponible, 409),
    (TransicionDeEstadoInvalida, 409),
    (NombreDuplicado, 409),
    # La peticion esta bien formada, pero el helado viola una regla de negocio.
    (HeladoSinSabores, 422),
    (ExcedeMaximoDeBolas, 422),
]

CODIGO_POR_DEFECTO = 400


def codigo_http(error: ErrorDeDominio) -> int:
    """El codigo de estado HTTP que le corresponde a un error de dominio."""
    for tipo, codigo in CODIGOS_HTTP:
        if isinstance(error, tipo):
            return codigo
    return CODIGO_POR_DEFECTO


async def _responder_error_de_dominio(_: Request, error: ErrorDeDominio) -> JSONResponse:
    """Convierte la excepcion en un JSON con el mensaje y el nombre del error."""
    return JSONResponse(
        status_code=codigo_http(error),
        content={"detail": str(error), "codigo": type(error).__name__},
    )


def registrar_manejadores(app: FastAPI) -> None:
    """Conecta la traduccion de errores a la aplicacion."""
    app.add_exception_handler(ErrorDeDominio, _responder_error_de_dominio)
