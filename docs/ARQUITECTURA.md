# Arquitectura de Helarte

Este documento es el contrato del proyecto. Si trabajas con Claude Code en VS
Code, pídele que lo lea antes de escribir código: contiene todas las decisiones
ya tomadas.

## El negocio

Heladería artesanal donde el cliente arma su propio helado. Elige presentación,
sabores y toppings, y el precio se calcula en el momento. Las tarifas las
modifica la administración desde el sistema, sin tocar el código.

**Dentro del alcance:** catálogo, armado del helado, cálculo de precio,
registro de pedidos, cambio de estado, administración de tarifas.

**Fuera del alcance:** pasarela de pagos, domicilios con geolocalización,
inventario de materia prima, facturación electrónica.

## Modelo arquitectónico: C4

Se documenta con el modelo C4 (contexto, contenedores, componentes, código). El
nivel de contenedores mapea exactamente los tres entornos exigidos y el de
componentes muestra las capas internas del backend.

Se descartó el modelo 4+1 porque exige cinco vistas, y en un sistema sin
concurrencia compleja ni despliegue distribuido la vista de procesos y la física
no aportan información nueva.

## Tipo de arquitectura: Cliente-Servidor por capas

```
┌──────────────┐  ┌──────────────┐  ┌──────────────┐
│  Sitio web   │  │  Escritorio  │  │    Móvil     │
│   Python     │  │   Java 17    │  │   Kotlin     │
│  Jinja2 · JS │  │   JavaFX     │  │   Compose    │
└──────┬───────┘  └──────┬───────┘  └──────┬───────┘
       │                 │                  │
       └─────────────────┼──────────────────┘
                   HTTPS · JSON
                         │
       ┌─────────────────▼──────────────────┐
       │     API REST · FastAPI (Python)    │
       │  ┌──────────────────────────────┐  │
       │  │ Presentación                 │  │
       │  │ Routers y plantillas         │  │
       │  ├──────────────────────────────┤  │
       │  │ Aplicación                   │  │
       │  │ Casos de uso                 │  │
       │  ├──────────────────────────────┤  │
       │  │ Dominio          ★           │  │
       │  │ Motor de precios y reglas    │  │
       │  ├──────────────────────────────┤  │
       │  │ Infraestructura              │  │
       │  │ Repositorios SQLAlchemy      │  │
       │  └──────────────────────────────┘  │
       └─────────────────┬──────────────────┘
                    SQLAlchemy
                         │
              ┌──────────▼──────────┐
              │   Base de datos     │
              │ SQLite · PostgreSQL │
              └─────────────────────┘
```

