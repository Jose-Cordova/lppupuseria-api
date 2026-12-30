package com.devjose.lppupuseria_api;

import com.devjose.lppupuseria_api.dto.pedido.PedidoRequest;
import com.devjose.lppupuseria_api.entities.Insumo;
import com.devjose.lppupuseria_api.entities.Pedido;
import com.devjose.lppupuseria_api.entities.Producto;
import com.devjose.lppupuseria_api.interfaces.IPedidoService;
import com.devjose.lppupuseria_api.mappers.PedidoMapper;
import com.devjose.lppupuseria_api.repository.InsumoRepository;
import com.devjose.lppupuseria_api.repository.PedidoDetalleInsumoRepository;
import com.devjose.lppupuseria_api.repository.PedidoDetalleRepository;
import com.devjose.lppupuseria_api.repository.PedidoRepository;
import com.devjose.lppupuseria_api.repository.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

/**
 * Núcleo punto 1: prueba de rollback forzado a mitad de la transacción.
 * Se fuerza un fallo justo después de insertar pedido + detalle + ajustes
 * y de descontar stock; la transacción completa debe revertirse.
 */
class PedidoRollbackIntegrationTest extends AbstractIntegrationTest {

    @MockitoSpyBean
    private PedidoMapper pedidoMapper;

    @Autowired
    private IPedidoService pedidoService;
    @Autowired
    private PedidoRepository pedidoRepository;
    @Autowired
    private PedidoDetalleRepository pedidoDetalleRepository;
    @Autowired
    private PedidoDetalleInsumoRepository pedidoDetalleInsumoRepository;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private InsumoRepository insumoRepository;

    @Test
    void siFallaAlFinalDeLaCreacionSeReviertePedidoDetallesAjustesYStock() {
        Producto pupusaQueso = productoRepository.findByNombre("Pupusa de queso").orElseThrow();
        Insumo masa = insumoRepository.findByNombre("Masa de maíz").orElseThrow();
        Insumo queso = insumoRepository.findByNombre("Queso").orElseThrow();
        Insumo loroco = insumoRepository.findByNombre("Loroco").orElseThrow();

        BigDecimal masaAntes = masa.getStockActual();
        BigDecimal quesoAntes = queso.getStockActual();
        BigDecimal lorocoAntes = loroco.getStockActual();

        long pedidosAntes = pedidoRepository.count();
        long detallesAntes = pedidoDetalleRepository.count();
        long ajustesAntes = pedidoDetalleInsumoRepository.count();

        // El fallo se lanza después del saveAndFlush (que ya insertó y descontó stock)
        doThrow(new IllegalStateException("Fallo forzado a mitad de la transacción"))
                .when(pedidoMapper).toResponse(any(Pedido.class));

        PedidoRequest request = new PedidoRequest(
                "Rollback Prueba", "7000-0000", null,
                List.of(new PedidoRequest.ItemRequest(
                        pupusaQueso.getId(), 2, List.of(queso.getId()),
                        List.of(new PedidoRequest.AgregarInsumoRequest(loroco.getId(), new BigDecimal("2"))))));

        assertThatThrownBy(() -> pedidoService.create(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Fallo forzado a mitad de la transacción");

        // Nada quedó persistido: ni filas nuevas ni cambios de stock
        assertThat(pedidoRepository.count()).isEqualTo(pedidosAntes);
        assertThat(pedidoDetalleRepository.count()).isEqualTo(detallesAntes);
        assertThat(pedidoDetalleInsumoRepository.count()).isEqualTo(ajustesAntes);

        assertThat(insumoRepository.findByNombre("Masa de maíz").orElseThrow().getStockActual())
                .isEqualByComparingTo(masaAntes);
        assertThat(insumoRepository.findByNombre("Queso").orElseThrow().getStockActual())
                .isEqualByComparingTo(quesoAntes);
        assertThat(insumoRepository.findByNombre("Loroco").orElseThrow().getStockActual())
                .isEqualByComparingTo(lorocoAntes);
    }
}
