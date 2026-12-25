package com.devjose.lppupuseria_api.dto.pedido;

import com.devjose.lppupuseria_api.enums.EstadoPedido;
import jakarta.validation.constraints.NotNull;

public record CambiarEstadoRequest(
        @NotNull(message = "El estado es obligatorio.")
        EstadoPedido estado
) {
}
