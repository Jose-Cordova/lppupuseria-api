package com.devjose.lppupuseria_api.dto.insumo;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record InsumoRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre no debe superar 100 caracteres.")
        String nombre,

        @NotBlank(message = "La unidad de medida es obligatoria.")
        @Size(max = 30, message = "La unidad de medida no debe superar 30 caracteres.")
        String unidadMedida,

        @NotNull(message = "El stock actual es obligatorio.")
        @DecimalMin(value = "0.000", message = "El stock actual no puede ser negativo.")
        @Digits(integer = 7, fraction = 3, message = "El stock actual admite máximo 7 enteros y 3 decimales.")
        BigDecimal stockActual,

        @NotNull(message = "El stock mínimo es obligatorio.")
        @DecimalMin(value = "0.000", message = "El stock mínimo no puede ser negativo.")
        @Digits(integer = 7, fraction = 3, message = "El stock mínimo admite máximo 7 enteros y 3 decimales.")
        BigDecimal stockMinimo,

        @NotNull(message = "El precio extra es obligatorio.")
        @DecimalMin(value = "0.00", message = "El precio extra no puede ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "El precio extra admite máximo 8 enteros y 2 decimales.")
        BigDecimal precioExtra
) {
}
