package com.devjose.lppupuseria_api.controller;

import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.pedido.CambiarEstadoRequest;
import com.devjose.lppupuseria_api.dto.pedido.PedidoRequest;
import com.devjose.lppupuseria_api.dto.pedido.PedidoResponse;
import com.devjose.lppupuseria_api.enums.EstadoPedido;
import com.devjose.lppupuseria_api.interfaces.IPedidoService;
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
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PedidoController {

    private static final Map<String, String> ORDEN_PERMITIDO = Map.of(
            "creadoEn", "creadoEn",
            "actualizadoEn", "actualizadoEn",
            "estado", "estado",
            "total", "total",
            "clienteNombre", "clienteNombre");
    //Por defecto: orden de llegada (el mas antiguo primero)
    private static final Sort ORDEN_LLEGADA = Sort.by(Sort.Order.asc("creadoEn"), Sort.Order.asc("id"));

    private final IPedidoService pedidoService;

    @PostMapping("/pedidos")
    public ResponseEntity<PedidoResponse> create(@Valid @RequestBody PedidoRequest request) {
        PedidoResponse creado = pedidoService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @GetMapping("/pedidos")
    public PaginacionDTO<PedidoResponse> list(
            @RequestParam(required = false)
            @Size(max = 100, message = "El texto de búsqueda no debe superar 100 caracteres.")
            String texto,
            @RequestParam(required = false) EstadoPedido estado,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "La página no puede ser negativa.")
            Integer pagina,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "El tamaño de página debe ser al menos 1.")
            @Max(value = 100, message = "El tamaño de página no debe superar 100.")
            Integer tamano,
            @RequestParam(required = false) String orden) {
        return pedidoService.list(texto, estado,
                Paginacion.crear(pagina, tamano, orden, ORDEN_PERMITIDO, ORDEN_LLEGADA));
    }

    @GetMapping("/pedidos/{id}")
    public PedidoResponse get(@PathVariable Long id) {
        return pedidoService.get(id);
    }

    @PatchMapping("/pedidos/{id}/estado")
    public PedidoResponse changeStatus(@PathVariable Long id,
                                       @Valid @RequestBody CambiarEstadoRequest request) {
        return pedidoService.changeStatus(id, request.estado());
    }
}
