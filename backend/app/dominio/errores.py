"""Errores del dominio.

Estas excepciones pertenecen a la capa de dominio y no saben nada de HTTP,
de FastAPI ni de la base de datos. La capa de presentacion es la encargada
de traducirlas al codigo de respuesta que corresponda.
"""


class ErrorDeDominio(Exception):
    """Raiz de todos los errores de negocio. Permite capturarlos en bloque."""


class HeladoSinSabores(ErrorDeDominio):
    """Se intento cotizar un helado que no tiene ninguna bola."""


class SaborNoDisponible(ErrorDeDominio):
    """Se eligio un sabor que esta marcado como agotado."""

    def __init__(self, nombre: str) -> None:
        self.nombre = nombre
        super().__init__(f"El sabor '{nombre}' no está disponible")


class ToppingNoDisponible(ErrorDeDominio):
    """Se eligio un topping que esta marcado como agotado."""

    def __init__(self, nombre: str) -> None:
        self.nombre = nombre
        super().__init__(f"El topping '{nombre}' no está disponible")


class ExcedeMaximoDeBolas(ErrorDeDominio):
    """Se pidieron mas bolas de las que admite la presentacion."""

    def __init__(self, pedidas: int, maximo: int) -> None:
        self.pedidas = pedidas
        self.maximo = maximo
        super().__init__(
            f"Se pidieron {pedidas} bolas y el máximo de la presentación es {maximo}"
        )


class NoEncontrado(ErrorDeDominio):
    """Se hizo referencia a algo del catalogo o a un pedido que no existe."""

    def __init__(self, entidad: str, identificador: object) -> None:
        self.entidad = entidad
        self.identificador = identificador
        super().__init__(f"No existe {entidad} con identificador '{identificador}'")


class NombreDuplicado(ErrorDeDominio):
    """Se intento crear un sabor o topping con un nombre que ya esta en el catalogo.

    La comparacion no distingue mayusculas ni espacios en los extremos: en la
    carta "Vainilla" y " vainilla" serian el mismo sabor.
    """

    def __init__(self, entidad: str, nombre: str) -> None:
        self.entidad = entidad
        self.nombre = nombre
        super().__init__(f"Ya existe un {entidad} llamado '{nombre}'")


class TransicionDeEstadoInvalida(ErrorDeDominio, ValueError):
    """Se intento mover un pedido hacia atras, o avanzar uno ya entregado.

    Hereda tambien de ValueError porque `Pedido.avanzar_a` lanzaba ValueError
    antes de que existiera esta clase; asi no se rompe a quien ya lo capturaba.
    Los estados se reciben como objetos genericos para no importar `modelos`
    desde aqui y evitar una dependencia circular.
    """

    def __init__(self, actual, siguiente=None) -> None:
        self.actual = actual
        self.siguiente = siguiente
        if siguiente is None:
            mensaje = f"Un pedido en '{actual.value}' ya no puede avanzar"
        else:
            mensaje = (
                f"Un pedido en '{actual.value}' no puede volver a '{siguiente.value}'"
            )
        super().__init__(mensaje)
