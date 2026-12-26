package com.devjose.lppupuseria_api.mappers;

import com.devjose.lppupuseria_api.dto.insumo.InsumoRequest;
import com.devjose.lppupuseria_api.dto.insumo.InsumoResponse;
import com.devjose.lppupuseria_api.entities.Insumo;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class InsumoMapper {
    public Insumo toEntity(InsumoRequest request) {
        Insumo insumo = new Insumo();
        applyChanges(insumo, request);
        return insumo;
    }

    //Copia los campos editables al insumo existente
    public void applyChanges(Insumo insumo, InsumoRequest request) {
        insumo.setNombre(request.nombre().trim());
        insumo.setUnidadMedida(request.unidadMedida().trim());
        insumo.setStockActual(request.stockActual());
        insumo.setStockMinimo(request.stockMinimo());
        insumo.setPrecioExtra(request.precioExtra());
    }

    public InsumoResponse toResponse(Insumo insumo) {
        return new InsumoResponse(
                insumo.getId(),
                insumo.getNombre(),
                insumo.getUnidadMedida(),
                insumo.getStockActual(),
                insumo.getStockMinimo(),
                insumo.getPrecioExtra(),
                insumo.isActivo(),
                insumo.getCreadoEn(),
                insumo.getActualizadoEn());
    }

    //Mapea la lista para la paginacion
    public List<InsumoResponse> toResponseList(List<Insumo> insumos) {
        return insumos.stream()
                .map(this::toResponse)
                .toList();
    }
}
