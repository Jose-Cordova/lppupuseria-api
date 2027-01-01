package com.devjose.lppupuseria_api.config;

import jakarta.servlet.MultipartConfigElement;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

// Sirve los archivos subidos (imagenes de productos) desde la carpeta app.upload.dir
// y define el limite de subida (5 MB por imagen) sin depender de application.properties.
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String ubicacion = Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
        if (!ubicacion.endsWith("/")) {
            ubicacion += "/";
        }
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(ubicacion);
    }

    @Bean
    public MultipartConfigElement multipartConfigElement() {
        long maxArchivo = 5L * 1024 * 1024; // 5 MB
        long maxSolicitud = 8L * 1024 * 1024; // 8 MB (imagen + JSON del producto)
        return new MultipartConfigElement("", maxArchivo, maxSolicitud, 0);
    }
}
