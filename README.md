# Helarte

Sistema multiplataforma para una heladería artesanal donde el cliente arma su
propio helado: elige presentación, sabores y toppings, y el precio se calcula
en el momento a partir de tarifas que la administración puede modificar.

Proyecto de la asignatura Arquitectura de Software.

## Los tres entornos

| Entorno | Actor | Lenguaje | Entregable | Carpeta |
| --- | --- | --- | --- | --- |
| Sitio web | Cliente final | Python (FastAPI + Jinja2) | API REST + sitio | `backend/` |
| Escritorio | Administrador | Java 17 (JavaFX) | `releases/helarte-escritorio.jar` | `escritorio/` |
| Móvil | Empleado de mostrador | Kotlin (Compose) | `releases/helarte-movil-debug.apk` | `movil/` |

Los tres consultan un único backend. Ninguno calcula precios por su cuenta:
esa es la decisión arquitectónica central del proyecto y está explicada, con
los diagramas de componentes, paquetes, despliegue y secuencia, en
[`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md).

## Dónde está cada cosa

| Qué | Dónde |
| --- | --- |
| Ejecutable de escritorio | [`releases/helarte-escritorio.jar`](releases/helarte-escritorio.jar) |
| Configuración de ejemplo del `.jar` | [`releases/helarte.properties.ejemplo`](releases/helarte.properties.ejemplo) |
| Aplicación Android | [`releases/helarte-movil-debug.apk`](releases/helarte-movil-debug.apk) |
| Scripts de base de datos | [`scripts/`](scripts/): esquema SQLite, esquema PostgreSQL y datos de ejemplo |
| Diagramas (Mermaid, SVG y PNG) | [`docs/diagramas/`](docs/diagramas/) |
| Arquitectura y decisiones | [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md) |
| Contrato de la API | `http://127.0.0.1:8000/docs` con el backend encendido |

Para **usar** el sistema basta Python (backend), Java (el `.jar`) y un
celular Android (el `.apk`). Compilar el `.jar` o el `.apk` solo hace falta si
se cambia su código.

## Requisitos previos

| Para | Necesitas | Comprobar con |
| --- | --- | --- |
| Backend y sitio web | Python 3.11 o superior | `python --version` |
| Consola de escritorio | Java 17 o superior (JRE o JDK) | `java -version` |
| App móvil | Celular Android 8.0 (API 26) o superior | — |
| Que el celular vea al PC | PC y celular en la **misma red Wi-Fi** | — |

Solo para compilar desde el código fuente:

- **Escritorio**: JDK 17+. Maven no hace falta: `escritorio/` trae Maven Wrapper.
- **Móvil**: Android SDK de línea de comandos con `platform-tools`,
  `platforms;android-34`, `platforms;android-35` y `build-tools;35.0.0`, y la
  variable `ANDROID_HOME` apuntando a él. Android Studio no hace falta:
  `movil/` trae Gradle Wrapper. Ver [`movil/README.md`](movil/README.md).

## 1. Backend y sitio web

### Instalación (una sola vez)

```bash
cd backend
python -m venv .venv

# Windows (PowerShell o cmd)
.venv\Scripts\activate
# Windows (Git Bash)
source .venv/Scripts/activate
# macOS o Linux
source .venv/bin/activate

pip install -r requirements.txt
```

### Levantarlo

Con el entorno virtual activo, desde `backend/`:

```bash
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

- Sitio web (carta y armador): <http://127.0.0.1:8000/>
- Contrato OpenAPI interactivo: <http://127.0.0.1:8000/docs>
- La primera vez crea `backend/helarte.db` (SQLite) con el catálogo de
  ejemplo. Para usar otra base, define `HELARTE_BD_URL` antes de arrancar (por
  ejemplo una URL de PostgreSQL). Los scripts SQL equivalentes están en
  [`scripts/`](scripts/README.md).

`--host 0.0.0.0` hace que escuche en la red local, que es lo que necesita el
celular. Si solo vas a usar el PC, basta `uvicorn app.main:app --reload`.

### Que la red local lo alcance

1. Averigua la IP del PC: en Windows, `ipconfig` → **Dirección IPv4** del
   adaptador Wi-Fi (por ejemplo `192.168.0.29`). En macOS o Linux,
   `ipconfig getifaddr en0` o `hostname -I`.
2. La primera vez, Windows puede preguntar si deja a Python aceptar
   conexiones: permite el acceso. Si no preguntó y el celular no conecta,
   revisa que haya una regla de entrada para Python o para el puerto TCP 8000
   en el perfil de red que tenga tu Wi-Fi (privada o pública).
3. Prueba desde el navegador del celular: `http://192.168.0.29:8000/` debe
   mostrar la carta.

### Pruebas

```bash
pytest
```

Todas deben quedar en verde. Las 11 de `test_motor_precios.py` cubren el
motor de precios: si alguna falla, el motor está roto y no tiene sentido seguir
con las capas de arriba.

## 2. Consola de escritorio (administrador)

Con el backend encendido, desde la raíz del repositorio:

```bash
java -jar releases/helarte-escritorio.jar
```

En Windows también se abre con doble clic si Java está instalado. Permite
editar precios y recargos, crear sabores y toppings, marcar sabores agotados
y ver la cola de pedidos.

Por defecto habla con `http://localhost:8000`. Si el backend está en otro PC,
la URL se cambia sin recompilar, por cualquiera de estas vías:

```bash
java -Dhelarte.api.url=http://192.168.0.29:8000 -jar releases/helarte-escritorio.jar
```

- la variable de entorno `HELARTE_API_URL`, o
- un archivo `helarte.properties` junto al `.jar` (copia
  `releases/helarte.properties.ejemplo`).

Corre en Windows, Linux y macOS Intel. En Mac con Apple Silicon hay que usar un
JDK x64. Detalles y compilación en [`escritorio/README.md`](escritorio/README.md).

## 3. App del empleado (Android)

### Instalar el `.apk`

**Opción A, copiando el archivo:** pasa `releases/helarte-movil-debug.apk` al
celular (cable, Drive, correo), ábrelo desde la app **Archivos**, concede el
permiso de **instalar apps desconocidas** y toca **Instalar**. Si Play Protect
advierte que la app no es conocida, elige **Instalar de todas formas**: es un
APK de depuración sin publicar.

**Opción B, con adb y cable USB:** activa **Depuración por USB** en las
opciones de desarrollador del celular, conéctalo, acepta el aviso en pantalla y
ejecuta desde la raíz del repositorio:

```bash
"$ANDROID_HOME/platform-tools/adb.exe" devices
"$ANDROID_HOME/platform-tools/adb.exe" install -r releases/helarte-movil-debug.apk
```

### Conectarla al backend

1. Levanta el backend con `--host 0.0.0.0` (sección 1).
2. Abre **Helarte Mostrador** → pestaña **Ajustes**.
3. Escribe `http://<IP del PC>:8000`, por ejemplo `http://192.168.0.29:8000`,
   y toca **Guardar y probar conexión**. Debe decir «Conectado».

La URL queda guardada en el teléfono. En el emulador de Android se usa
`http://10.0.2.2:8000`. Compilación y pruebas en
[`movil/README.md`](movil/README.md).

## Recorrido de demostración

Con los tres entornos conectados:

1. En el sitio web, arma un helado: el precio cambia en vivo.
2. En la consola de escritorio, cambia el precio de un topping y guarda.
   Recarga la web: el nuevo precio ya aparece y la cotización lo usa.
3. Haz un pedido desde la web. Aparece en la pestaña **Pedidos** del celular;
   tócalo para pasarlo a «En preparación», «Listo» y «Entregado».
4. En la pestaña **Sabores** del celular, apaga un sabor. Recarga la web: ya
   no está en la carta. Es el diagrama de secuencia de
   [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md#diagramas).

## Todas las pruebas

| Entorno | Comando | Carpeta |
| --- | --- | --- |
| Backend | `pytest` | `backend/` (con el entorno virtual activo) |
| Escritorio | `./mvnw test` (Windows: `mvnw.cmd test`) | `escritorio/` |
| Móvil | `./gradlew testDebugUnitTest` (Windows: `gradlew.bat testDebugUnitTest`) | `movil/` |

## Estado de la construcción

La ruta completa está en `docs/ARQUITECTURA.md`. Resumen:

- [x] 1. Entorno y repositorio
- [x] 2. Motor de precios en Python puro, con pruebas
- [x] 3. Persistencia con SQLAlchemy
- [x] 4. API REST con FastAPI
- [x] 5. Sitio web
- [x] 6. Escritorio en Java
- [x] 7. Móvil en Kotlin (verificado en un celular Android 16 real)
- [x] 8. Empaquetado y cierre: scripts SQL, diagramas, README final y
  creación de sabores y toppings desde el escritorio

## Estructura

```
helarte/
├── backend/              # Python: API REST y sitio web
│   ├── app/
│   │   ├── dominio/      # Reglas de negocio puras. Sin dependencias.
│   │   ├── aplicacion/   # Casos de uso
│   │   ├── infraestructura/  # Repositorios, acceso a datos y generador de scripts SQL
│   │   └── presentacion/ # Routers de FastAPI y plantillas
│   └── tests/
├── escritorio/           # Java: consola de administración (Maven)
├── movil/                # Kotlin: app del empleado (Gradle)
├── releases/             # El .jar y el .apk compilados
├── scripts/              # Scripts SQL generados desde los modelos
└── docs/                 # Arquitectura y diagramas
```

La regla de dependencia: `presentacion` → `aplicacion` → `dominio`, y
`infraestructura` implementa interfaces que define el dominio. El dominio no
importa nada de las otras tres capas. Esa es la razón por la que sus pruebas
corren sin levantar servidor ni base de datos.
