package com.devjose.lppupuseria_api.repository;

import com.devjose.lppupuseria_api.entities.ProductoInsumo;
import com.devjose.lppupuseria_api.entities.ProductoInsumoId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoInsumoRepository extends JpaRepository<ProductoInsumo, ProductoInsumoId> {
    List<ProductoInsumo> findByProducto_Id(Long productoId);
    List<ProductoInsumo> findByInsumo_Id(Long insumoId);
}
