"""El sitio web del cliente: la carta y el armador de helados.

La pagina se arma en el servidor con Jinja2 usando los mismos casos de uso que
la API, asi que la carta solo contiene lo que esta disponible: un sabor
agotado no llega nunca al HTML. Del precio en vivo se encarga
`estaticos/js/armador.js`, que no calcula nada: le pregunta a /api/cotizar.
"""

from __future__ import annotations

from decimal import Decimal
from pathlib import Path

from fastapi import APIRouter, FastAPI, Request
from fastapi.responses import HTMLResponse
from fastapi.staticfiles import StaticFiles
from fastapi.templating import Jinja2Templates

from .dependencias import CatalogoDep
from .esquemas import PresentacionSalida, SaborSalida, ToppingSalida

CARPETA = Path(__file__).resolve().parent


def formato_pesos(valor: Decimal | int | float) -> str:
    """Formatea un valor en pesos colombianos: 6000 -> $6.000, 2750.5 -> $2.750,50."""
    cantidad = Decimal(str(valor)).quantize(Decimal("0.01"))
    entero, decimales = f"{cantidad:,.2f}".split(".")
    texto = "$" + entero.replace(",", ".")
    return texto if decimales == "00" else f"{texto},{decimales}"


plantillas = Jinja2Templates(directory=CARPETA / "plantillas")
plantillas.env.filters["pesos"] = formato_pesos

router_web = APIRouter(include_in_schema=False)


@router_web.get("/", response_class=HTMLResponse)
def carta(request: Request, catalogo: CatalogoDep):
    """La carta con lo disponible y el armador, con el catalogo embebido para el JS.

    El catalogo embebido usa los mismos esquemas que la API, asi el JavaScript
    recibe los datos con la misma forma que si los pidiera por HTTP. No incluye
    las tarifas generales: el navegador no las necesita porque no calcula.
    """
    presentaciones = [PresentacionSalida.model_validate(p) for p in catalogo.presentaciones()]
    sabores = [SaborSalida.model_validate(s) for s in catalogo.sabores(solo_disponibles=True)]
    toppings = [ToppingSalida.model_validate(t) for t in catalogo.toppings(solo_disponibles=True)]

    return plantillas.TemplateResponse(
        request,
        "carta.html",
        {
            "presentaciones": presentaciones,
            "sabores": sabores,
            "toppings": toppings,
            "catalogo_json": {
                "presentaciones": [p.model_dump(mode="json") for p in presentaciones],
                "sabores": [s.model_dump(mode="json") for s in sabores],
                "toppings": [t.model_dump(mode="json") for t in toppings],
            },
        },
    )


def registrar_sitio_web(app: FastAPI) -> None:
    """Agrega la pagina y los archivos estaticos (CSS y JS) a la aplicacion."""
    app.include_router(router_web)
    app.mount("/estaticos", StaticFiles(directory=CARPETA / "estaticos"), name="estaticos")
