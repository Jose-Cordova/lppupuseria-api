-- Se elimina la auditoría de última actualización: no se muestra en la aplicación.
ALTER TABLE productos DROP COLUMN actualizado_en;
ALTER TABLE insumos DROP COLUMN actualizado_en;
ALTER TABLE pedidos DROP COLUMN actualizado_en;
