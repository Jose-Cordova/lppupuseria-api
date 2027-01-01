package com.devjose.lppupuseria_api;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Base de las pruebas de integración.
 * Levanta un PostgreSQL 17 real con Testcontainers (nada de H2) una sola vez
 * para todas las clases de prueba; Flyway aplica las migraciones versionadas,
 * y la app corre con un JWT de prueba. Las imágenes subidas van a una carpeta temporal.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    // Patrón singleton: el contenedor se inicia una vez y Ryuk lo limpia al terminar la JVM
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static final Path UPLOAD_DIR = crearCarpetaTemporal();

    static {
        POSTGRES.start();
    }

    private static Path crearCarpetaTemporal() {
        try {
            return Files.createTempDirectory("lppupuseria-uploads-");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void propiedadesDePrueba(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("jwt.secret", () -> "secreto-de-pruebas-lppupuseria-con-32-o-mas-bytes-2026");
        registry.add("jwt.expiration-minutes", () -> "120");
        registry.add("app.upload.dir", () -> UPLOAD_DIR.toString());
        // Habilita las estadísticas de Hibernate para contar las consultas SQL
        registry.add("spring.jpa.properties.hibernate.generate_statistics", () -> "true");
    }

    @Autowired
    protected MockMvc mockMvc;
}
