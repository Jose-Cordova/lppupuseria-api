package com.devjose.lppupuseria_api.repository;

import com.devjose.lppupuseria_api.entities.PedidoDetalle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PedidoDetalleRepository extends JpaRepository<PedidoDetalle, Long> {
    List<PedidoDetalle> findByPedido_Id(Long pedidoId);
}
