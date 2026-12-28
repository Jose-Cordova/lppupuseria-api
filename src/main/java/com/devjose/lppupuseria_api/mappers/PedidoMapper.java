package com.devjose.lppupuseria_api.mappers;

import com.devjose.lppupuseria_api.dto.pedido.PedidoResponse;
import com.devjose.lppupuseria_api.entities.Pedido;
import com.devjose.lppupuseria_api.entities.PedidoDetalle;
import com.devjose.lppupuseria_api.entities.PedidoDetalleInsumo;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class PedidoMapper {

    //Creacion: el pedido ya trae sus detalles y ajustes en memoria
    public PedidoResponse toResponse(Pedido pedido) {
        List<PedidoDetalle> detalles = pedido.getDetalles();
        List<PedidoDetalleInsumo> ajustes = detalles.stream()
                .flatMap(detalle -> detalle.getAjustes().stream())
                .toList();
        return toResponse(pedido, detalles, ajustes);
    }

    //Detalle o listado: detalles y ajustes vienen de consultas por lotes
    public PedidoResponse toResponse(Pedido pedido, List<PedidoDetalle> detalles, List<PedidoDetalleInsumo> ajustes) {
        Map<Long, List<PedidoDetalleInsumo>> ajustesPorDetalle = ajustes.stream()
                .collect(Collectors.groupingBy(ajuste -> ajuste.getDetalle().getId()));

        List<PedidoResponse.DetalleResponse> detallesResponse = detalles.stream()
                .sorted(Comparator.comparing(PedidoDetalle::getId))
                .map(detalle -> toDetalle(detalle, ajustesPorDetalle.getOrDefault(detalle.getId(), List.of())))
                .toList();

        return new PedidoResponse(
                pedido.getId(),
                pedido.getClienteNombre(),
                pedido.getClienteTelefono(),
                pedido.getEstado(),
                pedido.getTotal(),
                pedido.getNotas(),
                pedido.getCreadoEn(),
                pedido.getActualizadoEn(),
                detallesResponse);
    }

    public List<PedidoResponse> toResponseList(List<Pedido> pedidos,
                                               List<PedidoDetalle> detalles,
                                               List<PedidoDetalleInsumo> ajustes) {
        Map<Long, List<PedidoDetalle>> detallesPorPedido = detalles.stream()
                .collect(Collectors.groupingBy(detalle -> detalle.getPedido().getId()));
        Map<Long, List<PedidoDetalleInsumo>> ajustesPorPedido = ajustes.stream()
                .collect(Collectors.groupingBy(ajuste -> ajuste.getDetalle().getPedido().getId()));

        return pedidos.stream()
                .map(pedido -> toResponse(
                        pedido,
                        detallesPorPedido.getOrDefault(pedido.getId(), List.of()),
                        ajustesPorPedido.getOrDefault(pedido.getId(), List.of())))
                .toList();
    }

    private PedidoResponse.DetalleResponse toDetalle(PedidoDetalle detalle, List<PedidoDetalleInsumo> ajustes) {
        List<PedidoResponse.AjusteResponse> ajustesResponse = ajustes.stream()
                .sorted(Comparator.comparing(PedidoDetalleInsumo::getId))
                .map(ajuste -> new PedidoResponse.AjusteResponse(
                        ajuste.getInsumo().getId(),
                        ajuste.getInsumo().getNombre(),
                        ajuste.getTipo(),
                        ajuste.getCantidad()))
                .toList();

        return new PedidoResponse.DetalleResponse(
                detalle.getId(),
                detalle.getProducto().getId(),
                detalle.getProducto().getNombre(),
                detalle.getCantidad(),
                detalle.getPrecioUnitario(),
                detalle.getSubtotal(),
                ajustesResponse);
    }
}
