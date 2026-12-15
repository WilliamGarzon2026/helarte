# Scripts de base de datos

| Archivo | Contenido |
|---|---|
| `esquema_sqlite.sql` | DDL completo (9 tablas e índices) para SQLite |
| `esquema_postgresql.sql` | El mismo esquema en dialecto PostgreSQL (`SERIAL`, `NUMERIC(12, 2)`, `TIMESTAMP`) |
| `datos_ejemplo.sql` | Catálogo y tarifas de ejemplo: 2 presentaciones, 4 sabores, 4 toppings y el precio de la bola adicional. Válido en los dos motores |

## De dónde salen

No se escriben a mano. Los genera `backend/app/infraestructura/scripts_sql.py`:

- el esquema, compilando los modelos SQLAlchemy de `modelos_orm.py` con el
  dialecto de cada motor;
- los datos, ejecutando `sembrar_datos_de_ejemplo()` (la misma función que usa
  la API al arrancar) sobre una base en memoria y volcando sus filas.

La prueba `backend/tests/test_scripts_sql.py` falla si los archivos de esta
carpeta no coinciden con lo que generan los modelos, y además crea una base
SQLite solo con estos scripts y comprueba que la API la usa: lista el
catálogo, cotiza, registra un pedido y lo avanza.

## Regenerarlos

Después de cambiar un modelo o los datos de ejemplo, desde `backend/` con el
entorno virtual activo:

```bash
python -m app.infraestructura.scripts_sql
```

## Usarlos

La API no los necesita: si la base está vacía crea las tablas y siembra los
datos ella sola. Sirven para crear la base sin Python, para revisarla o para
entregarla a un DBA.

**SQLite** (con el cliente `sqlite3`, o desde Python):

```bash
sqlite3 helarte.db < scripts/esquema_sqlite.sql
sqlite3 helarte.db < scripts/datos_ejemplo.sql
```

```bash
python -c "import sqlite3; c = sqlite3.connect('helarte.db'); [c.executescript(open(f, encoding='utf-8').read()) for f in ('scripts/esquema_sqlite.sql', 'scripts/datos_ejemplo.sql')]; c.commit()"
```

Luego se apunta la API a esa base: `HELARTE_BD_URL=sqlite:///ruta/a/helarte.db`.

**PostgreSQL**:

```bash
createdb helarte
psql -d helarte -f scripts/esquema_postgresql.sql
psql -d helarte -f scripts/datos_ejemplo.sql
```

y `HELARTE_BD_URL=postgresql+psycopg://usuario:clave@localhost/helarte`
(requiere instalar un driver, p. ej. `pip install "psycopg[binary]"`).

`datos_ejemplo.sql` es para una base recién creada: no fija los ids
autoincrementales, que toman 1, 2, 3… en el orden de inserción. Así la
secuencia de PostgreSQL queda lista para los sabores y toppings que se creen
después.

El script de PostgreSQL se genera con el dialecto oficial de SQLAlchemy, pero
no se ha ejecutado contra un servidor PostgreSQL real; el de SQLite sí, en
cada corrida de las pruebas.
