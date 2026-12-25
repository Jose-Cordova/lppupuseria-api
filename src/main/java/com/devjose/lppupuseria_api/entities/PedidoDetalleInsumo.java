package com.devjose.lppupuseria_api.entities;

import com.devjose.lppupuseria_api.enums.TipoAjuste;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(
        name = "pedido_detalle_insumos",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_pdi_detalle_insumo_tipo",
                columnNames = {"detalle_id", "insumo_id", "tipo"}
        )
)
@Getter
@Setter
@NoArgsConstructor
public class PedidoDetalleInsumo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoAjuste tipo;
    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal cantidad;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "detalle_id", nullable = false)
    private PedidoDetalle detalle;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "insumo_id", nullable = false)
    private Insumo insumo;
}
