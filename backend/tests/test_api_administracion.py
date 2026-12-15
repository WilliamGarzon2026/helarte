"""Pruebas de integracion del paso 4: administracion de disponibilidad y tarifas.

Aqui se demuestra, de punta a punta, el requerimiento que obliga al estilo
Cliente-Servidor: una tarifa cambiada por HTTP cambia la siguiente cotizacion
sin recompilar nada, y los pedidos ya hechos conservan su precio.
"""

import pytest

CONO_DOS_BOLAS = {"presentacion_id": 1, "sabores": [1, 2]}


def _cotizar(cliente, helado):
    return cliente.post("/api/cotizar", json=helado)


class TestDisponibilidadDeSabores:
    def test_marcar_un_sabor_agotado(self, cliente):
        respuesta = cliente.patch("/api/sabores/1", json={"disponible": False})

        assert respuesta.status_code == 200
        assert respuesta.json() == {
            "id": 1,
            "nombre": "Vainilla",
            "categoria": "estandar",
            "recargo": 0,
            "disponible": False,
        }

    def test_un_sabor_agotado_sale_de_la_carta_y_no_se_puede_cotizar(self, cliente):
        cliente.patch("/api/sabores/1", json={"disponible": False})

        carta = cliente.get("/api/sabores", params={"solo_disponibles": True}).json()
        cotizacion = _cotizar(cliente, {"presentacion_id": 1, "sabores": [1]})

        assert "Vainilla" not in [s["nombre"] for s in carta]
        assert cotizacion.status_code == 409

    def test_reponer_un_sabor_lo_devuelve_a_la_carta(self, cliente):
        cliente.patch("/api/sabores/4", json={"disponible": True})

        cotizacion = _cotizar(cliente, {"presentacion_id": 1, "sabores": [4]})

        assert cotizacion.json() == {"precio": 6000}

    def test_un_sabor_inexistente_es_404(self, cliente):
        respuesta = cliente.patch("/api/sabores/99", json={"disponible": False})

        assert respuesta.status_code == 404
        assert respuesta.json()["codigo"] == "NoEncontrado"

    def test_sin_el_campo_disponible_es_422(self, cliente):
        assert cliente.patch("/api/sabores/1", json={}).status_code == 422


class TestConsultarTarifas:
    def test_devuelve_todas_las_tarifas_vigentes(self, cliente):
        respuesta = cliente.get("/api/tarifas")

        assert respuesta.status_code == 200
        tarifas = respuesta.json()
        assert tarifas["precio_bola_adicional"] == 3500
        assert tarifas["presentaciones"][0] == {
            "id": 1,
            "nombre": "Cono sencillo",
            "precio_base": 6000,
        }
        assert tarifas["sabores"][2] == {"id": 3, "nombre": "Pistacho", "recargo": 2500}
        assert tarifas["toppings"][1] == {
            "id": 2,
            "nombre": "Trozos de brownie",
            "precio": 3500,
        }


