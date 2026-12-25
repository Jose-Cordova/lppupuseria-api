package com.devjose.lppupuseria_api.dto.auth;

public record LoginResponse(
        String token,
        String tipo,
        String email,
        String nombre,
        String rol
) {
}
