# Móvil — Aplicación del empleado

**Paso 7 de la ruta.** Construido.

La aplicación del empleado de mostrador: ver la cola de pedidos, cambiar su
estado y marcar sabores agotados. Dos gestos, porque quien la usa está de pie y
con las manos ocupadas.

- **Pedidos**: la cola, filtrable por estado (Todos, Recibido, En preparación,
  Listo, Entregado). Un toque en la tarjeta pasa el pedido al siguiente estado.
  Un pedido entregado ya no responde al toque.
- **Sabores**: todos los sabores con un interruptor. Apagado = agotado: el
  sabor sale de la carta web y no se puede pedir. Encendido = repuesto.
- **Ajustes**: la dirección de la API, editable y guardada en el teléfono, con
  una prueba de conexión que dice si allí responde Helarte.

El APK listo para instalar está en `releases/helarte-movil-debug.apk`.

## Stack

- Kotlin 2.1, Jetpack Compose (Material 3)
- Retrofit 2.11 + OkHttp 4 + kotlinx.serialization para consumir la API
- ViewModel y StateFlow (MVVM)
- DataStore Preferences para guardar la URL
- JUnit 5, MockWebServer y kotlinx-coroutines-test para las pruebas
- Gradle 8.11 (Wrapper) con Android Gradle Plugin 8.7

`minSdk` 26, `targetSdk` 34 (`compileSdk` 35, que exige `core-ktx` 1.15). El
`.apk` se genera en modo debug: firmarlo para Play Store no aporta nada al
proyecto académico.

## Estructura

```
movil/
├── build.gradle.kts, settings.gradle.kts, gradle/libs.versions.toml
└── app/src/
    ├── main/java/com/helarte/movil/
    │   ├── HelarteApp.kt     # Raíz de composición: almacén de URL y repositorio
    │   ├── MainActivity.kt   # Única actividad; crea los ViewModel
    │   ├── modelo/           # DTOs del contrato de la API
    │   ├── data/             # Retrofit, repositorio, URL y su almacén
    │   ├── viewmodel/        # Estado (StateFlow) y lógica de cada pantalla
    │   └── ui/               # Pantallas en Compose
    └── test/                 # Repositorio y ViewModel contra MockWebServer
```

Las pantallas no hablan con Retrofit: llaman al ViewModel, que llama a
`RepositorioHelarte`. El repositorio traduce cualquier fallo (HTTP, red,
respuesta que no es de Helarte) a `ErrorDeApi` con un mensaje en español que la
interfaz muestra tal cual; si el backend manda `{"detail", "codigo"}`, se usa su
`detail`.

## La URL de la API

No está quemada en el código ni en `BuildConfig`. Se escribe en **Ajustes** y
se guarda con DataStore: sobrevive a cerrar la app y a reiniciar el teléfono.
El repositorio la lee en cada petición, así que un cambio vale desde la
siguiente llamada sin reiniciar.

- Valor inicial: `http://192.168.1.100:8000`. Es solo un ejemplo de IP local
  para que el campo no arranque vacío; hay que cambiarlo por la IP del PC.
- Se acepta con o sin `http://` y con o sin barra final: `192.168.0.29:8000`
  queda como `http://192.168.0.29:8000`.
- En el emulador de Android, `http://10.0.2.2:8000` apunta al PC que lo corre.

### Por qué HTTP sin cifrar

Desde Android 9 (API 28) el sistema bloquea el tráfico HTTP plano salvo que la
app lo permita. La API corre en el PC de la heladería con `http://`, así que el
manifiesto lo permite de forma explícita con
`android:usesCleartextTraffic="true"`. En un despliegue real con HTTPS esa
línea sobraría.

## Correr la API para que el celular la alcance

Desde `backend/`, con el entorno virtual activo:

