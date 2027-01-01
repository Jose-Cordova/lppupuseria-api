package com.devjose.lppupuseria_api.mappers;

import com.devjose.lppupuseria_api.dto.producto.ProductoRequest;
import com.devjose.lppupuseria_api.dto.producto.ProductoResponse;
import com.devjose.lppupuseria_api.entities.Insumo;
import com.devjose.lppupuseria_api.entities.Producto;
import com.devjose.lppupuseria_api.entities.ProductoInsumo;
import com.devjose.lppupuseria_api.entities.ProductoInsumoId;
import com.devjose.lppupuseria_api.utils.FileStorageUtil;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Component
public class ProductoMapper {
    public Producto toEntity(ProductoRequest request) {
        Producto producto = new Producto();
        applyBaseFields(producto, request);
        return producto;
    }

    public void applyBaseFields(Producto producto, ProductoRequest request) {
        producto.setNombre(request.nombre().trim());
        producto.setDescripcion(trimOrNull(request.descripcion()));
        producto.setPrecio(request.precio());
    }

    public ProductoInsumo toProductoInsumo(Producto producto, Insumo insumo, BigDecimal cantidad) {
        ProductoInsumo productoInsumo = new ProductoInsumo();
        productoInsumo.setProducto(producto);
        productoInsumo.setInsumo(insumo);
        productoInsumo.setCantidad(cantidad);
        productoInsumo.setId(new ProductoInsumoId(producto.getId(), insumo.getId()));
        return productoInsumo;
    }

    //Detalle: la receta ya viene cargada en el producto (findByIdConInsumos)
    public ProductoResponse toResponse(Producto producto) {
        return toResponse(producto, producto.getInsumos());
    }

    //Listados: la receta se pasa ya cargada en una sola consulta para todos los productos de la pagina
    public ProductoResponse toResponse(Producto producto, List<ProductoInsumo> receta) {
        List<ProductoResponse.RecetaItemResponse> items = receta.stream()
                .sorted(Comparator.comparing(productoInsumo -> productoInsumo.getInsumo().getNombre()))
                .map(this::toRecetaItem)
                .toList();

        return new ProductoResponse(
                producto.getId(),
                producto.getNombre(),
                producto.getDescripcion(),
                producto.getPrecio(),
                urlImagen(producto.getImagenArchivo()),
                producto.isActivo(),
                producto.getCreadoEn(),
                items);
    }

    public List<ProductoResponse> toResponseList(List<Producto> productos, Map<Long, List<ProductoInsumo>> recetas) {
        return productos.stream()
                .map(producto -> toResponse(producto, recetas.getOrDefault(producto.getId(), List.of())))
                .toList();
    }

    private ProductoResponse.RecetaItemResponse toRecetaItem(ProductoInsumo productoInsumo) {
        Insumo insumo = productoInsumo.getInsumo();
        return new ProductoResponse.RecetaItemResponse(
                insumo.getId(),
                insumo.getNombre(),
                insumo.getUnidadMedida(),
                productoInsumo.getCantidad(),
                insumo.getPrecioExtra());
    }

    // En la BD se guarda solo el nombre del archivo; la API expone la ruta publica para <img>.
    private String urlImagen(String nombreArchivo) {
        return nombreArchivo == null || nombreArchivo.isBlank()
                ? null
                : FileStorageUtil.RUTA_PUBLICA_PRODUCTOS + nombreArchivo;
    }

    private String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
