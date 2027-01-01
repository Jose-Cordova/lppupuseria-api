package com.devjose.lppupuseria_api.utils;

import com.devjose.lppupuseria_api.exceptions.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

// Guarda y elimina imagenes en disco dentro de ${app.upload.dir}/<carpeta>.
// En la BD solo se guarda el nombre generado, nunca la ruta completa.
@Component
public class FileStorageUtil {

    public static final String CARPETA_PRODUCTOS = "productos";
    public static final String RUTA_PUBLICA_PRODUCTOS = "/uploads/productos/";

    private static final Set<String> ALLOWED_EXTENSIONS =
            Set.of("jpg", "jpeg", "png", "webp", "gif", "avif");

    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024; // 5 MB

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    // Valida que el archivo sea una imagen permitida (tipo, extension y tamano)
    public void validateImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("La imagen está vacía.");
        }
        if (file.getContentType() == null || !file.getContentType().startsWith("image/")) {
            throw new BadRequestException("El archivo no es una imagen: " + file.getOriginalFilename());
        }
        if (!ALLOWED_EXTENSIONS.contains(getExtension(file.getOriginalFilename()))) {
            throw new BadRequestException("Formato de imagen no permitido: " + file.getOriginalFilename());
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new BadRequestException("La imagen supera el tamaño máximo de 5 MB: " + file.getOriginalFilename());
        }
    }

    // Guarda la imagen con un nombre unico (UUID) y devuelve ese nombre
    public String saveImage(MultipartFile file, String folder) {
        validateImage(file);
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + getExtension(file.getOriginalFilename());
        Path dir = resolveFolder(folder);
        try {
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BadRequestException("No se pudo guardar la imagen.");
        }
        return fileName;
    }

    // Elimina el archivo fisico; si falla no debe frenar la operacion de negocio
    public void deleteImage(String fileName, String folder) {
        if (fileName == null || fileName.isBlank()) {
            return;
        }
        Path dir = resolveFolder(folder);
        Path target = dir.resolve(fileName).normalize();
        // Evita borrar fuera de la carpeta (ej: "../algo")
        if (!dir.equals(target.getParent())) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            // El archivo queda huerfano, pero la operacion continua
        }
    }

    private Path resolveFolder(String folder) {
        return Paths.get(uploadDir, folder).toAbsolutePath().normalize();
    }

    private String getExtension(String originalName) {
        if (originalName == null || !originalName.contains(".")) {
            return "";
        }
        return originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase();
    }
}