class TestActualizarTarifas:
    def test_subir_la_bola_adicional_cambia_la_siguiente_cotizacion(self, cliente):
        assert _cotizar(cliente, CONO_DOS_BOLAS).json() == {"precio": 9500}

        respuesta = cliente.put("/api/tarifas", json={"precio_bola_adicional": 4000})

        assert respuesta.status_code == 200
        assert respuesta.json()["precio_bola_adicional"] == 4000
        assert _cotizar(cliente, CONO_DOS_BOLAS).json() == {"precio": 10000}

    def test_cambia_precios_de_presentaciones_sabores_y_toppings(self, cliente):
        cliente.put(
            "/api/tarifas",
            json={
                "precio_bola_adicional": 3500,
                "presentaciones": [{"id": 1, "precio_base": 6500}],
                "sabores": [{"id": 3, "recargo": 3000}],
                "toppings": [{"id": 1, "precio": 1800}],
            },
        )

        # 6500 de base + 3000 del pistacho + 1800 de chispas (el cono no incluye toppings)
        cotizacion = _cotizar(cliente, {"presentacion_id": 1, "sabores": [3], "toppings": [1]})

        assert cotizacion.json() == {"precio": 11300}

    def test_lo_que_no_se_menciona_no_cambia(self, cliente):
        cliente.put(
            "/api/tarifas",
            json={"precio_bola_adicional": 3500, "toppings": [{"id": 1, "precio": 1800}]},
        )

        tarifas = cliente.get("/api/tarifas").json()

        assert tarifas["toppings"][1]["precio"] == 3500
        assert tarifas["presentaciones"][1]["precio_base"] == 11000

    def test_sin_precio_bola_adicional_esa_tarifa_no_se_toca(self, cliente):
        # Un cliente con datos desactualizados que solo quiere cambiar un
        # topping no debe pisar la bola adicional que otro ya modifico.
        cliente.put("/api/tarifas", json={"precio_bola_adicional": 4200})

        respuesta = cliente.put("/api/tarifas", json={"toppings": [{"id": 1, "precio": 1800}]})

        assert respuesta.status_code == 200
        assert respuesta.json()["precio_bola_adicional"] == 4200
        assert respuesta.json()["toppings"][0]["precio"] == 1800

    def test_un_cuerpo_vacio_no_cambia_nada(self, cliente):
        antes = cliente.get("/api/tarifas").json()

        respuesta = cliente.put("/api/tarifas", json={})

        assert respuesta.status_code == 200
        assert respuesta.json() == antes

    def test_un_pedido_ya_hecho_conserva_su_precio(self, cliente):
        cliente.post("/api/pedidos", json={"lineas": [CONO_DOS_BOLAS]})

        cliente.put(
            "/api/tarifas",
            json={
                "precio_bola_adicional": 5000,
                "presentaciones": [{"id": 1, "precio_base": 8000}],
            },
        )

        pedido = cliente.get("/api/pedidos").json()[0]
        assert pedido["total"] == 9500
        assert _cotizar(cliente, CONO_DOS_BOLAS).json() == {"precio": 13000}

    def test_un_precio_negativo_es_422(self, cliente):
        respuesta = cliente.put(
            "/api/tarifas",
            json={"precio_bola_adicional": 3500, "toppings": [{"id": 1, "precio": -1}]},
        )

        assert respuesta.status_code == 422

    def test_un_id_inexistente_es_404_y_no_cambia_nada(self, cliente):
        respuesta = cliente.put(
            "/api/tarifas",
            json={
                "precio_bola_adicional": 9999,
                "presentaciones": [{"id": 1, "precio_base": 1}],
                "sabores": [{"id": 99, "recargo": 0}],
            },
        )

        tarifas = cliente.get("/api/tarifas").json()
        assert respuesta.status_code == 404
        assert tarifas["precio_bola_adicional"] == 3500
        assert tarifas["presentaciones"][0]["precio_base"] == 6000


def test_openapi_publica_los_endpoints_de_administracion(cliente):
    rutas = cliente.get("/openapi.json").json()["paths"]

    assert "patch" in rutas["/api/sabores/{id}"]
    assert {"get", "put"} <= set(rutas["/api/tarifas"])


