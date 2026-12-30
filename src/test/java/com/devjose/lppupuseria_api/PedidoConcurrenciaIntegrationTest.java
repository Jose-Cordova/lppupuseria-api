package com.devjose.lppupuseria_api;

import com.devjose.lppupuseria_api.dto.pedido.PedidoRequest;
import com.devjose.lppupuseria_api.dto.pedido.PedidoResponse;
import com.devjose.lppupuseria_api.entities.Pedido;
import com.devjose.lppupuseria_api.entities.Producto;
import com.devjose.lppupuseria_api.enums.EstadoPedido;
import com.devjose.lppupuseria_api.interfaces.IPedidoService;
import com.devjose.lppupuseria_api.repository.PedidoRepository;
import com.devjose.lppupuseria_api.repository.ProductoRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Núcleo punto 2: concurrencia optimista con @Version + respuesta 409.
 * - Prueba determinista: una copia con version=0 intenta guardar cuando la BD ya va en version=1.
 * - Prueba HTTP: dos PATCH simultáneos al mismo pedido -> exactamente un 200 y un 409.
 */
class PedidoConcurrenciaIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private IPedidoService pedidoService;
    @Autowired
    private PedidoRepository pedidoRepository;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long crearPedidoDePrueba() {
        Producto pupusaQueso = productoRepository.findByNombre("Pupusa de queso").orElseThrow();
        PedidoResponse creado = pedidoService.create(new PedidoRequest(
                "Concurrencia Prueba", "7000-1111", null,
                List.of(new PedidoRequest.ItemRequest(pupusaQueso.getId(), 1, null, null))));
        return creado.id();
    }

    private void limpiarPedido(long pedidoId) {
        pedidoRepository.findById(pedidoId).ifPresent(pedido -> {
            if (pedido.getEstado() != EstadoPedido.CANCELADO
                    && pedido.getEstado() != EstadoPedido.ENTREGADO) {
                pedidoService.changeStatus(pedidoId, EstadoPedido.CANCELADO);
            }
            // Al borrar el pedido, ON DELETE CASCADE limpia detalles y ajustes
            jdbcTemplate.update("delete from pedidos where id = ?", pedidoId);
        });
    }

    private String loginVendedor() throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"vendedor@lppupuseria.com","password":"Vendedor1234"}
                                """))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }

    @Test
    void guardarUnaCopiaConVersionViejaLanzaOptimisticLockingFailure() {
        long pedidoId = crearPedidoDePrueba();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        try {
            // Transacción 1: lee el pedido (version=0) y lo deja desconectado
            Pedido copiaVieja = tx.execute(status -> {
                Pedido pedido = pedidoRepository.findById(pedidoId).orElseThrow();
                pedido.getDetalles().forEach(detalle -> detalle.getAjustes().size());
                return pedido;
            });
            assertThat(copiaVieja).isNotNull();
            assertThat(copiaVieja.getVersion()).isZero();

            // Transacción 2: otra operación lo modifica y confirma version=1
            tx.executeWithoutResult(status -> {
                Pedido actual = pedidoRepository.findById(pedidoId).orElseThrow();
                actual.setEstado(EstadoPedido.EN_PREPARACION);
                pedidoRepository.saveAndFlush(actual);
            });
            assertThat(pedidoRepository.findById(pedidoId).orElseThrow().getVersion()).isEqualTo(1L);

            // Transacción 3: la copia vieja intenta guardar con version=0 -> conflicto optimista
            copiaVieja.setEstado(EstadoPedido.CANCELADO);
            assertThatThrownBy(() -> tx.executeWithoutResult(status ->
                    pedidoRepository.saveAndFlush(copiaVieja)))
                    .isInstanceOf(OptimisticLockingFailureException.class);

            // La transacción fallida no cambió nada
            Pedido finalDb = pedidoRepository.findById(pedidoId).orElseThrow();
            assertThat(finalDb.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);
            assertThat(finalDb.getVersion()).isEqualTo(1L);
        } finally {
            limpiarPedido(pedidoId);
        }
    }

    @Test
    void dosPeticionesHttpSimultaneasAlMismoPedido_unaGanaYLaOtraRecibe409() throws Exception {
        long pedidoId = crearPedidoDePrueba();
        String bearer = "Bearer " + loginVendedor();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch listas = new CountDownLatch(2);
        CountDownLatch salida = new CountDownLatch(1);
        try {
            java.util.concurrent.Callable<MvcResult> peticion = () -> {
                listas.countDown();
                salida.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(patch("/api/pedidos/{id}/estado", pedidoId)
                                .header(HttpHeaders.AUTHORIZATION, bearer)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"estado":"EN_PREPARACION"}
                                        """))
                        .andReturn();
            };
            Future<MvcResult> primera = pool.submit(peticion);
            Future<MvcResult> segunda = pool.submit(peticion);

            assertThat(listas.await(5, TimeUnit.SECONDS)).isTrue();
            salida.countDown();

            MvcResult r1 = primera.get(15, TimeUnit.SECONDS);
            MvcResult r2 = segunda.get(15, TimeUnit.SECONDS);

            int estado1 = r1.getResponse().getStatus();
            int estado2 = r2.getResponse().getStatus();
            assertThat(List.of(estado1, estado2)).containsExactlyInAnyOrder(200, 409);

            MvcResult perdedor = estado1 == 409 ? r1 : r2;
            assertThat(perdedor.getResponse().getContentType())
                    .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            String cuerpo = perdedor.getResponse().getContentAsString();
            assertThat((Integer) JsonPath.read(cuerpo, "$.status")).isEqualTo(409);
            assertThat((String) JsonPath.read(cuerpo, "$.title"))
                    .isIn("Conflicto de concurrencia", "Conflicto");
            assertThat((String) JsonPath.read(cuerpo, "$.instance"))
                    .isEqualTo("/api/pedidos/" + pedidoId + "/estado");

            Pedido finalDb = pedidoRepository.findById(pedidoId).orElseThrow();
            assertThat(finalDb.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);
            assertThat(finalDb.getVersion()).isEqualTo(1L);
        } finally {
            salida.countDown();
            pool.shutdownNow();
            limpiarPedido(pedidoId);
        }
    }
}
