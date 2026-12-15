"""Pruebas de integracion del paso 4: ciclo de vida del pedido por HTTP."""

import pytest

COMPLETO = {"presentacion_id": 2, "sabores": [1, 2, 3], "toppings": [2, 3, 1]}
DOBLE_VAINILLA = {"presentacion_id": 1, "sabores": [1, 1]}


def _crear(cliente, *lineas):
    return cliente.post("/api/pedidos", json={"lineas": list(lineas)})


class TestCrearPedido:
    def test_crea_el_pedido_con_precios_calculados_por_el_servidor(self, cliente):
        respuesta = _crear(cliente, COMPLETO, DOBLE_VAINILLA)

        assert respuesta.status_code == 201
        pedido = respuesta.json()
        assert pedido["codigo"] == "H-0001"
        assert pedido["estado"] == "recibido"
        assert pedido["total"] == 28000
        assert [linea["precio"] for linea in pedido["lineas"]] == [18500, 9500]
        assert "creado_en" in pedido

    def test_cada_linea_describe_el_helado_con_nombres(self, cliente):
        linea = _crear(cliente, DOBLE_VAINILLA).json()["lineas"][0]

        assert linea["presentacion"] == {"id": 1, "nombre": "Cono sencillo"}
        assert linea["sabores"] == [
            {"id": 1, "nombre": "Vainilla"},
            {"id": 1, "nombre": "Vainilla"},
        ]
        assert linea["toppings"] == []

    def test_un_precio_enviado_por_el_cliente_se_ignora(self, cliente):
        linea_con_precio_inventado = {"presentacion_id": 1, "sabores": [1], "precio": 1}

        respuesta = _crear(cliente, linea_con_precio_inventado)

        assert respuesta.json()["lineas"][0]["precio"] == 6000

    def test_los_codigos_son_consecutivos(self, cliente):
        _crear(cliente, DOBLE_VAINILLA)

        assert _crear(cliente, DOBLE_VAINILLA).json()["codigo"] == "H-0002"

    def test_un_pedido_sin_lineas_es_422(self, cliente):
        assert _crear(cliente).status_code == 422

    def test_si_una_linea_falla_no_se_guarda_nada(self, cliente):
        agotado = {"presentacion_id": 1, "sabores": [4]}

        respuesta = _crear(cliente, DOBLE_VAINILLA, agotado)

        assert respuesta.status_code == 409
        assert respuesta.json()["codigo"] == "SaborNoDisponible"
        assert cliente.get("/api/pedidos").json() == []


class TestColaDePedidos:
    def test_lista_en_orden_de_llegada(self, cliente):
        for _ in range(3):
            _crear(cliente, DOBLE_VAINILLA)

        codigos = [p["codigo"] for p in cliente.get("/api/pedidos").json()]

        assert codigos == ["H-0001", "H-0002", "H-0003"]

    def test_filtra_por_estado(self, cliente):
        _crear(cliente, DOBLE_VAINILLA)
        _crear(cliente, DOBLE_VAINILLA)
        cliente.patch("/api/pedidos/H-0001")

        recibidos = cliente.get("/api/pedidos", params={"estado": "recibido"}).json()
        en_preparacion = cliente.get("/api/pedidos", params={"estado": "en_preparacion"}).json()

        assert [p["codigo"] for p in recibidos] == ["H-0002"]
        assert [p["codigo"] for p in en_preparacion] == ["H-0001"]

    def test_un_estado_inexistente_es_422(self, cliente):
        assert cliente.get("/api/pedidos", params={"estado": "perdido"}).status_code == 422


class TestAvanzarEstado:
    def test_sin_cuerpo_avanza_al_siguiente_estado(self, cliente):
        _crear(cliente, DOBLE_VAINILLA)

        estados = [cliente.patch("/api/pedidos/H-0001").json()["estado"] for _ in range(3)]

        assert estados == ["en_preparacion", "listo", "entregado"]

    def test_con_estado_explicito_puede_saltar_hacia_adelante(self, cliente):
        _crear(cliente, DOBLE_VAINILLA)

        respuesta = cliente.patch("/api/pedidos/H-0001", json={"estado": "listo"})

        assert respuesta.status_code == 200
        assert respuesta.json()["estado"] == "listo"

    def test_retroceder_es_409(self, cliente):
        _crear(cliente, DOBLE_VAINILLA)
        cliente.patch("/api/pedidos/H-0001", json={"estado": "listo"})

        respuesta = cliente.patch("/api/pedidos/H-0001", json={"estado": "recibido"})

        assert respuesta.status_code == 409
        assert respuesta.json()["codigo"] == "TransicionDeEstadoInvalida"

    def test_avanzar_un_pedido_entregado_es_409(self, cliente):
        _crear(cliente, DOBLE_VAINILLA)
        cliente.patch("/api/pedidos/H-0001", json={"estado": "entregado"})

        respuesta = cliente.patch("/api/pedidos/H-0001")

        assert respuesta.status_code == 409

    def test_el_cambio_de_estado_persiste(self, cliente):
        _crear(cliente, DOBLE_VAINILLA)
        cliente.patch("/api/pedidos/H-0001")

        assert cliente.get("/api/pedidos").json()[0]["estado"] == "en_preparacion"

    def test_un_codigo_inexistente_es_404(self, cliente):
        respuesta = cliente.patch("/api/pedidos/H-9999")

        assert respuesta.status_code == 404
        assert respuesta.json()["codigo"] == "NoEncontrado"


def test_openapi_publica_los_endpoints_de_pedidos(cliente):
    rutas = cliente.get("/openapi.json").json()["paths"]

    assert {"get", "post"} <= set(rutas["/api/pedidos"])
    assert "patch" in rutas["/api/pedidos/{codigo}"]
