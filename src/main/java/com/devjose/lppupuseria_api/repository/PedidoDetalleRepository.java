package com.devjose.lppupuseria_api.repository;

import com.devjose.lppupuseria_api.entities.PedidoDetalle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PedidoDetalleRepository extends JpaRepository<PedidoDetalle, Long> {
    List<PedidoDetalle> findByPedido_Id(Long pedidoId);
    //Detalles de varios pedidos con el producto ya cargado
    @Query("select d from PedidoDetalle d join fetch d.producto where d.pedido.id in :pedidoIds")
    List<PedidoDetalle> findByPedidoIdInConProducto(@Param("pedidoIds") Collection<Long> pedidoIds);
}
