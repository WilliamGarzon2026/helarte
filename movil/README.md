# Móvil — Aplicación del empleado

**Paso 7 de la ruta.** Todavía no construido.

## Qué va aquí

La aplicación del empleado de mostrador: ver la cola de pedidos, cambiar su
estado y marcar sabores agotados. Dos gestos, porque quien la usa está de pie y
con las manos ocupadas.

## Stack previsto

- Kotlin
- Jetpack Compose para la interfaz
- Retrofit para consumir la API
- ViewModel y StateFlow (patrón MVVM)
- JUnit 5 y MockK para las pruebas
- Gradle para producir el `.apk`

`minSdk` 26, `targetSdk` 34. El `.apk` se genera en modo debug: firmarlo para
Play Store no aporta nada al proyecto académico.

## Estructura prevista

```
movil/
├── build.gradle.kts
└── app/
    └── src/
        ├── main/java/com/helarte/movil/
        │   ├── ui/           # Pantallas en Compose
        │   ├── viewmodel/    # Estado y lógica de presentación
        │   ├── data/         # Retrofit y repositorios
        │   └── modelo/       # DTOs del contrato OpenAPI
        └── test/
```

## Criterio para darlo por terminado

Marcar un sabor como agotado desde el celular y verlo desaparecer de la carta
web al recargar. Ese es el momento que demuestra los tres entornos reaccionando
a un solo cambio.
