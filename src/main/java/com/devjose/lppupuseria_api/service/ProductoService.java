package com.devjose.lppupuseria_api.service;

import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.producto.ProductoRequest;
import com.devjose.lppupuseria_api.dto.producto.ProductoResponse;
import com.devjose.lppupuseria_api.entities.Insumo;
import com.devjose.lppupuseria_api.entities.Producto;
import com.devjose.lppupuseria_api.entities.ProductoInsumo;
import com.devjose.lppupuseria_api.exceptions.BadRequestException;
import com.devjose.lppupuseria_api.exceptions.ConflictException;
import com.devjose.lppupuseria_api.exceptions.ResourceNotFoundException;
import com.devjose.lppupuseria_api.interfaces.IProductoService;
import com.devjose.lppupuseria_api.mappers.ProductoMapper;
import com.devjose.lppupuseria_api.repository.InsumoRepository;
import com.devjose.lppupuseria_api.repository.ProductoInsumoRepository;
import com.devjose.lppupuseria_api.repository.ProductoRepository;
import com.devjose.lppupuseria_api.utils.FileStorageUtil;
import com.devjose.lppupuseria_api.utils.Filtros;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductoService implements IProductoService {
    private final ProductoRepository productoRepository;
    private final InsumoRepository insumoRepository;
    private final ProductoInsumoRepository productoInsumoRepository;
    private final ProductoMapper productoMapper;
    private final FileStorageUtil fileStorageUtil;

    @Override
    public PaginacionDTO<ProductoResponse> catalogo(String texto, Pageable pagina) {
        Specification<Producto> filtros = Filtros.todos(
                Filtros.igual("activo", true),
                Filtros.contiene(texto, "nombre", "descripcion"));
        return listar(filtros, pagina);
    }

    @Override
    public ProductoResponse getCatalogo(Long id) {
        Producto producto = productoRepository.findByIdConInsumos(id)
                .filter(Producto::isActivo)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id " + id + "."));
        return productoMapper.toResponse(producto);
    }

    @Override
    public PaginacionDTO<ProductoResponse> listGestion(String texto, Boolean activo, Pageable pagina) {
        Specification<Producto> filtros = Filtros.todos(
                Filtros.contiene(texto, "nombre", "descripcion"),
                Filtros.igual("activo", activo));
        return listar(filtros, pagina);
    }

    @Override
    public ProductoResponse getGestion(Long id) {
        return productoMapper.toResponse(buscarConInsumos(id));
    }

    @Override
    @Transactional
    public ProductoResponse create(ProductoRequest request, MultipartFile archivo) {
        String nombre = request.nombre().trim();
        if (productoRepository.existsByNombre(nombre)) {
            throw new ConflictException("Ya existe un producto con el nombre '" + nombre + "'.");
        }
        Map<Long, Insumo> insumos = resolverInsumos(request.insumos());

        Producto producto = productoMapper.toEntity(request);
        String nuevaImagen = subirImagen(archivo);
        if (nuevaImagen != null) {
            producto.setImagenArchivo(nuevaImagen);
            registrarLimpiezaArchivos(List.of(), List.of(nuevaImagen));
        }
        //Primero se guarda el producto para tener su id antes de armar la receta (@MapsId)
        productoRepository.saveAndFlush(producto);
        for (ProductoRequest.RecetaItem item : request.insumos()) {
            producto.getInsumos().add(
                    productoMapper.toProductoInsumo(producto, insumos.get(item.insumoId()), item.cantidad()));
        }
        Producto guardado = productoRepository.saveAndFlush(producto);
        return productoMapper.toResponse(guardado);
    }

    @Override
    @Transactional
    public ProductoResponse update(Long id, ProductoRequest request, MultipartFile archivo) {
        Producto producto = buscarConInsumos(id);
        String nombre = request.nombre().trim();
        if (productoRepository.existsByNombreAndIdNot(nombre, id)) {
            throw new ConflictException("Ya existe otro producto con el nombre '" + nombre + "'.");
        }
        Map<Long, Insumo> insumos = resolverInsumos(request.insumos());

        productoMapper.applyBaseFields(producto, request);

        Map<Long, ProductoInsumo> actuales = producto.getInsumos().stream()
                .collect(Collectors.toMap(pi -> pi.getInsumo().getId(), Function.identity()));
        Set<Long> solicitados = new HashSet<>();
        for (ProductoRequest.RecetaItem item : request.insumos()) {
            solicitados.add(item.insumoId());
            ProductoInsumo existente = actuales.get(item.insumoId());
            if (existente != null) {
                existente.setCantidad(item.cantidad());
            } else {
                producto.getInsumos().add(
                        productoMapper.toProductoInsumo(producto, insumos.get(item.insumoId()), item.cantidad()));
            }
        }
        producto.getInsumos().removeIf(pi -> !solicitados.contains(pi.getInsumo().getId()));

        // Imagen: un archivo nuevo reemplaza la actual; quitarImagen=true la elimina si no llega archivo
        String imagenActual = producto.getImagenArchivo();
        String nuevaImagen = subirImagen(archivo);
        if (nuevaImagen != null) {
            producto.setImagenArchivo(nuevaImagen);
            List<String> borrarAlConfirmar = imagenActual != null && !imagenActual.isBlank()
                    ? List.of(imagenActual)
                    : List.of();
            registrarLimpiezaArchivos(borrarAlConfirmar, List.of(nuevaImagen));
        } else if (Boolean.TRUE.equals(request.quitarImagen())
                && imagenActual != null && !imagenActual.isBlank()) {
            producto.setImagenArchivo(null);
            registrarLimpiezaArchivos(List.of(imagenActual), List.of());
        }

        Producto guardado = productoRepository.saveAndFlush(producto);
        return productoMapper.toResponse(guardado);
    }

    @Override
    @Transactional
    public ProductoResponse changeAsset(Long id, boolean activo) {
        Producto producto = buscarConInsumos(id);
        producto.setActivo(activo);
        Producto guardado = productoRepository.saveAndFlush(producto);
        return productoMapper.toResponse(guardado);
    }

    //Metodos privados auxiliares
    private PaginacionDTO<ProductoResponse> listar(Specification<Producto> filtros, Pageable pagina) {
        Page<Producto> resultado = productoRepository.findAll(filtros, pagina);
        return PaginacionDTO.de(resultado, productos -> {
            if (productos.isEmpty()) {
                return List.of();
            }
            List<Long> ids = productos.stream().map(Producto::getId).toList();
            Map<Long, List<ProductoInsumo>> recetas = productoInsumoRepository.findByProductoIdInConInsumo(ids)
                    .stream()
                    .collect(Collectors.groupingBy(pi -> pi.getProducto().getId()));
            return productoMapper.toResponseList(productos, recetas);
        });
    }
    private Map<Long, Insumo> resolverInsumos(List<ProductoRequest.RecetaItem> items) {
        Set<Long> ids = new LinkedHashSet<>();
        for (ProductoRequest.RecetaItem item : items) {
            if (!ids.add(item.insumoId())) {
                throw new BadRequestException(
                        "La receta no puede repetir el insumo con id " + item.insumoId() + ".");
            }
        }
        Map<Long, Insumo> encontrados = insumoRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Insumo::getId, Function.identity()));
        for (Long id : ids) {
            if (!encontrados.containsKey(id)) {
                throw new BadRequestException("El insumo con id " + id + " no existe.");
            }
        }
        return encontrados;
    }
    private String subirImagen(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            return null;
        }
        return fileStorageUtil.saveImage(archivo, FileStorageUtil.CARPETA_PRODUCTOS);
    }

    // Borra archivos fisicos solo cuando la transaccion termina: al confirmar se eliminan los
    // reemplazados/quitados; al revertir se eliminan los recien subidos (sin archivos huerfanos).
    private void registrarLimpiezaArchivos(List<String> borrarAlConfirmar, List<String> borrarAlRevertir) {
        if (borrarAlConfirmar.isEmpty() && borrarAlRevertir.isEmpty()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                List<String> borrar = status == STATUS_COMMITTED ? borrarAlConfirmar : borrarAlRevertir;
                borrar.forEach(nombre -> fileStorageUtil.deleteImage(nombre, FileStorageUtil.CARPETA_PRODUCTOS));
            }
        });
    }

    private Producto buscarConInsumos(Long id) {
        return productoRepository.findByIdConInsumos(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id " + id + "."));
    }
}
