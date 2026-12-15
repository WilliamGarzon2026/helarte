# Escritorio — Aplicación de administración

**Paso 6 de la ruta.** Todavía no construido.

## Qué va aquí

La consola del administrador: crear sabores y toppings, cambiar precios, cerrar
caja y ver qué se vende. Es el entorno que hace realidad el requerimiento de
"precios modificables".

## Stack previsto

- Java 17
- JavaFX 21 para la interfaz
- Maven como gestor de dependencias
- `java.net.http.HttpClient` para consumir la API
- Jackson para serializar JSON
- JUnit 5 para las pruebas
- Maven Shade Plugin para producir un `.jar` ejecutable

## Estructura prevista

```
escritorio/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/helarte/escritorio/
    │   │   ├── vista/        # Controladores JavaFX
    │   │   ├── servicio/     # Cliente HTTP de la API
    │   │   └── modelo/       # DTOs que reflejan el contrato OpenAPI
    │   └── resources/
    │       └── fxml/
    └── test/
        └── java/com/helarte/escritorio/
```

## Criterio para darlo por terminado

Cambiar el precio de un topping desde esta aplicación y ver el cambio reflejado
al recargar el sitio web, sin reiniciar nada.
