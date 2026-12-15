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
PATCH  /api/sabores/{id}       → marcar disponible o agotado
GET    /api/tarifas            → tarifas vigentes, para mostrarlas antes de editar
PUT    /api/tarifas            → administración, desde el escritorio
```
