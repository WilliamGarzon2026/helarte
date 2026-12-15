"""Pruebas de integracion del paso 4: catalogo y cotizacion por HTTP.

Recorren la aplicacion completa (router, caso de uso, motor de precios,
repositorio y base en memoria) con el TestClient de FastAPI. Los precios
esperados son otra vez los del paso 2: si alguna capa de arriba altera una
cuenta, estas pruebas lo delatan.
"""

import pytest


class TestCatalogo:
    def test_lista_las_presentaciones(self, cliente):
        respuesta = cliente.get("/api/presentaciones")

        assert respuesta.status_code == 200
        assert respuesta.json() == [
            {
                "id": 1,
                "nombre": "Cono sencillo",
                "precio_base": 6000,
                "bolas_incluidas": 1,
                "toppings_incluidos": 0,
                "max_bolas": 2,
            },
            {
                "id": 2,
                "nombre": "Vaso doble",
                "precio_base": 11000,
                "bolas_incluidas": 2,
                "toppings_incluidos": 2,
                "max_bolas": 4,
            },
        ]

    def test_lista_todos_los_sabores_con_su_disponibilidad(self, cliente):
        respuesta = cliente.get("/api/sabores")

        assert respuesta.status_code == 200
        sabores = respuesta.json()
        assert len(sabores) == 4
        assert sabores[2] == {
            "id": 3,
            "nombre": "Pistacho",
            "categoria": "premium",
            "recargo": 2500,
            "disponible": True,
        }
        assert sabores[3]["disponible"] is False

    def test_filtra_sabores_disponibles(self, cliente):
        respuesta = cliente.get("/api/sabores", params={"solo_disponibles": True})

        assert [s["nombre"] for s in respuesta.json()] == [
            "Vainilla",
            "Chocolate",
            "Pistacho",
        ]

    def test_lista_toppings_y_filtra_disponibles(self, cliente):
        todos = cliente.get("/api/toppings").json()
        disponibles = cliente.get("/api/toppings", params={"solo_disponibles": True}).json()

        assert todos[1] == {
            "id": 2,
            "nombre": "Trozos de brownie",
            "precio": 3500,
            "disponible": True,
        }
        assert len(todos) == 4
        assert "Salsa de arequipe" not in [t["nombre"] for t in disponibles]


class TestCotizar:
    @pytest.mark.parametrize(
        "presentacion_id, sabores, toppings, esperado",
        [
            pytest.param(1, [1], [], 6000, id="cono_simple"),
            pytest.param(1, [3], [], 8500, id="sabor_premium"),
            pytest.param(1, [1, 2], [], 9500, id="bola_adicional"),
            pytest.param(2, [1, 2], [2, 3, 1], 12500, id="toppings_mas_caros_gratis"),
            pytest.param(2, [1, 2, 3], [2, 3, 1], 18500, id="helado_completo"),
            pytest.param(1, [1, 1], [], 9500, id="dos_bolas_del_mismo_sabor"),
        ],
    )
    def test_cotiza_con_las_reglas_del_motor(
        self, cliente, presentacion_id, sabores, toppings, esperado
    ):
        respuesta = cliente.post(
            "/api/cotizar",
            json={
                "presentacion_id": presentacion_id,
                "sabores": sabores,
                "toppings": toppings,
            },
        )

        assert respuesta.status_code == 200
        assert respuesta.json() == {"precio": esperado}

    def test_los_toppings_son_opcionales(self, cliente):
        respuesta = cliente.post("/api/cotizar", json={"presentacion_id": 1, "sabores": [1]})

        assert respuesta.json() == {"precio": 6000}


class TestErroresDeDominioComoHTTP:
    """La capa de presentacion traduce cada ErrorDeDominio a un codigo HTTP."""

    def test_sabor_agotado_es_409(self, cliente):
        respuesta = cliente.post("/api/cotizar", json={"presentacion_id": 1, "sabores": [4]})

        assert respuesta.status_code == 409
        assert respuesta.json()["codigo"] == "SaborNoDisponible"
        assert respuesta.json()["detail"] == "El sabor 'Maracuyá' no está disponible"

    def test_topping_agotado_es_409(self, cliente):
        respuesta = cliente.post(
            "/api/cotizar",
            json={"presentacion_id": 2, "sabores": [1], "toppings": [4]},
        )

        assert respuesta.status_code == 409
        assert respuesta.json()["codigo"] == "ToppingNoDisponible"
        assert respuesta.json()["detail"] == "El topping 'Salsa de arequipe' no está disponible"

    def test_exceder_el_maximo_de_bolas_es_422(self, cliente):
        respuesta = cliente.post(
            "/api/cotizar", json={"presentacion_id": 1, "sabores": [1, 2, 3]}
        )

        assert respuesta.status_code == 422
        assert respuesta.json()["codigo"] == "ExcedeMaximoDeBolas"
        assert respuesta.json()["detail"] == "Se pidieron 3 bolas y el máximo de la presentación es 2"

    def test_helado_sin_sabores_es_422(self, cliente):
        respuesta = cliente.post("/api/cotizar", json={"presentacion_id": 1, "sabores": []})

        assert respuesta.status_code == 422
        assert respuesta.json()["codigo"] == "HeladoSinSabores"

    @pytest.mark.parametrize(
        "cuerpo",
        [
            pytest.param({"presentacion_id": 99, "sabores": [1]}, id="presentacion"),
            pytest.param({"presentacion_id": 1, "sabores": [99]}, id="sabor"),
            pytest.param({"presentacion_id": 2, "sabores": [1], "toppings": [99]}, id="topping"),
        ],
    )
    def test_un_id_inexistente_es_404(self, cliente, cuerpo):
        respuesta = cliente.post("/api/cotizar", json=cuerpo)

        assert respuesta.status_code == 404
        assert respuesta.json()["codigo"] == "NoEncontrado"

    def test_el_mensaje_de_presentacion_inexistente_lleva_tilde(self, cliente):
        respuesta = cliente.post("/api/cotizar", json={"presentacion_id": 99, "sabores": [1]})

        assert respuesta.json()["detail"] == "No existe presentación con identificador '99'"

    def test_un_cuerpo_mal_formado_es_422_de_validacion(self, cliente):
        respuesta = cliente.post("/api/cotizar", json={"sabores": "vainilla"})

        assert respuesta.status_code == 422


class TestContrato:
    def test_openapi_publica_los_endpoints_del_catalogo(self, cliente):
        rutas = cliente.get("/openapi.json").json()["paths"]

        assert "get" in rutas["/api/presentaciones"]
        assert "get" in rutas["/api/sabores"]
        assert "get" in rutas["/api/toppings"]
        assert "post" in rutas["/api/cotizar"]

    def test_docs_responde(self, cliente):
        assert cliente.get("/docs").status_code == 200