class TestCrearSaboresYToppings:
    """El administrador amplia el catalogo sin tocar la base a mano."""

    def test_crear_un_sabor_premium(self, cliente):
        respuesta = cliente.post(
            "/api/sabores",
            json={"nombre": "Mango biche", "categoria": "premium", "recargo": 1800},
        )

        assert respuesta.status_code == 201
        assert respuesta.json() == {
            "id": 5,
            "nombre": "Mango biche",
            "categoria": "premium",
            "recargo": 1800,
            "disponible": True,
        }

    def test_el_sabor_nuevo_entra_a_la_carta_y_se_cotiza_con_su_recargo(self, cliente):
        cliente.post(
            "/api/sabores",
            json={"nombre": "Mango biche", "categoria": "premium", "recargo": 1800},
        )

        carta = cliente.get("/api/sabores", params={"solo_disponibles": True}).json()
        cotizacion = _cotizar(cliente, {"presentacion_id": 1, "sabores": [5]})

        assert "Mango biche" in [s["nombre"] for s in carta]
        assert cotizacion.json() == {"precio": 7800}

    def test_un_sabor_estandar_no_necesita_recargo(self, cliente):
        respuesta = cliente.post("/api/sabores", json={"nombre": "Coco", "categoria": "estandar"})

        assert respuesta.status_code == 201
        assert respuesta.json()["recargo"] == 0
        assert respuesta.json()["disponible"] is True

    def test_un_sabor_se_puede_crear_agotado(self, cliente):
        cliente.post(
            "/api/sabores",
            json={"nombre": "Lulo", "categoria": "estandar", "disponible": False},
        )

        carta = cliente.get("/api/sabores", params={"solo_disponibles": True}).json()
        todos = cliente.get("/api/sabores").json()

        assert "Lulo" not in [s["nombre"] for s in carta]
        assert "Lulo" in [s["nombre"] for s in todos]

    def test_el_nombre_se_guarda_sin_espacios_sobrantes(self, cliente):
        respuesta = cliente.post("/api/sabores", json={"nombre": "  Coco  ", "categoria": "estandar"})

        assert respuesta.json()["nombre"] == "Coco"

    @pytest.mark.parametrize("nombre", ["Vainilla", "vainilla", "  VAINILLA "])
    def test_un_sabor_con_nombre_repetido_es_409(self, cliente, nombre):
        respuesta = cliente.post("/api/sabores", json={"nombre": nombre, "categoria": "estandar"})

        assert respuesta.status_code == 409
        assert respuesta.json()["codigo"] == "NombreDuplicado"
        assert respuesta.json()["detail"] == "Ya existe un sabor llamado 'Vainilla'"
        assert len(cliente.get("/api/sabores").json()) == 4

    @pytest.mark.parametrize(
        "cuerpo",
        [
            {"nombre": "", "categoria": "estandar"},
            {"nombre": "   ", "categoria": "estandar"},
            {"nombre": "Coco", "categoria": "gourmet"},
            {"nombre": "Coco", "categoria": "premium", "recargo": -100},
            {"nombre": "x" * 81, "categoria": "estandar"},
            {"categoria": "estandar"},
        ],
    )
    def test_un_sabor_mal_formado_es_422(self, cliente, cuerpo):
        assert cliente.post("/api/sabores", json=cuerpo).status_code == 422

    def test_crear_un_topping(self, cliente):
        respuesta = cliente.post("/api/toppings", json={"nombre": "Coco rallado", "precio": 1200})

        assert respuesta.status_code == 201
        assert respuesta.json() == {
            "id": 5,
            "nombre": "Coco rallado",
            "precio": 1200,
            "disponible": True,
        }

    def test_el_topping_nuevo_se_cobra_en_la_cotizacion(self, cliente):
        cliente.post("/api/toppings", json={"nombre": "Coco rallado", "precio": 1200})

        cotizacion = _cotizar(cliente, {"presentacion_id": 1, "sabores": [1], "toppings": [5]})

        assert cotizacion.json() == {"precio": 7200}

    def test_un_topping_con_nombre_repetido_es_409(self, cliente):
        respuesta = cliente.post("/api/toppings", json={"nombre": "fresa en trozos", "precio": 900})

        assert respuesta.status_code == 409
        assert respuesta.json()["detail"] == "Ya existe un topping llamado 'Fresa en trozos'"

    @pytest.mark.parametrize(
        "cuerpo",
        [{"nombre": "Coco rallado"}, {"nombre": "Coco rallado", "precio": -1}, {"nombre": "", "precio": 100}],
    )
    def test_un_topping_mal_formado_es_422(self, cliente, cuerpo):
        assert cliente.post("/api/toppings", json=cuerpo).status_code == 422

    def test_el_contrato_publica_la_creacion(self, cliente):
        rutas = cliente.get("/openapi.json").json()["paths"]

        assert "post" in rutas["/api/sabores"]
        assert "post" in rutas["/api/toppings"]
