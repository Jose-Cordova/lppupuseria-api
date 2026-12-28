package com.devjose.lppupuseria_api.repository;

import com.devjose.lppupuseria_api.entities.PedidoDetalleInsumo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PedidoDetalleInsumoRepository extends JpaRepository<PedidoDetalleInsumo, Long> {
    List<PedidoDetalleInsumo> findByDetalle_Id(Long detalleId);

    //Ajustes de todos los detalles de varios pedidos, con el insumo ya cargado
    @Query("select a from PedidoDetalleInsumo a join fetch a.insumo join fetch a.detalle d where d.pedido.id in :pedidoIds")
    List<PedidoDetalleInsumo> findByPedidoIdInConInsumo(@Param("pedidoIds") Collection<Long> pedidoIds);
}