```bash
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

Sin `--host 0.0.0.0` uvicorn solo escucha en `127.0.0.1` y el celular no lo
ve. Luego:

1. En el PC, `ipconfig` y anota la **Dirección IPv4** del adaptador Wi-Fi
   (por ejemplo `192.168.0.29`).
2. El celular y el PC deben estar en la misma red Wi-Fi.
3. La primera vez, Windows pregunta si deja a Python aceptar conexiones:
   permite **redes privadas**. Si la red Wi-Fi está marcada como pública,
   cámbiala a privada o permite también públicas.
4. En la app, **Ajustes** → `http://192.168.0.29:8000` → **Guardar y probar
   conexión**. Debe decir «Conectado. La API respondió con 4 sabores.».

Comprobación rápida desde el navegador del celular:
`http://192.168.0.29:8000/api/sabores` debe mostrar JSON.

## Instalar el APK en el celular

### Opción A: con adb y cable USB

1. En el celular: **Ajustes → Acerca del teléfono**, toca 7 veces **Número de
   compilación** para activar las opciones de desarrollador. Luego, en
   **Opciones de desarrollador**, activa **Depuración por USB**.
2. Conecta el cable y acepta en el celular el aviso «¿Permitir depuración USB?».
3. En el PC (Git Bash), desde la raíz del repositorio:

   ```bash
   "$ANDROID_HOME/platform-tools/adb.exe" devices
   "$ANDROID_HOME/platform-tools/adb.exe" install -r releases/helarte-movil-debug.apk
   ```

   `devices` debe listar el teléfono como `device` (si dice `unauthorized`,
   falta aceptar el aviso). `-r` reinstala encima de una versión anterior sin
   borrar la URL guardada.

En PowerShell, la misma ruta es
`& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r releases\helarte-movil-debug.apk`.

### Opción B: copiando el archivo

1. Pasa `releases/helarte-movil-debug.apk` al celular (cable en modo
   transferencia de archivos, Google Drive, correo o WhatsApp a ti mismo).
2. Ábrelo desde la app **Archivos** del celular.
3. Android pide permiso para **instalar apps desconocidas** desde esa app
   (Archivos, Drive o el navegador): concédelo y toca **Instalar**.
4. Play Protect puede advertir que la app no es conocida: es esperable en un
   APK debug sin publicar; elige **Instalar de todas formas**.

## Compilar y probar

Requiere el SDK de Android con `ANDROID_HOME` definido y un
`local.properties` en esta carpeta (no se sube al repositorio) con la ruta del
SDK, por ejemplo:

```properties
sdk.dir=C\:\\Users\\<usuario>\\AppData\\Local\\Android\\Sdk
```

Desde `movil/`:

```bash
./gradlew testDebugUnitTest   # 37 pruebas JUnit 5
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

En Windows sin Git Bash: `gradlew.bat` con los mismos argumentos.

## Pruebas

37 pruebas JUnit 5 que corren en la JVM, sin emulador:

- `UrlServidorTest` y `EstadoPedidoTest`: normalización de la URL y orden de
  estados.
- `RepositorioHelarteTest`: el repositorio contra **MockWebServer**. Verifica
  rutas, métodos, cuerpos (`PATCH` sin cuerpo para avanzar,
  `{"disponible": false}` para agotar), lectura exacta del dinero, traducción
  de errores 409/422, servidor caído y un servidor que no es Helarte.
- `ColaViewModelTest`, `SaboresViewModelTest`, `AjustesViewModelTest`: cada
  ViewModel con un repositorio real apuntando a MockWebServer. Cubren filtrar,
  avanzar, quitar de la lista lo que deja de cumplir el filtro, interruptor que
  no cambia si la API falla, y guardar y probar la URL.

La interfaz de Compose no tiene pruebas automáticas: toda su lógica está en
los ViewModel. El README de la ruta preveía MockK; no hizo falta, porque las
pruebas usan un servidor HTTP simulado y un almacén de URL en memoria.

## Criterio para darlo por terminado

Marcar un sabor como agotado desde el celular y verlo desaparecer de la carta
web al recargar. Verificado con el repositorio de la app corriendo en el PC
contra la API real por la IP de la red local: al agotar Chocolate,
`GET /api/sabores?solo_disponibles=true` deja de incluirlo. Falta repetirlo
desde un celular físico.
