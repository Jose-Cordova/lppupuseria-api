package com.devjose.lppupuseria_api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;

@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String secret,
        long expirationMinutes
) {
    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException(
                    "La propiedad jwt.secret es obligatoria y debe tener al menos 32 bytes (256 bits) para HS256.");
        }
        if (expirationMinutes <= 0) {
            throw new IllegalArgumentException(
                    "La propiedad jwt.expiration-minutes debe ser mayor que 0.");
        }
    }
}
