package com.devjose.lppupuseria_api.service;

import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.pedido.PedidoRequest;
import com.devjose.lppupuseria_api.dto.pedido.PedidoResponse;
import com.devjose.lppupuseria_api.entities.Insumo;
import com.devjose.lppupuseria_api.entities.Pedido;
import com.devjose.lppupuseria_api.entities.PedidoDetalle;
import com.devjose.lppupuseria_api.entities.PedidoDetalleInsumo;
import com.devjose.lppupuseria_api.entities.Producto;
import com.devjose.lppupuseria_api.entities.ProductoInsumo;
import com.devjose.lppupuseria_api.enums.EstadoPedido;
import com.devjose.lppupuseria_api.enums.TipoAjuste;
import com.devjose.lppupuseria_api.exceptions.BadRequestException;
import com.devjose.lppupuseria_api.exceptions.ConflictException;
import com.devjose.lppupuseria_api.exceptions.ResourceNotFoundException;
import com.devjose.lppupuseria_api.interfaces.IPedidoService;
import com.devjose.lppupuseria_api.mappers.PedidoMapper;
import com.devjose.lppupuseria_api.repository.InsumoRepository;
import com.devjose.lppupuseria_api.repository.PedidoDetalleInsumoRepository;
import com.devjose.lppupuseria_api.repository.PedidoDetalleRepository;
import com.devjose.lppupuseria_api.repository.PedidoRepository;
import com.devjose.lppupuseria_api.repository.ProductoRepository;
import com.devjose.lppupuseria_api.utils.Filtros;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PedidoService implements IPedidoService {

    private static final Map<EstadoPedido, Set<EstadoPedido>> TRANSICIONES = Map.of(
            EstadoPedido.PENDIENTE, EnumSet.of(EstadoPedido.EN_PREPARACION, EstadoPedido.CANCELADO),
            EstadoPedido.EN_PREPARACION, EnumSet.of(EstadoPedido.LISTO, EstadoPedido.CANCELADO),
            EstadoPedido.LISTO, EnumSet.of(EstadoPedido.ENTREGADO, EstadoPedido.CANCELADO),
            EstadoPedido.ENTREGADO, EnumSet.noneOf(EstadoPedido.class),
            EstadoPedido.CANCELADO, EnumSet.noneOf(EstadoPedido.class));

    private final PedidoRepository pedidoRepository;
    private final PedidoDetalleRepository pedidoDetalleRepository;
    private final PedidoDetalleInsumoRepository pedidoDetalleInsumoRepository;
    private final ProductoRepository productoRepository;
    private final InsumoRepository insumoRepository;
    private final PedidoMapper pedidoMapper;

    @Override
    @Transactional
    public PedidoResponse create(PedidoRequest request) {
        Map<Long, Producto> productos = resolverProductos(request.items());
        Map<Long, Insumo> insumosExtra = resolverInsumosExtra(request.items());

        Pedido pedido = new Pedido();
        pedido.setClienteNombre(request.clienteNombre().trim());
        pedido.setClienteTelefono(trimOrNull(request.clienteTelefono()));
        pedido.setNotas(trimOrNull(request.notas()));
        pedido.setEstado(EstadoPedido.PENDIENTE);

        Map<Long, BigDecimal> demanda = new LinkedHashMap<>();
        Map<Long, Insumo> insumosUsados = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;

        for (PedidoRequest.ItemRequest item : request.items()) {
            Producto producto = productos.get(item.productoId());
            Map<Long, ProductoInsumo> receta = new HashMap<>();
            for (ProductoInsumo pi : producto.getInsumos()) {
                receta.put(pi.getInsumo().getId(), pi);
            }
            Set<Long> quitar = resolverQuitar(item, producto, receta);
            Map<Long, BigDecimal> agregar = resolverAgregar(item, insumosExtra, quitar);
            BigDecimal cantidad = BigDecimal.valueOf(item.cantidad());

            //Precio unitario congelado: precio del producto + extras (quitar no descuenta)
            BigDecimal precioUnitario = producto.getPrecio();
            for (Map.Entry<Long, BigDecimal> extra : agregar.entrySet()) {
                Insumo insumo = insumosExtra.get(extra.getKey());
                precioUnitario = precioUnitario.add(extra.getValue().multiply(insumo.getPrecioExtra()));
                acumular(demanda, insumosUsados, insumo, extra.getValue().multiply(cantidad));
            }
            precioUnitario = redondear(precioUnitario);
            BigDecimal subtotal = redondear(precioUnitario.multiply(cantidad));
            total = redondear(total.add(subtotal));

            //Consumo de la receta: receta - quitados (los extras ya se acumularon arriba)
            for (ProductoInsumo pi : producto.getInsumos()) {
                if (!quitar.contains(pi.getInsumo().getId())) {
                    acumular(demanda, insumosUsados, pi.getInsumo(), pi.getCantidad().multiply(cantidad));
                }
            }

            PedidoDetalle detalle = new PedidoDetalle();
            detalle.setPedido(pedido);
            detalle.setProducto(producto);
            detalle.setCantidad(item.cantidad());
            detalle.setPrecioUnitario(precioUnitario);
            detalle.setSubtotal(subtotal);
            for (ProductoInsumo pi : producto.getInsumos()) {
                if (quitar.contains(pi.getInsumo().getId())) {
                    detalle.getAjustes().add(
                            crearAjuste(detalle, pi.getInsumo(), TipoAjuste.QUITAR, pi.getCantidad()));
                }
            }
            for (Map.Entry<Long, BigDecimal> extra : agregar.entrySet()) {
                detalle.getAjustes().add(
                        crearAjuste(detalle, insumosExtra.get(extra.getKey()), TipoAjuste.AGREGAR, extra.getValue()));
            }
            pedido.getDetalles().add(detalle);
        }

        pedido.setTotal(total);
        descontarStock(demanda, insumosUsados);
        //Un unico flush: inserta pedido, detalles y ajustes, y actualiza stock con control de @Version
        Pedido guardado = pedidoRepository.saveAndFlush(pedido);
        return pedidoMapper.toResponse(guardado);
    }

    @Override
    public PaginacionDTO<PedidoResponse> list(String texto, EstadoPedido estado, Pageable pagina) {
        Specification<Pedido> filtros = Filtros.todos(
                Filtros.igual("estado", estado),
                Filtros.contiene(texto, "clienteNombre", "clienteTelefono"));
        Page<Pedido> resultado = pedidoRepository.findAll(filtros, pagina);
        return PaginacionDTO.de(resultado, pedidos -> {
            if (pedidos.isEmpty()) {
                return List.of();
            }
            List<Long> ids = pedidos.stream().map(Pedido::getId).toList();
            List<PedidoDetalle> detalles = pedidoDetalleRepository.findByPedidoIdInConProducto(ids);
            List<PedidoDetalleInsumo> ajustes = pedidoDetalleInsumoRepository.findByPedidoIdInConInsumo(ids);
            return pedidoMapper.toResponseList(pedidos, detalles, ajustes);
        });
    }

    @Override
    public PedidoResponse get(Long id) {
        Pedido pedido = buscar(id);
        return pedidoMapper.toResponse(
                pedido,
                pedidoDetalleRepository.findByPedidoIdInConProducto(List.of(id)),
                pedidoDetalleInsumoRepository.findByPedidoIdInConInsumo(List.of(id)));
    }

    @Override
    @Transactional
    public PedidoResponse changeStatus(Long id, EstadoPedido nuevoEstado) {
        Pedido pedido = buscar(id);
        validarTransicion(pedido.getEstado(), nuevoEstado);

        List<PedidoDetalle> detalles = null;
        List<PedidoDetalleInsumo> ajustes = null;
        if (nuevoEstado == EstadoPedido.CANCELADO) {
            detalles = pedidoDetalleRepository.findByPedidoIdInConProducto(List.of(id));
            ajustes = pedidoDetalleInsumoRepository.findByPedidoIdInConInsumo(List.of(id));
            devolverStock(detalles, ajustes);
        }
        pedido.setEstado(nuevoEstado);
        Pedido guardado = pedidoRepository.saveAndFlush(pedido);

        if (detalles == null) {
            detalles = pedidoDetalleRepository.findByPedidoIdInConProducto(List.of(id));
            ajustes = pedidoDetalleInsumoRepository.findByPedidoIdInConInsumo(List.of(id));
        }
        return pedidoMapper.toResponse(guardado, detalles, ajustes);
    }

    //Validaciones y armado
    private Map<Long, Producto> resolverProductos(List<PedidoRequest.ItemRequest> items) {
        Set<Long> ids = items.stream()
                .map(PedidoRequest.ItemRequest::productoId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, Producto> encontrados = productoRepository.findByIdInConInsumos(ids).stream()
                .collect(Collectors.toMap(Producto::getId, p -> p));
        for (Long id : ids) {
            Producto producto = encontrados.get(id);
            if (producto == null) {
                throw new BadRequestException("El producto con id " + id + " no existe.");
            }
            if (!producto.isActivo()) {
                throw new BadRequestException("El producto '" + producto.getNombre() + "' no está activo.");
            }
        }
        return encontrados;
    }
    private Map<Long, Insumo> resolverInsumosExtra(List<PedidoRequest.ItemRequest> items) {
        Set<Long> ids = new LinkedHashSet<>();
        for (PedidoRequest.ItemRequest item : items) {
            if (item.agregarInsumos() != null) {
                for (PedidoRequest.AgregarInsumoRequest extra : item.agregarInsumos()) {
                    ids.add(extra.insumoId());
                }
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, Insumo> encontrados = insumoRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Insumo::getId, i -> i));
        for (Long id : ids) {
            Insumo insumo = encontrados.get(id);
            if (insumo == null) {
                throw new BadRequestException("El insumo con id " + id + " no existe.");
            }
            if (!insumo.isActivo()) {
                throw new BadRequestException(
                        "El insumo '" + insumo.getNombre() + "' no está activo y no puede agregarse.");
            }
        }
        return encontrados;
    }
    private Set<Long> resolverQuitar(PedidoRequest.ItemRequest item,
                                     Producto producto,
                                     Map<Long, ProductoInsumo> receta) {
        Set<Long> quitar = new LinkedHashSet<>();
        if (item.quitarInsumoIds() == null) {
            return quitar;
        }
        for (Long insumoId : item.quitarInsumoIds()) {
            if (!receta.containsKey(insumoId)) {
                throw new BadRequestException("El insumo con id " + insumoId
                        + " no forma parte de la receta de '" + producto.getNombre() + "'.");
            }
            if (!quitar.add(insumoId)) {
                throw new BadRequestException("No se puede quitar dos veces el insumo con id "
                        + insumoId + " del producto '" + producto.getNombre() + "'.");
            }
        }
        return quitar;
    }
    private Map<Long, BigDecimal> resolverAgregar(PedidoRequest.ItemRequest item,
                                                  Map<Long, Insumo> insumosExtra,
                                                  Set<Long> quitar) {
        Map<Long, BigDecimal> agregar = new LinkedHashMap<>();
        if (item.agregarInsumos() == null) {
            return agregar;
        }
        for (PedidoRequest.AgregarInsumoRequest extra : item.agregarInsumos()) {
            Insumo insumo = insumosExtra.get(extra.insumoId());
            if (quitar.contains(extra.insumoId())) {
                throw new BadRequestException(
                        "No se puede quitar y agregar al mismo tiempo el insumo '" + insumo.getNombre() + "'.");
            }
            if (agregar.putIfAbsent(extra.insumoId(), extra.cantidad()) != null) {
                throw new BadRequestException(
                        "No se puede agregar dos veces el insumo '" + insumo.getNombre() + "'.");
            }
        }
        return agregar;
    }

    //Stock
    private void acumular(Map<Long, BigDecimal> demanda,
                          Map<Long, Insumo> insumosUsados,
                          Insumo insumo,
                          BigDecimal cantidad) {
        demanda.merge(insumo.getId(), cantidad, BigDecimal::add);
        insumosUsados.putIfAbsent(insumo.getId(), insumo);
    }
    private void descontarStock(Map<Long, BigDecimal> demanda, Map<Long, Insumo> insumosUsados) {
        for (Map.Entry<Long, BigDecimal> entry : demanda.entrySet()) {
            Insumo insumo = insumosUsados.get(entry.getKey());
            BigDecimal requerido = entry.getValue();
            if (insumo.getStockActual().compareTo(requerido) < 0) {
                throw new BadRequestException("Stock insuficiente para '" + insumo.getNombre()
                        + "': disponible " + numero(insumo.getStockActual()) + " " + insumo.getUnidadMedida()
                        + ", requerido " + numero(requerido) + " " + insumo.getUnidadMedida() + ".");
            }
            insumo.setStockActual(insumo.getStockActual().subtract(requerido));
        }
    }
    private void devolverStock(List<PedidoDetalle> detalles, List<PedidoDetalleInsumo> ajustes) {
        if (detalles.isEmpty()) {
            return;
        }
        Set<Long> productoIds = detalles.stream()
                .map(detalle -> detalle.getProducto().getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, Producto> productos = productoRepository.findByIdInConInsumos(productoIds).stream()
                .collect(Collectors.toMap(Producto::getId, p -> p));
        Map<Long, List<PedidoDetalleInsumo>> ajustesPorDetalle = ajustes.stream()
                .collect(Collectors.groupingBy(ajuste -> ajuste.getDetalle().getId()));

        for (PedidoDetalle detalle : detalles) {
            BigDecimal cantidad = BigDecimal.valueOf(detalle.getCantidad());
            List<PedidoDetalleInsumo> ajustesDetalle =
                    ajustesPorDetalle.getOrDefault(detalle.getId(), List.of());
            Set<Long> quitados = ajustesDetalle.stream()
                    .filter(ajuste -> ajuste.getTipo() == TipoAjuste.QUITAR)
                    .map(ajuste -> ajuste.getInsumo().getId())
                    .collect(Collectors.toSet());

            Producto producto = productos.get(detalle.getProducto().getId());
            for (ProductoInsumo pi : producto.getInsumos()) {
                if (!quitados.contains(pi.getInsumo().getId())) {
                    sumarStock(pi.getInsumo(), pi.getCantidad().multiply(cantidad));
                }
            }
            for (PedidoDetalleInsumo ajuste : ajustesDetalle) {
                if (ajuste.getTipo() == TipoAjuste.AGREGAR) {
                    sumarStock(ajuste.getInsumo(), ajuste.getCantidad().multiply(cantidad));
                }
            }
        }
    }
    private void sumarStock(Insumo insumo, BigDecimal cantidad) {
        insumo.setStockActual(insumo.getStockActual().add(cantidad));
    }

    //Cambio de estado
    private void validarTransicion(EstadoPedido actual, EstadoPedido nuevo) {
        if (nuevo == null) {
            throw new BadRequestException("El estado es obligatorio.");
        }
        if (actual == nuevo) {
            throw new ConflictException("El pedido ya se encuentra en estado " + actual + ".");
        }
        Set<EstadoPedido> permitidos = TRANSICIONES.getOrDefault(actual, Set.of());
        if (!permitidos.contains(nuevo)) {
            if (permitidos.isEmpty()) {
                throw new ConflictException("El pedido ya está en estado " + actual + " y no puede modificarse.");
            }
            throw new ConflictException("No se puede cambiar el pedido de " + actual + " a " + nuevo
                    + ". Desde " + actual + " solo se permite: " + permitidos + ".");
        }
    }

    //Helpers

    private Pedido buscar(Long id) {
        return pedidoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado con id " + id + "."));
    }
    private PedidoDetalleInsumo crearAjuste(PedidoDetalle detalle,
                                            Insumo insumo,
                                            TipoAjuste tipo,
                                            BigDecimal cantidad) {
        PedidoDetalleInsumo ajuste = new PedidoDetalleInsumo();
        ajuste.setDetalle(detalle);
        ajuste.setInsumo(insumo);
        ajuste.setTipo(tipo);
        ajuste.setCantidad(cantidad);
        return ajuste;
    }
    private static BigDecimal redondear(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
    private static String numero(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString();
    }
    private static String trimOrNull(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
