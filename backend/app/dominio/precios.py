"""El motor de precios: el corazon del sistema.

Este modulo es el que justifica la arquitectura Cliente-Servidor del proyecto.
Existe UNA sola vez, en Python, y los tres entornos (web, escritorio y movil)
consultan el precio en lugar de calcularlo. Si estuviera replicado en Java y en
Kotlin, cambiar una regla obligaria a recompilar el .jar y a republicar el .apk.

La formula:

    P = B + suma(recargos) + e * max(0, n - b) + suma(toppings cobrados)

donde B es el precio base de la presentacion, n las bolas pedidas, b las bolas
incluidas y e el precio de la bola adicional.
"""

from __future__ import annotations

from decimal import Decimal

from .errores import (
    ExcedeMaximoDeBolas,
    HeladoSinSabores,
    SaborNoDisponible,
    ToppingNoDisponible,
)
from .modelos import Helado, Topping


class MotorDePrecios:
    """Calcula el precio de un helado armado a partir de las tarifas vigentes.

    El precio de la bola adicional se recibe en el constructor en lugar de estar
    quemado en la clase. En produccion llega desde la tabla de tarifas, que es
    lo que el administrador edita desde la aplicacion de escritorio.
    """

    def __init__(self, precio_bola_adicional: Decimal) -> None:
        self.precio_bola_adicional = precio_bola_adicional

    def cotizar(self, helado: Helado) -> Decimal:
        """Devuelve el precio del helado, o lanza un ErrorDeDominio si es invalido."""
        self.validar(helado)

        presentacion = helado.presentacion
        total = presentacion.precio_base

        total += sum(
            (sabor.recargo for sabor in helado.sabores),
            Decimal("0"),
        )

        bolas_extra = max(0, helado.bolas - presentacion.bolas_incluidas)
        total += self.precio_bola_adicional * bolas_extra

        total += self._cobro_de_toppings(
            helado.toppings, presentacion.toppings_incluidos
        )

        return total

    @staticmethod
    def _cobro_de_toppings(toppings: list[Topping], incluidos: int) -> Decimal:
        """Cobra los toppings que exceden el cupo incluido.

        Regla de negocio: los toppings gratis son los MAS CAROS, no los primeros
        que el cliente toco en la pantalla. Es la interpretacion que favorece al
        cliente y la que usan las heladerias reales.

        Ejemplo con dos toppings incluidos y tres elegidos de 3500, 2500 y 1500:
        se regalan el de 3500 y el de 2500, y se cobran 1500.
        """
        if incluidos >= len(toppings):
            return Decimal("0")

        por_precio_descendente = sorted(
            toppings, key=lambda topping: topping.precio, reverse=True
        )
        cobrados = por_precio_descendente[incluidos:]
        return sum((topping.precio for topping in cobrados), Decimal("0"))

    @staticmethod
    def validar(helado: Helado) -> None:
        """Verifica las reglas de negocio antes de calcular nada."""
        if not helado.sabores:
            raise HeladoSinSabores("Un helado necesita al menos una bola")

        if helado.bolas > helado.presentacion.max_bolas:
            raise ExcedeMaximoDeBolas(helado.bolas, helado.presentacion.max_bolas)

        for sabor in helado.sabores:
            if not sabor.disponible:
                raise SaborNoDisponible(sabor.nombre)

        for topping in helado.toppings:
            if not topping.disponible:
                raise ToppingNoDisponible(topping.nombre)
