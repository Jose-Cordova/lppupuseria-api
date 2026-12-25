package com.devjose.lppupuseria_api.dto.pedido;

import com.devjose.lppupuseria_api.enums.EstadoPedido;
import com.devjose.lppupuseria_api.enums.TipoAjuste;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PedidoResponse(
        Long id,
        String clienteNombre,
        String clienteTelefono,
        EstadoPedido estado,
        BigDecimal total,
        String notas,
        Instant creadoEn,
        Instant actualizadoEn,
        List<DetalleResponse> detalles
) {
    public record DetalleResponse(
            Long id,
            Long productoId,
            String productoNombre,
            Integer cantidad,
            BigDecimal precioUnitario,
            BigDecimal subtotal,
            List<AjusteResponse> ajustes
    ) {
    }
    public record AjusteResponse(
            Long insumoId,
            String insumoNombre,
            TipoAjuste tipo,
            BigDecimal cantidad
    ) {
    }
}
