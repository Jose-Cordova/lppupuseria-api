package com.devjose.lppupuseria_api.dto.producto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ProductoResponse(
        Long id,
        String nombre,
        String descripcion,
        BigDecimal precio,
        String imagenUrl,
        boolean activo,
        Instant creadoEn,
        Instant actualizadoEn,
        List<RecetaItemResponse> insumos
) {
    public record RecetaItemResponse(
            Long insumoId,
            String insumoNombre,
            String unidadMedida,
            BigDecimal cantidad,
            BigDecimal precioExtra
    ) {
    }
}
