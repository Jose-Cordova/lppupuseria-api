package com.devjose.lppupuseria_api.interfaces;

import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.insumo.InsumoRequest;
import com.devjose.lppupuseria_api.dto.insumo.InsumoResponse;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface IInsumoService {
    PaginacionDTO<InsumoResponse> list(String texto, Boolean activo, Pageable pagina);
    List<InsumoResponse> listAssets();
    InsumoResponse get(Long id);
    InsumoResponse create(InsumoRequest request);
    InsumoResponse update(Long id, InsumoRequest request);
    InsumoResponse changeAsset(Long id, boolean activo);
}
