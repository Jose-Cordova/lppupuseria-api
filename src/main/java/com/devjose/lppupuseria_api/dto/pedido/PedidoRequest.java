package com.devjose.lppupuseria_api.dto.pedido;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record PedidoRequest(
        @NotBlank(message = "El nombre del cliente es obligatorio.")
        @Size(max = 100, message = "El nombre del cliente no debe superar 100 caracteres.")
        String clienteNombre,

        @Size(max = 20, message = "El teléfono no debe superar 20 caracteres.")
        String clienteTelefono,

        @Size(max = 300, message = "Las notas no deben superar 300 caracteres.")
        String notas,

        @NotEmpty(message = "El pedido debe incluir al menos un producto.")
        @Valid
        List<ItemRequest> items
) {
    public record ItemRequest(
            @NotNull(message = "El id del producto es obligatorio.")
            @Positive(message = "El id del producto debe ser positivo.")
            Long productoId,

            @NotNull(message = "La cantidad es obligatoria.")
            @Min(value = 1, message = "La cantidad debe ser al menos 1.")
            Integer cantidad,

            @Valid
            List<@NotNull(message = "El id del insumo a quitar no puede ser nulo.")
            @Positive(message = "El id del insumo a quitar debe ser positivo.") Long> quitarInsumoIds,

            @Valid
            List<AgregarInsumoRequest> agregarInsumos
    ) {
    }
    public record AgregarInsumoRequest(
            @NotNull(message = "El id del insumo a agregar es obligatorio.")
            @Positive(message = "El id del insumo a agregar debe ser positivo.")
            Long insumoId,

            @NotNull(message = "La cantidad del insumo a agregar es obligatoria.")
            @DecimalMin(value = "0.001", message = "La cantidad del insumo a agregar debe ser mayor que 0.")
            @Digits(integer = 7, fraction = 3, message = "La cantidad admite máximo 7 enteros y 3 decimales.")
            BigDecimal cantidad
    ) {
    }
}
