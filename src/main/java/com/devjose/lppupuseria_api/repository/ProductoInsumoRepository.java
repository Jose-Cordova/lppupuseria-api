package com.devjose.lppupuseria_api.repository;

import com.devjose.lppupuseria_api.entities.ProductoInsumo;
import com.devjose.lppupuseria_api.entities.ProductoInsumoId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ProductoInsumoRepository extends JpaRepository<ProductoInsumo, ProductoInsumoId> {
    List<ProductoInsumo> findByProducto_Id(Long productoId);
    List<ProductoInsumo> findByInsumo_Id(Long insumoId);
    //Recetas de todos los productos de una pagina, con el insumo ya cargado (evita N+1)
    @Query("select pi from ProductoInsumo pi join fetch pi.insumo where pi.producto.id in :productoIds")
    List<ProductoInsumo> findByProductoIdInConInsumo(@Param("productoIds") Collection<Long> productoIds);
}
