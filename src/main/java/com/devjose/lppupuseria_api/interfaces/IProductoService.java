package com.devjose.lppupuseria_api.interfaces;

import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.producto.ProductoRequest;
import com.devjose.lppupuseria_api.dto.producto.ProductoResponse;

import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

public interface IProductoService {
    PaginacionDTO<ProductoResponse> catalogo(String texto, Pageable pagina);
    ProductoResponse getCatalogo(Long id);
    PaginacionDTO<ProductoResponse> listGestion(String texto, Boolean activo, Pageable pagina);
    ProductoResponse getGestion(Long id);
    ProductoResponse create(ProductoRequest request, MultipartFile archivo);
    ProductoResponse update(Long id, ProductoRequest request, MultipartFile archivo);
    ProductoResponse changeAsset(Long id, boolean activo);
}
