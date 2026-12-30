package com.devjose.lppupuseria_api;

import com.devjose.lppupuseria_api.dto.pedido.PedidoRequest;
import com.devjose.lppupuseria_api.dto.pedido.PedidoResponse;
import com.devjose.lppupuseria_api.entities.Insumo;
import com.devjose.lppupuseria_api.entities.Producto;
import com.devjose.lppupuseria_api.enums.EstadoPedido;
import com.devjose.lppupuseria_api.enums.TipoAjuste;
import com.devjose.lppupuseria_api.interfaces.IPedidoService;
import com.devjose.lppupuseria_api.repository.InsumoRepository;
import com.devjose.lppupuseria_api.repository.PedidoRepository;
import com.devjose.lppupuseria_api.repository.ProductoRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Núcleo punto 1: la creación del pedido es una transacción que escribe en
 * pedidos, pedido_detalles, pedido_detalle_insumos y actualiza insumos.stock_actual.
 * (El rollback forzado está en PedidoRollbackIntegrationTest).
 */
@Transactional
class PedidoIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private IPedidoService pedidoService;
    @Autowired
    private PedidoRepository pedidoRepository;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private InsumoRepository insumoRepository;
    @Autowired
    private EntityManager entityManager;

    @Test
    void crearPedidoCalculaPrecioYDescuentaStockEnVariasTablas() {
        Producto pupusaQueso = productoRepository.findByNombre("Pupusa de queso").orElseThrow();
        Insumo masa = insumoRepository.findByNombre("Masa de maíz").orElseThrow();
        Insumo queso = insumoRepository.findByNombre("Queso").orElseThrow();
        Insumo loroco = insumoRepository.findByNombre("Loroco").orElseThrow();

        BigDecimal masaAntes = masa.getStockActual();
        BigDecimal quesoAntes = queso.getStockActual();
        BigDecimal lorocoAntes = loroco.getStockActual();

        // 2 pupusas de queso: quitar el queso de la receta y agregar 2 oz de loroco a cada una
        PedidoRequest request = new PedidoRequest(
                "Ana Prueba", "7777-0000", "Sin cebolla",
                List.of(new PedidoRequest.ItemRequest(
                        pupusaQueso.getId(),
                        2,
                        List.of(queso.getId()),
                        List.of(new PedidoRequest.AgregarInsumoRequest(loroco.getId(), new BigDecimal("2"))))));

        PedidoResponse response = pedidoService.create(request);

        // Precio: (0.65 + 2 * 0.35) = 1.35 por pupusa; 2 pupusas = 2.70
        assertThat(response.id()).isNotNull();
        assertThat(response.estado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(response.total()).isEqualByComparingTo("2.70");
        assertThat(response.detalles()).hasSize(1);

        PedidoResponse.DetalleResponse detalle = response.detalles().getFirst();
        assertThat(detalle.cantidad()).isEqualTo(2);
        assertThat(detalle.precioUnitario()).isEqualByComparingTo("1.35");
        assertThat(detalle.subtotal()).isEqualByComparingTo("2.70");
        assertThat(detalle.ajustes())
                .extracting(PedidoResponse.AjusteResponse::tipo,
                        PedidoResponse.AjusteResponse::insumoNombre,
                        PedidoResponse.AjusteResponse::cantidad)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(TipoAjuste.QUITAR, "Queso", new BigDecimal("1.000")),
                        org.assertj.core.groups.Tuple.tuple(TipoAjuste.AGREGAR, "Loroco", new BigDecimal("2")));

        // El pedido, su detalle y sus ajustes quedaron persistidos
        entityManager.flush();
        Long pedidoId = response.id();
        assertThat(pedidoRepository.findById(pedidoId)).isPresent();

        // Stock: masa -4 (2 por pupusa), queso sin cambio (se quitó), loroco -4 (2 por pupusa)
        entityManager.clear();
        assertThat(insumoRepository.findByNombre("Masa de maíz").orElseThrow().getStockActual())
                .isEqualByComparingTo(masaAntes.subtract(new BigDecimal("4")));
        assertThat(insumoRepository.findByNombre("Queso").orElseThrow().getStockActual())
                .isEqualByComparingTo(quesoAntes);
        assertThat(insumoRepository.findByNombre("Loroco").orElseThrow().getStockActual())
                .isEqualByComparingTo(lorocoAntes.subtract(new BigDecimal("4")));
    }

    @Test
    void cancelarPedidoDevuelveElStockDescontado() {
        Producto pupusaQueso = productoRepository.findByNombre("Pupusa de queso").orElseThrow();
        Insumo masa = insumoRepository.findByNombre("Masa de maíz").orElseThrow();
        Insumo queso = insumoRepository.findByNombre("Queso").orElseThrow();
        Insumo loroco = insumoRepository.findByNombre("Loroco").orElseThrow();

        BigDecimal masaAntes = masa.getStockActual();
        BigDecimal quesoAntes = queso.getStockActual();
        BigDecimal lorocoAntes = loroco.getStockActual();

        PedidoRequest request = new PedidoRequest(
                "Beto Prueba", null, null,
                List.of(new PedidoRequest.ItemRequest(
                        pupusaQueso.getId(), 2, List.of(queso.getId()),
                        List.of(new PedidoRequest.AgregarInsumoRequest(loroco.getId(), new BigDecimal("2"))))));
        PedidoResponse creado = pedidoService.create(request);

        PedidoResponse cancelado = pedidoService.changeStatus(creado.id(), EstadoPedido.CANCELADO);
        assertThat(cancelado.estado()).isEqualTo(EstadoPedido.CANCELADO);

        // Se confirma en la base de datos que el stock volvió a su valor inicial
        entityManager.flush();
        entityManager.clear();
        assertThat(insumoRepository.findByNombre("Masa de maíz").orElseThrow().getStockActual())
                .isEqualByComparingTo(masaAntes);
        assertThat(insumoRepository.findByNombre("Queso").orElseThrow().getStockActual())
                .isEqualByComparingTo(quesoAntes);
        assertThat(insumoRepository.findByNombre("Loroco").orElseThrow().getStockActual())
                .isEqualByComparingTo(lorocoAntes);
    }
}
