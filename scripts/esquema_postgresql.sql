-- Helarte: esquema de la base de datos para PostgreSQL.
-- Generado por app/infraestructura/scripts_sql.py a partir de los modelos
-- SQLAlchemy. No lo edites a mano: regeneralo desde backend/ con
--     python -m app.infraestructura.scripts_sql

CREATE TABLE pedidos (
	id SERIAL NOT NULL,
	codigo VARCHAR(20) NOT NULL,
	estado VARCHAR(20) NOT NULL,
	creado_en TIMESTAMP WITHOUT TIME ZONE NOT NULL,
	PRIMARY KEY (id)
);

CREATE UNIQUE INDEX ix_pedidos_codigo ON pedidos (codigo);

CREATE INDEX ix_pedidos_estado ON pedidos (estado);

CREATE TABLE presentaciones (
	id SERIAL NOT NULL,
	nombre VARCHAR(80) NOT NULL,
	precio_base NUMERIC(12, 2) NOT NULL,
	bolas_incluidas INTEGER NOT NULL,
	toppings_incluidos INTEGER NOT NULL,
	max_bolas INTEGER NOT NULL,
	PRIMARY KEY (id),
	UNIQUE (nombre)
);

CREATE TABLE sabores (
	id SERIAL NOT NULL,
	nombre VARCHAR(80) NOT NULL,
	categoria VARCHAR(20) NOT NULL,
	recargo NUMERIC(12, 2) NOT NULL,
	disponible BOOLEAN NOT NULL,
	PRIMARY KEY (id),
	UNIQUE (nombre)
);

CREATE TABLE tarifas (
	clave VARCHAR(50) NOT NULL,
	valor NUMERIC(12, 2) NOT NULL,
	PRIMARY KEY (clave)
);

CREATE TABLE toppings (
	id SERIAL NOT NULL,
	nombre VARCHAR(80) NOT NULL,
	precio NUMERIC(12, 2) NOT NULL,
	disponible BOOLEAN NOT NULL,
	PRIMARY KEY (id),
	UNIQUE (nombre)
);

CREATE TABLE helados (
	id SERIAL NOT NULL,
	presentacion_id INTEGER NOT NULL,
	PRIMARY KEY (id),
	FOREIGN KEY(presentacion_id) REFERENCES presentaciones (id)
);

CREATE TABLE helado_sabores (
	helado_id INTEGER NOT NULL,
	posicion INTEGER NOT NULL,
	sabor_id INTEGER NOT NULL,
	PRIMARY KEY (helado_id, posicion),
	FOREIGN KEY(helado_id) REFERENCES helados (id),
	FOREIGN KEY(sabor_id) REFERENCES sabores (id)
);

CREATE TABLE helado_toppings (
	helado_id INTEGER NOT NULL,
	posicion INTEGER NOT NULL,
	topping_id INTEGER NOT NULL,
	PRIMARY KEY (helado_id, posicion),
	FOREIGN KEY(helado_id) REFERENCES helados (id),
	FOREIGN KEY(topping_id) REFERENCES toppings (id)
);

CREATE TABLE lineas_pedido (
	id SERIAL NOT NULL,
	pedido_id INTEGER NOT NULL,
	posicion INTEGER NOT NULL,
	helado_id INTEGER NOT NULL,
	precio NUMERIC(12, 2) NOT NULL,
	PRIMARY KEY (id),
	FOREIGN KEY(pedido_id) REFERENCES pedidos (id),
	FOREIGN KEY(helado_id) REFERENCES helados (id)
);

CREATE INDEX ix_lineas_pedido_pedido_id ON lineas_pedido (pedido_id);
