package com.devjose.lppupuseria_api;

import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.pedido.PedidoRequest;
import com.devjose.lppupuseria_api.dto.pedido.PedidoResponse;
import com.devjose.lppupuseria_api.interfaces.IPedidoService;
import com.devjose.lppupuseria_api.repository.ProductoRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Núcleo punto 3: listado paginado, filtrado y ordenado en el servidor, sin N+1.
 * La prueba de conteo SQL crea 1 pedido y luego 50 y verifica que la cantidad
 * de sentencias preparadas al listar no cambia.
 */
@Transactional
class ListadoPedidosIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private IPedidoService pedidoService;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private long idProducto(String nombre) {
        return productoRepository.findByNombre(nombre).orElseThrow().getId();
    }

    private PedidoResponse crearPedido(String cliente, String telefono, String producto) {
        return pedidoService.create(new PedidoRequest(
                cliente, telefono, null,
                List.of(new PedidoRequest.ItemRequest(idProducto(producto), 1, null, null))));
    }

    private String tokenVendedor() throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"vendedor@lppupuseria.com","password":"Vendedor1234"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }

    @Test
    void conteoDeConsultasSqlAlListarNoCreceDeUnoACincuentaPedidos() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        long productoId = idProducto("Pupusa de queso");

        // --- Con 1 pedido ---
        pedidoService.create(new PedidoRequest("Cliente 1", "7000-0001", null,
                List.of(new PedidoRequest.ItemRequest(productoId, 1, null, null))));
        entityManager.flush();
        entityManager.clear();
        statistics.clear();

        // Una sola página con todos los pedidos (tamaño máximo 100) para comparar 1 vs 50
        PaginacionDTO<PedidoResponse> paginaConUno = pedidoService.list(
                null, null, PageRequest.of(0, 100, Sort.by("creadoEn").ascending()));
        long consultasConUnPedido = statistics.getPrepareStatementCount();

        assertThat(paginaConUno.total()).isEqualTo(1);
        assertThat(paginaConUno.contenido()).hasSize(1);
        assertThat(paginaConUno.contenido().getFirst().detalles()).hasSize(1);

        // --- Con 50 pedidos en total ---
        for (int i = 2; i <= 50; i++) {
            pedidoService.create(new PedidoRequest("Cliente " + i, "7000-00" + i, null,
                    List.of(new PedidoRequest.ItemRequest(productoId, 1, null, null))));
        }
        entityManager.flush();
        entityManager.clear();
        statistics.clear();

        PaginacionDTO<PedidoResponse> paginaConCincuenta = pedidoService.list(
                null, null, PageRequest.of(0, 100, Sort.by("creadoEn").ascending()));
        long consultasConCincuentaPedidos = statistics.getPrepareStatementCount();

        assertThat(paginaConCincuenta.total()).isEqualTo(50);
        assertThat(paginaConCincuenta.contenido()).hasSize(50);
        assertThat(paginaConCincuenta.contenido())
                .allSatisfy(pedido -> {
                    assertThat(pedido.detalles()).hasSize(1);
                    assertThat(pedido.detalles().getFirst().productoNombre()).isEqualTo("Pupusa de queso");
                });

        // Mismo número de consultas con 1 que con 50: no hay N+1
        assertThat(consultasConCincuentaPedidos)
                .as("Consultas SQL: con 1 pedido=%d, con 50 pedidos=%d",
                        consultasConUnPedido, consultasConCincuentaPedidos)
                .isEqualTo(consultasConUnPedido)
                .isLessThanOrEqualTo(5);
    }

    @Test
    void listadoPaginadoFiltradoYOrdenadoEnServidor() throws Exception {
        crearPedido("Ana Pérez", "7100-0001", "Pupusa de queso");            // 0.65
        crearPedido("Beto Ruiz", "7100-0002", "Pupusa de loroco con queso"); // 0.85
        crearPedido("Carla Díaz", "7100-0003", "Pupusa revuelta");           // 0.90
        crearPedido("Ana Gómez", "7100-0004", "Pupusa de chicharrón");       // 0.80

        String bearer = "Bearer " + tokenVendedor();

        // Página 0, tamaño 2, ordenado por total descendente en el servidor
        mockMvc.perform(get("/api/pedidos")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .param("pagina", "0")
                        .param("tamano", "2")
                        .param("orden", "total,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanio").value(2))
                .andExpect(jsonPath("$.contenido.length()").value(2))
                .andExpect(jsonPath("$.contenido[0].clienteNombre").value("Carla Díaz"))
                .andExpect(jsonPath("$.contenido[0].total").value(0.9))
                .andExpect(jsonPath("$.contenido[1].clienteNombre").value("Beto Ruiz"))
                .andExpect(jsonPath("$.contenido[1].total").value(0.85));

        // Página 1: continúa el orden global, no reordena solo la página
        mockMvc.perform(get("/api/pedidos")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .param("pagina", "1")
                        .param("tamano", "2")
                        .param("orden", "total,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(2))
                .andExpect(jsonPath("$.contenido[0].clienteNombre").value("Ana Gómez"))
                .andExpect(jsonPath("$.contenido[1].clienteNombre").value("Ana Pérez"));

        // Filtro por texto en servidor
        mockMvc.perform(get("/api/pedidos")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .param("texto", "ana"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[*].clienteNombre",
                        containsInAnyOrder("Ana Pérez", "Ana Gómez")));

        // Filtro por texto + estado
        mockMvc.perform(get("/api/pedidos")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .param("texto", "ana")
                        .param("estado", "LISTO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.contenido.length()").value(0));

        // Filtro por estado
        mockMvc.perform(get("/api/pedidos")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .param("estado", "PENDIENTE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4));

        // Campo de orden no permitido para pedidos
        mockMvc.perform(get("/api/pedidos")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .param("orden", "precio,desc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Solicitud inválida"));
    }
}
