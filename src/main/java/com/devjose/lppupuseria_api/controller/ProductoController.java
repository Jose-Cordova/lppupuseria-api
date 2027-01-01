package com.devjose.lppupuseria_api.controller;

import com.devjose.lppupuseria_api.dto.ActivoRequest;
import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.producto.ProductoRequest;
import com.devjose.lppupuseria_api.dto.producto.ProductoResponse;
import com.devjose.lppupuseria_api.interfaces.IProductoService;
import com.devjose.lppupuseria_api.utils.Paginacion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ProductoController {
    private static final Map<String, String> ORDEN_PERMITIDO = Map.of(
            "nombre", "nombre",
            "precio", "precio");
    private static final Sort ORDEN_DEFECTO = Sort.by(Sort.Order.asc("nombre"), Sort.Order.asc("id"));

    private final IProductoService productoService;

    @GetMapping("/productos")
    public PaginacionDTO<ProductoResponse> catalogo(
            @RequestParam(required = false)
            @Size(max = 100, message = "El texto de búsqueda no debe superar 100 caracteres.")
            String texto,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "La página no puede ser negativa.")
            Integer pagina,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "El tamaño de página debe ser al menos 1.")
            @Max(value = 100, message = "El tamaño de página no debe superar 100.")
            Integer tamano,
            @RequestParam(required = false) String orden) {
        return productoService.catalogo(texto,
                Paginacion.crear(pagina, tamano, orden, ORDEN_PERMITIDO, ORDEN_DEFECTO));
    }

    @GetMapping("/productos/{id}")
    public ProductoResponse getCatalogo(@PathVariable Long id) {
        return productoService.getCatalogo(id);
    }

    @GetMapping("/productos/gestion")
    public PaginacionDTO<ProductoResponse> listGestion(
            @RequestParam(required = false)
            @Size(max = 100, message = "El texto de búsqueda no debe superar 100 caracteres.")
            String texto,
            @RequestParam(required = false) Boolean activo,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "La página no puede ser negativa.")
            Integer pagina,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "El tamaño de página debe ser al menos 1.")
            @Max(value = 100, message = "El tamaño de página no debe superar 100.")
            Integer tamano,
            @RequestParam(required = false) String orden) {
        return productoService.listGestion(texto, activo,
                Paginacion.crear(pagina, tamano, orden, ORDEN_PERMITIDO, ORDEN_DEFECTO));
    }

    @GetMapping("/productos/gestion/{id}")
    public ProductoResponse getGestion(@PathVariable Long id) {
        return productoService.getGestion(id);
    }

    @PostMapping(value = "/productos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductoResponse> create(
            @Valid @RequestPart("dto") ProductoRequest request,
            @RequestPart(value = "archivo", required = false) MultipartFile archivo) {
        ProductoResponse creado = productoService.create(request, archivo);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @PutMapping(value = "/productos/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProductoResponse update(@PathVariable Long id,
                                   @Valid @RequestPart("dto") ProductoRequest request,
                                   @RequestPart(value = "archivo", required = false) MultipartFile archivo) {
        return productoService.update(id, request, archivo);
    }

    @PatchMapping("/productos/{id}/activo")
    public ProductoResponse changeAsset(@PathVariable Long id, @Valid @RequestBody ActivoRequest request) {
        return productoService.changeAsset(id, request.activo());
    }
}
