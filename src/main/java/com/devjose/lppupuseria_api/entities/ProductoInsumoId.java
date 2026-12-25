package com.devjose.lppupuseria_api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ProductoInsumoId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "producto_id")
    private Long productoId;
    @Column(name = "insumo_id")
    private Long insumoId;
}
