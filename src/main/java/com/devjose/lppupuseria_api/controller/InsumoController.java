package com.devjose.lppupuseria_api.controller;

import com.devjose.lppupuseria_api.dto.ActivoRequest;
import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.insumo.InsumoRequest;
import com.devjose.lppupuseria_api.dto.insumo.InsumoResponse;
import com.devjose.lppupuseria_api.interfaces.IInsumoService;
import com.devjose.lppupuseria_api.utils.Paginacion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class InsumoController {

    private static final Map<String, String> ORDEN_PERMITIDO = Map.of(
            "nombre", "nombre",
            "stockActual", "stockActual",
            "stockMinimo", "stockMinimo",
            "precioExtra", "precioExtra",
            "activo", "activo",
            "actualizadoEn", "actualizadoEn");
    private static final Sort ORDEN_DEFECTO = Sort.by(Sort.Order.asc("nombre"), Sort.Order.asc("id"));

    private final IInsumoService insumoService;

    @GetMapping("/insumos")
    public PaginacionDTO<InsumoResponse> list(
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
        return insumoService.list(texto, activo,
                Paginacion.crear(pagina, tamano, orden, ORDEN_PERMITIDO, ORDEN_DEFECTO));
    }

    @GetMapping("/insumos/activos")
    public List<InsumoResponse> listAssets() {
        return insumoService.listAssets();
    }

    @GetMapping("/insumos/{id}")
    public InsumoResponse get(@PathVariable Long id) {
        return insumoService.get(id);
    }

    @PostMapping("/insumos")
    public ResponseEntity<InsumoResponse> create(@Valid @RequestBody InsumoRequest request) {
        InsumoResponse creado = insumoService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @PutMapping("/insumos/{id}")
    public InsumoResponse update(@PathVariable Long id, @Valid @RequestBody InsumoRequest request) {
        return insumoService.update(id, request);
    }

    @PatchMapping("/insumos/{id}/activo")
    public InsumoResponse changeAsset(@PathVariable Long id, @Valid @RequestBody ActivoRequest request) {
        return insumoService.changeAsset(id, request.activo());
    }
}
