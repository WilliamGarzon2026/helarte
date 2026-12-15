"""Pruebas del paso 5: el sitio web.

La carta se arma en el servidor con Jinja2 a partir de los casos de uso, asi
que un sabor agotado no llega nunca al HTML. El precio en vivo lo calcula el
servidor: el JavaScript solo pregunta a /api/cotizar y muestra la respuesta.
"""

import json
import re

import pytest


def _catalogo_embebido(html: str) -> dict:
    """El JSON que la plantilla deja en la pagina para el armador."""
    coincidencia = re.search(
        r'<script id="catalogo" type="application/json">(.*?)</script>', html, re.S
    )
    assert coincidencia, "La pagina no trae el catalogo para el armador"
    return json.loads(coincidencia.group(1))


class TestCarta:
    def test_la_pagina_principal_responde_html(self, cliente):
        respuesta = cliente.get("/")

        assert respuesta.status_code == 200
        assert respuesta.headers["content-type"].startswith("text/html")
        assert '<html lang="es">' in respuesta.text

    def test_un_sabor_creado_por_el_administrador_aparece_en_la_carta(self, cliente):
        cliente.post("/api/sabores", json={"nombre": "Mango biche", "categoria": "premium", "recargo": 1800})

        assert "Mango biche" in cliente.get("/").text

    def test_muestra_presentaciones_sabores_y_toppings_disponibles(self, cliente):
        html = cliente.get("/").text

        for nombre in [
            "Cono sencillo",
            "Vaso doble",
            "Vainilla",
            "Chocolate",
            "Pistacho",
            "Chispas de colores",
            "Trozos de brownie",
            "Fresa en trozos",
        ]:
            assert nombre in html

    def test_los_agotados_no_aparecen_en_la_carta(self, cliente):
        html = cliente.get("/").text

        assert "Maracuyá" not in html
        assert "Salsa de arequipe" not in html

    def test_agotar_un_sabor_lo_retira_de_la_carta(self, cliente):
        cliente.patch("/api/sabores/2", json={"disponible": False})

        html = cliente.get("/").text

        assert "Chocolate" not in html

    def test_reponer_un_sabor_lo_devuelve_a_la_carta(self, cliente):
        cliente.patch("/api/sabores/4", json={"disponible": True})

        assert "Maracuyá" in cliente.get("/").text

    def test_los_precios_se_muestran_en_pesos(self, cliente):
        html = cliente.get("/").text

        assert "$6.000" in html  # base del cono
        assert "$2.500" in html  # recargo del pistacho
        assert "$11.000" in html  # base del vaso

    def test_un_cambio_de_tarifa_se_refleja_al_recargar(self, cliente):
        cliente.put("/api/tarifas", json={"presentaciones": [{"id": 1, "precio_base": 6800}]})

        assert "$6.800" in cliente.get("/").text


class TestDatosParaElArmador:
    def test_el_catalogo_embebido_solo_trae_disponibles(self, cliente):
        catalogo = _catalogo_embebido(cliente.get("/").text)

        assert [s["nombre"] for s in catalogo["sabores"]] == ["Vainilla", "Chocolate", "Pistacho"]
        assert len(catalogo["toppings"]) == 3
        assert [p["id"] for p in catalogo["presentaciones"]] == [1, 2]

    def test_el_catalogo_embebido_no_trae_la_tarifa_de_bola_adicional(self, cliente):
        # El cliente no necesita las tarifas generales: no calcula precios.
        catalogo = _catalogo_embebido(cliente.get("/").text)

        assert "precio_bola_adicional" not in catalogo


class TestRecursosEstaticos:
    def test_la_pagina_enlaza_su_hoja_de_estilos_y_su_script(self, cliente):
        html = cliente.get("/").text

        assert "/estaticos/css/helarte.css" in html
        assert "/estaticos/js/armador.js" in html

    @pytest.mark.parametrize(
        "ruta, tipo",
        [
            ("/estaticos/css/helarte.css", "text/css"),
            ("/estaticos/js/armador.js", "javascript"),
        ],
    )
    def test_se_sirven_los_estaticos(self, cliente, ruta, tipo):
        respuesta = cliente.get(ruta)

        assert respuesta.status_code == 200
        assert tipo in respuesta.headers["content-type"]

    def test_el_script_pide_el_precio_al_servidor(self, cliente):
        script = cliente.get("/estaticos/js/armador.js").text

        assert "/api/cotizar" in script
        assert "/api/pedidos" in script
        assert "fetch(" in script


def test_la_pagina_no_aparece_en_el_contrato_de_la_api(cliente):
    # /docs es el contrato de los clientes Java y Kotlin; el HTML no es parte de el.
    assert "/" not in cliente.get("/openapi.json").json()["paths"]
