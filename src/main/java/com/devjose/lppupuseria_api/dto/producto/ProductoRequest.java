package com.devjose.lppupuseria_api.dto.producto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record ProductoRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre no debe superar 100 caracteres.")
        String nombre,

        @Size(max = 255, message = "La descripción no debe superar 255 caracteres.")
        String descripcion,

        @NotNull(message = "El precio es obligatorio.")
        @DecimalMin(value = "0.00", message = "El precio no puede ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "El precio admite máximo 8 enteros y 2 decimales.")
        BigDecimal precio,

        @NotEmpty(message = "La receta debe incluir al menos un insumo.")
        @Valid
        List<RecetaItem> insumos,

        // Al editar: true quita la imagen actual (si tambien llega un archivo, gana el archivo nuevo)
        Boolean quitarImagen
) {
    public record RecetaItem(
            @NotNull(message = "El id del insumo es obligatorio.")
            @Positive(message = "El id del insumo debe ser positivo.")
            Long insumoId,

            @NotNull(message = "La cantidad del insumo es obligatoria.")
            @DecimalMin(value = "0.001", message = "La cantidad del insumo debe ser mayor que 0.")
            @Digits(integer = 7, fraction = 3, message = "La cantidad admite máximo 7 enteros y 3 decimales.")
            BigDecimal cantidad
    ) {
    }
}
