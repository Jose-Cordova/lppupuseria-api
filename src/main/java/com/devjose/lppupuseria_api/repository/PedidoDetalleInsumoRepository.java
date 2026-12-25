package com.devjose.lppupuseria_api.repository;

import com.devjose.lppupuseria_api.entities.PedidoDetalleInsumo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PedidoDetalleInsumoRepository extends JpaRepository<PedidoDetalleInsumo, Long> {
    List<PedidoDetalleInsumo> findByDetalle_Id(Long detalleId);
}
