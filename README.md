# Helarte

Sistema multiplataforma para una heladería artesanal donde el cliente arma su
propio helado: elige presentación, sabores y toppings, y el precio se calcula
en el momento a partir de tarifas que la administración puede modificar.

Proyecto de la asignatura Arquitectura de Software.

## Los tres entornos

| Entorno | Actor | Lenguaje | Entregable | Carpeta |
| --- | --- | --- | --- | --- |
| Sitio web | Cliente final | Python | API REST + sitio | `backend/` |
| Escritorio | Administrador | Java | `.jar` | `escritorio/` |
| Móvil | Empleado de mostrador | Kotlin | `.apk` | `movil/` |

Los tres consultan un único backend. Ninguno calcula precios por su cuenta:
esa es la decisión arquitectónica central del proyecto y está explicada en
[`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md).

## Requisitos

- Python 3.11 o superior
- JDK 17 o superior (a partir del paso 6). Maven no hace falta: `escritorio/` trae Maven Wrapper.
- Android Studio (a partir del paso 7)

## Cómo ejecutar las pruebas

```bash
cd backend
python -m venv .venv

# Windows
.venv\Scripts\activate
# macOS o Linux
source .venv/bin/activate

pip install -r requirements.txt
pytest
```

Todas deben quedar en verde. Las 11 de `test_motor_precios.py` cubren el
motor de precios: si alguna falla, el motor está roto y no tiene sentido seguir
con las capas de arriba.

## Cómo levantar la API

Con el entorno virtual activo, desde `backend/`:

```bash
uvicorn app.main:app --reload
```

- Sitio web (carta y armador): <http://127.0.0.1:8000/>
- Contrato OpenAPI interactivo: <http://127.0.0.1:8000/docs>
- La base se crea sola en `backend/helarte.db` con los datos de ejemplo la
  primera vez. Para usar otra base, define `HELARTE_BD_URL` (por ejemplo una
  URL de PostgreSQL).

## Consola de escritorio

Con el backend encendido:

```bash
java -jar releases/helarte-escritorio.jar
```

La URL de la API se configura sin recompilar: `-Dhelarte.api.url=...`, la
variable `HELARTE_API_URL` o un archivo `helarte.properties` junto al `.jar`.
Detalles en [`escritorio/README.md`](escritorio/README.md).

## Estado de la construcción

La ruta completa está en `docs/ARQUITECTURA.md`. Resumen:

- [x] 1. Entorno y repositorio
- [x] 2. Motor de precios en Python puro, con pruebas
- [x] 3. Persistencia con SQLAlchemy
- [x] 4. API REST con FastAPI
- [x] 5. Sitio web
- [x] 6. Escritorio en Java
- [ ] 7. Móvil en Kotlin
- [ ] 8. Empaquetado y cierre

## Estructura

```
helarte/
├── backend/              # Python: API REST y sitio web
│   ├── app/
│   │   ├── dominio/      # Reglas de negocio puras. Sin dependencias.
│   │   ├── aplicacion/   # Casos de uso
│   │   ├── infraestructura/  # Repositorios y acceso a datos
│   │   └── presentacion/ # Routers de FastAPI y plantillas
│   └── tests/
├── escritorio/           # Java: aplicación de administración
├── movil/                # Kotlin: aplicación del empleado
└── docs/                 # Arquitectura y diagramas
```

La regla de dependencia: `presentacion` → `aplicacion` → `dominio`, y
`infraestructura` implementa interfaces que define el dominio. El dominio no
importa nada de las otras tres capas. Esa es la razón por la que sus pruebas
corren sin levantar servidor ni base de datos.
