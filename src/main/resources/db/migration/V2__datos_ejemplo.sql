-- ============================================================
-- LPPupuseria - Datos de ejemplo
--
-- Usuarios de prueba:
--   admin@lppupuseria.com    / Admin1234     (ADMIN)
--   vendedor@lppupuseria.com / Vendedor1234  (VENDEDOR)
-- ============================================================

INSERT INTO usuarios (nombre, email, password_hash, rol) VALUES
('Administrador', 'admin@lppupuseria.com',    '$2a$10$e7/f74wwKm7BYhyIM6bF/eX./DUzw/r13tRJK.ZJU8tZa450sW.3W', 'ADMIN'),
('Vendedor',      'vendedor@lppupuseria.com', '$2a$10$BcHvN0MO98kneFwwdFHSienfeuT8vpDltS/BZP0CaeBrnyyzaXt2W', 'VENDEDOR');

INSERT INTO insumos (nombre, unidad_medida, stock_actual, stock_minimo, precio_extra) VALUES
('Masa de maíz', 'oz', 500.000, 100.000, 0.00),
('Queso',        'oz', 300.000,  50.000, 0.25),
('Frijol',       'oz', 250.000,  50.000, 0.15),
('Chicharrón',   'oz', 200.000,  40.000, 0.30),
('Loroco',       'oz',  80.000,  20.000, 0.35);

INSERT INTO productos (nombre, descripcion, precio) VALUES
('Pupusa de queso',             'Pupusa rellena de queso fresco',                   0.65),
('Pupusa de frijol con queso',  'Pupusa rellena de frijol y queso',                 0.75),
('Pupusa revuelta',             'Pupusa rellena de queso, frijol y chicharrón',     0.90),
('Pupusa de loroco con queso',  'Pupusa rellena de loroco y queso',                 0.85),
('Pupusa de chicharrón',        'Pupusa rellena de chicharrón',                     0.80);

INSERT INTO producto_insumos (producto_id, insumo_id, cantidad)
SELECT p.id, i.id, v.cantidad
FROM (VALUES
    ('Pupusa de queso',            'Masa de maíz', 2.000),
    ('Pupusa de queso',            'Queso',        1.000),
    ('Pupusa de frijol con queso', 'Masa de maíz', 2.000),
    ('Pupusa de frijol con queso', 'Frijol',       1.000),
    ('Pupusa de frijol con queso', 'Queso',        1.000),
    ('Pupusa revuelta',            'Masa de maíz', 2.000),
    ('Pupusa revuelta',            'Queso',        1.000),
    ('Pupusa revuelta',            'Frijol',       1.000),
    ('Pupusa revuelta',            'Chicharrón',   1.000),
    ('Pupusa de loroco con queso', 'Masa de maíz', 2.000),
    ('Pupusa de loroco con queso', 'Queso',        1.000),
    ('Pupusa de loroco con queso', 'Loroco',       0.500),
    ('Pupusa de chicharrón',       'Masa de maíz', 2.000),
    ('Pupusa de chicharrón',       'Chicharrón',   1.500)
) AS v(producto, insumo, cantidad)
JOIN productos p ON p.nombre = v.producto
JOIN insumos i ON i.nombre = v.insumo;
