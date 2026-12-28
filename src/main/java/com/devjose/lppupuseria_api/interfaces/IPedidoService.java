package com.devjose.lppupuseria_api.interfaces;

import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.pedido.PedidoRequest;
import com.devjose.lppupuseria_api.dto.pedido.PedidoResponse;
import com.devjose.lppupuseria_api.enums.EstadoPedido;
import org.springframework.data.domain.Pageable;

public interface IPedidoService {
    PedidoResponse create(PedidoRequest request);
    PaginacionDTO<PedidoResponse> list(String texto, EstadoPedido estado, Pageable pagina);
    PedidoResponse get(Long id);
    PedidoResponse changeStatus(Long id, EstadoPedido estado);
}
