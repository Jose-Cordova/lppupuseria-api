package com.devjose.lppupuseria_api.dto;

import jakarta.validation.constraints.NotNull;

public record ActivoRequest(
        @NotNull(message = "El estado activo es obligatorio.")
        Boolean activo
) {
}
