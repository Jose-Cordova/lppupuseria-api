package com.devjose.lppupuseria_api.repository;

import com.devjose.lppupuseria_api.entities.Pedido;
import com.devjose.lppupuseria_api.enums.EstadoPedido;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    List<Pedido> findByEstadoOrderByCreadoEnAsc(EstadoPedido estado);
}