Los diagramas de componentes, paquetes, despliegue y secuencia están en la
sección [Diagramas](#diagramas), al final de este documento.

### Regla de dependencia

`presentacion` → `aplicacion` → `dominio`

`infraestructura` implementa interfaces que define el dominio. **El dominio no
importa nada de las otras tres capas.** Si un archivo dentro de `app/dominio/`
tiene un `import fastapi` o un `import sqlalchemy`, la arquitectura está rota.

### Compromisos aceptados

| Decisión | Qué gana | Qué cuesta |
| --- | --- | --- |
| Cliente-Servidor con API REST | Una sola fuente de verdad para precios | El servidor es punto único de falla |
| Monolito modular | Un despliegue, depuración directa | No se escala un módulo por separado |
| Capas en el servidor | El dominio se prueba sin levantar nada | Más archivos e indirección |
| Clientes nativos | Cada entorno usa los gestos de su plataforma | Tres bases de código |
| Sin Unit of Work en `PUT /api/tarifas` | Repositorios simples, sin coordinar transacciones entre ellos | Un fallo a mitad de escritura deja el cambio aplicado en parte |

#### Escritura de tarifas sin Unit of Work

`PUT /api/tarifas` valida que existan **todos** los ids antes de escribir: un
id inexistente se rechaza con 404 sin haber cambiado ninguna tarifa. Pero una
vez validado, cada tarifa se guarda por separado, en su propia transacción. Si
la base fallara a mitad de la escritura (disco lleno, corte de energía), el
cambio quedaría aplicado en parte.

Es una decisión evaluada, no un olvido. Un Unit of Work que agrupe todas las
escrituras en una sola transacción haría que los repositorios dejaran de
confirmar por su cuenta y obligaría a coordinarlos desde la capa de
aplicación. El costo no se justifica: las tarifas las edita un único
administrador desde un solo terminal, no hay escrituras concurrentes que se
crucen, y un cambio parcial se corrige reenviando el mismo `PUT`, que es
idempotente.

### Lo que se descartó

- **Microservicios.** Los sabores y los pedidos de una heladería crecen juntos;
  no hay subdominios que escalen distinto. Separarlos agregaría orquestación y
  transacciones distribuidas para administrar un catálogo de toppings.
- **Lógica de precios en cada cliente.** Haría imposible el requerimiento de
  precios modificables, que es el centro del negocio.
- **Móvil híbrido.** El enunciado exige Kotlin de forma explícita.

## Modelo de dominio

| Entidad | Atributos | Nota |
| --- | --- | --- |
| `Presentacion` | nombre, precio_base, bolas_incluidas, toppings_incluidos, max_bolas | Cono, vaso, barquillo |
| `Sabor` | nombre, categoria, recargo, disponible | Recargo 0 en estándar, positivo en premium |
| `Topping` | nombre, precio, disponible | Salsas, frutas, crocantes |
| `Helado` | presentacion, sabores, toppings | No persiste su precio |
| `Pedido` | codigo, lineas, estado, creado_en | Estados en orden, sin retroceso |
| `LineaPedido` | helado, precio | Aquí sí se congela el precio |

**Convención importante:** la lista `sabores` de un `Helado` tiene una entrada
**por bola**. Dos bolas de vainilla son dos elementos iguales. Así `len(sabores)`
es el número de bolas y no hace falta un campo aparte.

## El motor de precios

```
P = B + Σ(recargos) + e · max(0, n − b) + Σ(toppings cobrados)
```

- `B`: precio base de la presentación
- `n`: bolas pedidas, `b`: bolas incluidas, `e`: precio de la bola adicional
- Toppings cobrados: los que exceden el cupo incluido

**Regla no obvia:** los toppings gratis son los **más caros**, no los primeros
que el cliente seleccionó. Favorece al cliente y está cubierta por la prueba
`test_toppings_incluidos_descuentan_los_mas_caros`.

### Por qué vive en el servidor

Si la fórmula estuviera en cada cliente habría tres copias en tres lenguajes.
Cambiar una regla obligaría a recompilar el `.jar`, republicar el `.apk` y
esperar a que cada empleado actualice el celular. Por eso existe una sola vez,
en Python, y los tres clientes consultan el precio en lugar de calcularlo.

Este es el argumento central del punto 2.2 del enunciado: el requerimiento no
funcional de **precios modificables en caliente** es lo que obliga al estilo
Cliente-Servidor.

## Ruta de construcción

Cada paso termina cuando sus pruebas pasan.

1. **Entorno y repositorio.** Estructura de carpetas y primer commit. ✅
2. **Motor de precios en Python puro.** Pruebas primero, luego el dominio. Sin
   base de datos y sin HTTP. ✅
3. **Persistencia.** SQLAlchemy y el esquema de las seis entidades. Listo cuando
   las pruebas del paso 2 siguen pasando leyendo tarifas desde la base.
4. **API REST.** Catálogo, cotización y ciclo de vida del pedido. Listo cuando
   `/docs` muestra el contrato OpenAPI.
5. **Sitio web.** La carta, el armador y el precio en vivo.
6. **Escritorio en Java.** Administración de sabores, toppings y tarifas. Listo
   cuando cambiar un precio en el `.jar` se refleja al recargar la web.
7. **Móvil en Kotlin.** Cola de pedidos y botón de sabor agotado. Listo cuando
   marcar un sabor agotado lo retira de la carta web.
8. **Empaquetado.** Compilar el `.jar` y el `.apk`, exportar diagramas, cerrar
   el README.

**El riesgo real del proyecto no es la interfaz: es llegar al final sin los
ejecutables compilados.** Por eso los pasos 6 y 7 producen el `.jar` y el `.apk`
apenas funcionan, no al final.

## Contrato entre entornos

FastAPI genera la especificación OpenAPI en `/docs`. Ese archivo es el contrato
único que consumen los clientes Java y Kotlin. Si cambia un campo del modelo
Pydantic, el contrato cambia en un solo lugar.

Endpoints previstos:

```
GET    /api/presentaciones
GET    /api/sabores
GET    /api/toppings
POST   /api/cotizar            → recibe un helado, devuelve el precio
POST   /api/pedidos
GET    /api/pedidos?estado=    → cola para el móvil
PATCH  /api/pedidos/{codigo}   → avanzar estado
POST   /api/sabores            → administración: crear un sabor (409 si el nombre ya existe)
POST   /api/toppings           → administración: crear un topping
PATCH  /api/sabores/{id}       → marcar disponible o agotado
GET    /api/tarifas            → tarifas vigentes, para mostrarlas antes de editar
PUT    /api/tarifas            → administración, desde el escritorio
```

## Diagramas

Fuentes Mermaid en [`docs/diagramas/`](diagramas/), con su exportación a SVG y PNG. GitHub dibuja los bloques de abajo directamente; el SVG y el PNG sirven para presentaciones o para verlos fuera de GitHub. Cómo regenerarlos: [`diagramas/README.md`](diagramas/README.md).

### 1. Componentes

Los tres clientes, la API con sus cuatro capas y la base de datos. Ningún cliente calcula precios: todos pasan por la capa de presentación, y solo la infraestructura habla SQL.

```mermaid
%% Diagrama de componentes de Helarte: tres clientes, una API en cuatro capas y la base de datos.
flowchart TB
    subgraph clientes["Clientes (no calculan precios: se los piden a la API)"]
        direction LR
        web["<b>Sitio web</b><br/>HTML · CSS · JS nativo<br/>carta y armador de helados"]
        escritorio["<b>Consola de escritorio</b><br/>Java 17 · JavaFX<br/>precios, catálogo y cola"]
        movil["<b>App del empleado</b><br/>Kotlin · Jetpack Compose<br/>cola de pedidos y agotados"]
    end

    subgraph api["API Helarte · FastAPI (Python)"]
        direction TB
        presentacion["<b>Presentación</b><br/>api.py · web.py · esquemas.py · errores_http.py<br/>Routers REST, plantillas Jinja2, errores a HTTP"]
        aplicacion["<b>Aplicación</b><br/>casos_de_uso.py<br/>ServicioCatalogo · ServicioCotizacion<br/>ServicioPedidos · ServicioTarifas"]
        dominio["<b>Dominio</b> ★<br/>modelos.py · precios.py · errores.py · repositorios.py<br/>Motor de precios, reglas e interfaces de repositorio"]
        infraestructura["<b>Infraestructura</b><br/>repositorios_sql.py · modelos_orm.py · base_de_datos.py<br/>Repositorios SQLAlchemy"]
        main["main.py<br/>raíz de composición"]

        presentacion --> aplicacion
        aplicacion --> dominio
        infraestructura -. implementa las interfaces .-> dominio
        main -. arma .-> presentacion
        main -. arma .-> infraestructura
    end

    bd[("<b>Base de datos</b><br/>SQLite: helarte.db<br/>PostgreSQL: cambiando la URL")]

    web -- "HTTP · HTML + JSON<br/>GET / · POST /api/cotizar · POST /api/pedidos" --> presentacion
    escritorio -- "HTTP · JSON<br/>GET/PUT /api/tarifas · POST /api/sabores<br/>POST /api/toppings · PATCH /api/sabores" --> presentacion
    movil -- "HTTP · JSON<br/>GET/PATCH /api/pedidos · PATCH /api/sabores" --> presentacion
    infraestructura -- "SQL" --> bd

    classDef cliente fill:#fbe3e7,stroke:#c93f57,color:#3b2418
    classDef capa fill:#fffdf9,stroke:#6f5446,color:#3b2418
    classDef nucleo fill:#e6efdf,stroke:#4e7040,color:#3b2418,stroke-width:2px
    classDef datos fill:#f1dfb4,stroke:#6f5446,color:#3b2418
    class web,escritorio,movil cliente
    class presentacion,aplicacion,infraestructura,main capa
    class dominio nucleo
    class bd datos
```

Archivos: [`1-componentes.mmd`](diagramas/1-componentes.mmd) · [SVG](diagramas/1-componentes.svg) · [PNG](diagramas/1-componentes.png)

### 2. Paquetes

La estructura de `backend/app` y quién importa a quién. Todas las flechas apuntan hacia `dominio/`; `tests/test_reglas_de_capas.py` falla si aparece una que no está aquí.

```mermaid
%% Diagrama de paquetes de backend/app con las dependencias permitidas entre capas.
%% Las flechas significan "importa". tests/test_reglas_de_capas.py falla si aparece una que no esta aqui.
flowchart LR
    subgraph app["backend/app"]
        direction LR
        main["main.py<br/><i>raíz de composición</i>"]

        subgraph presentacion["presentacion/"]
            direction TB
            api["api.py"]
            web["web.py"]
            esquemas["esquemas.py"]
            errores_http["errores_http.py"]
            dependencias["dependencias.py"]
            plantillas["plantillas/ · estaticos/"]
        end

        subgraph aplicacion["aplicacion/"]
            casos["casos_de_uso.py"]
        end

        subgraph dominio["dominio/ ★"]
            direction TB
            modelos["modelos.py"]
            precios["precios.py"]
            errores["errores.py"]
            repositorios["repositorios.py<br/><i>interfaces (ABC)</i>"]
        end

        subgraph infraestructura["infraestructura/"]
            direction TB
            repos_sql["repositorios_sql.py"]
            orm["modelos_orm.py"]
            bd["base_de_datos.py"]
            datos["datos_ejemplo.py"]
            scripts["scripts_sql.py"]
        end
    end

    presentacion ==> aplicacion
    presentacion ==> dominio
    aplicacion ==> dominio
    infraestructura ==> dominio
    main --> presentacion
    main --> aplicacion
    main --> infraestructura

    regla["<b>Regla de dependencia</b><br/>dominio/ no importa nada de las otras capas<br/>ni FastAPI ni SQLAlchemy.<br/>aplicacion/ no conoce FastAPI ni SQLAlchemy.<br/>presentacion/ no conoce SQLAlchemy."]
    regla ~~~ dominio

    classDef nucleo fill:#e6efdf,stroke:#4e7040,color:#3b2418,stroke-width:2px
    classDef nota fill:#fbf5ec,stroke:#c93f57,color:#3b2418,stroke-dasharray:4 3
    class dominio nucleo
    class regla nota
```

Archivos: [`2-paquetes.mmd`](diagramas/2-paquetes.mmd) · [SVG](diagramas/2-paquetes.svg) · [PNG](diagramas/2-paquetes.png)

### 3. Despliegue

Dónde corre cada pieza en la heladería. El backend escucha en `0.0.0.0:8000` para que el celular lo alcance por la red Wi-Fi; el `.jar` y el navegador del PC usan `localhost`.

```mermaid
%% Diagrama de despliegue: todo corre en la red local de la heladeria.
flowchart LR
    subgraph lan["Red Wi-Fi local de la heladería (p. ej. 192.168.0.0/24)"]
        direction LR

        subgraph pc["PC de la heladería · Windows · IP 192.168.0.29"]
            direction TB
            uvicorn["<b>uvicorn</b> · Python 3.11+<br/>escucha en 0.0.0.0:8000<br/>API REST + sitio web"]
            sqlite[("<b>helarte.db</b><br/>SQLite, archivo local")]
            jar["<b>helarte-escritorio.jar</b><br/>JRE 17+ · JavaFX incluido<br/>API en http://localhost:8000"]
            navpc["<b>Navegador</b><br/>http://127.0.0.1:8000/"]
            firewall{{"Firewall de Windows<br/>entrada TCP 8000 permitida"}}

            uvicorn -- "SQLAlchemy<br/>lectura y escritura" --> sqlite
            jar -- "HTTP :8000 · JSON<br/>por localhost" --> uvicorn
            navpc -- "HTTP :8000" --> uvicorn
            firewall -- "TCP 8000" --> uvicorn
        end

        subgraph celular["Celular del empleado · Android 8+"]
            apk["<b>Helarte Mostrador</b><br/>helarte-movil-debug.apk<br/>API: http://192.168.0.29:8000<br/>(se configura en Ajustes)"]
        end

        subgraph visitante["Celular o PC del cliente"]
            navcliente["<b>Navegador</b><br/>http://192.168.0.29:8000/"]
        end

        apk -- "HTTP :8000 · JSON<br/>por Wi-Fi" --> firewall
        navcliente -- "HTTP :8000<br/>por Wi-Fi" --> firewall
    end

    classDef equipo fill:#fffdf9,stroke:#6f5446,color:#3b2418
    classDef servidor fill:#e6efdf,stroke:#4e7040,color:#3b2418,stroke-width:2px
    classDef datos fill:#f1dfb4,stroke:#6f5446,color:#3b2418
    classDef borde fill:#fbe3e7,stroke:#c93f57,color:#3b2418
    class jar,navpc,apk,navcliente equipo
    class uvicorn servidor
    class sqlite datos
    class firewall borde
```

Archivos: [`3-despliegue.mmd`](diagramas/3-despliegue.mmd) · [SVG](diagramas/3-despliegue.svg) · [PNG](diagramas/3-despliegue.png)

### 4. Secuencia: marcar un sabor agotado desde el móvil

El recorrido completo de un cambio: el empleado apaga el interruptor, la API guarda `disponible = false` y, cuando el cliente recarga la carta, la consulta de sabores disponibles ya no lo devuelve. Es el criterio de terminado del paso 7, verificado en un celular real.

```mermaid
%% Secuencia: el empleado marca un sabor agotado desde el movil y el sabor sale de la carta web.
sequenceDiagram
    autonumber
    actor E as Empleado
    participant M as App móvil<br/>SaboresViewModel<br/>RepositorioHelarte
    participant A as API<br/>presentacion/api.py
    participant S as ServicioCatalogo<br/>aplicacion
    participant R as RepositorioCatalogoSQL<br/>infraestructura
    participant BD as Base de datos<br/>SQLite
    participant W as Sitio web<br/>presentacion/web.py
    actor C as Cliente<br/>navegador

    rect rgb(251, 227, 231)
    Note over E,BD: 1. El empleado marca el sabor agotado desde el celular
    E->>M: Apaga el interruptor de Chocolate
    M->>A: PATCH /api/sabores/2 {"disponible": false}
    A->>S: cambiar_disponibilidad_sabor(2, False)
    S->>R: obtener_sabor(2)
    R->>BD: SELECT ... FROM sabores WHERE id = 2
    BD-->>R: Chocolate, disponible = true
    S->>R: guardar_sabor(Chocolate con disponible = False)
    R->>BD: UPDATE sabores SET disponible = false WHERE id = 2 y COMMIT
    S-->>A: Sabor actualizado
    A-->>M: 200 {"id": 2, "nombre": "Chocolate", "disponible": false}
    M-->>E: El interruptor queda apagado y dice Agotado
    end

    Note over M,A: Si la API responde con error o no hay red, el interruptor<br/>vuelve a como estaba y la app muestra el motivo.

    rect rgb(230, 239, 223)
    Note over BD,C: 2. El cliente recarga la carta web
    C->>W: GET / (recargar la página)
    W->>S: sabores(solo_disponibles=True)
    S->>R: listar_sabores(solo_disponibles=True)
    R->>BD: SELECT ... FROM sabores WHERE disponible = true
    BD-->>R: Vainilla, Pistacho
    R-->>S: [Vainilla, Pistacho]
    S-->>W: [Vainilla, Pistacho]
    W-->>C: HTML de la carta sin Chocolate
    end

    Note over A,BD: Además, cotizar o pedir Chocolate se rechaza con<br/>409 SaborNoDisponible: la regla vive en el dominio, no en la web.
```

Archivos: [`4-secuencia-sabor-agotado.mmd`](diagramas/4-secuencia-sabor-agotado.mmd) · [SVG](diagramas/4-secuencia-sabor-agotado.svg) · [PNG](diagramas/4-secuencia-sabor-agotado.png)
