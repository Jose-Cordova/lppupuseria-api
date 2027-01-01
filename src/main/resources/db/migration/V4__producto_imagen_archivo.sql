-- Imagen de producto: solo el nombre del archivo (uploads/productos/<nombre>).
-- El archivo fisico vive en disco; la BD guarda unicamente el nombre generado.
ALTER TABLE productos DROP COLUMN imagen_url;
ALTER TABLE productos ADD COLUMN imagen_archivo VARCHAR(100);
