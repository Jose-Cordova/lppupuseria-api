package com.devjose.lppupuseria_api.repository;

import com.devjose.lppupuseria_api.entities.Producto;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long>, JpaSpecificationExecutor<Producto> {
    Optional<Producto> findByNombre(String nombre);
    boolean existsByNombre(String nombre);
    boolean existsByNombreAndIdNot(String nombre, Long id);
    List<Producto> findByActivoTrueOrderByNombreAsc();
    //Producto con su receta y cada insumo cargados en una sola consulta (detalle)
    @EntityGraph(attributePaths = {"insumos", "insumos.insumo"})
    @Query("select p from Producto p where p.id = :id")
    Optional<Producto> findByIdConInsumos(@Param("id") Long id);
}
