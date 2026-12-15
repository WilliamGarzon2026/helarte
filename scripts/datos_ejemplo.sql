-- Helarte: catalogo y tarifas de ejemplo (SQLite y PostgreSQL).
-- Generado por app/infraestructura/scripts_sql.py a partir de los modelos
-- SQLAlchemy. No lo edites a mano: regeneralo desde backend/ con
--     python -m app.infraestructura.scripts_sql

-- Ejecutar sobre una base recien creada con el script de esquema.

INSERT INTO presentaciones (nombre, precio_base, bolas_incluidas, toppings_incluidos, max_bolas) VALUES
  ('Cono sencillo', '6000', 1, 0, 2),
  ('Vaso doble', '11000', 2, 2, 4);

INSERT INTO sabores (nombre, categoria, recargo, disponible) VALUES
  ('Vainilla', 'estandar', '0', TRUE),
  ('Chocolate', 'estandar', '0', TRUE),
  ('Pistacho', 'premium', '2500', TRUE),
  ('Maracuyá', 'estandar', '0', FALSE);

INSERT INTO toppings (nombre, precio, disponible) VALUES
  ('Chispas de colores', '1500', TRUE),
  ('Trozos de brownie', '3500', TRUE),
  ('Fresa en trozos', '2500', TRUE),
  ('Salsa de arequipe', '2000', FALSE);

INSERT INTO tarifas (clave, valor) VALUES
  ('precio_bola_adicional', '3500');
