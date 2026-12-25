package com.devjose.lppupuseria_api.dto.insumo;

import java.math.BigDecimal;
import java.time.Instant;

public record InsumoResponse(
        Long id,
        String nombre,
        String unidadMedida,
        BigDecimal stockActual,
        BigDecimal stockMinimo,
        BigDecimal precioExtra,
        boolean activo,
        Instant creadoEn,
        Instant actualizadoEn
) {
}
