package com.devjose.lppupuseria_api;

import com.devjose.lppupuseria_api.repository.InsumoRepository;
import com.devjose.lppupuseria_api.repository.PedidoRepository;
import com.devjose.lppupuseria_api.repository.ProductoRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Núcleo punto 4: validación con formato de error único (ProblemDetail, RFC 9457)
 * y errores por campo en la propiedad "errors".
 */
@Transactional
class ValidacionIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private InsumoRepository insumoRepository;
    @Autowired
    private PedidoRepository pedidoRepository;

    private long idProducto(String nombre) {
        return productoRepository.findByNombre(nombre).orElseThrow().getId();
    }

    private long idInsumo(String nombre) {
        return insumoRepository.findByNombre(nombre).orElseThrow().getId();
    }

    private String tokenAdmin() throws Exception {
        String body = """
                {"email":"admin@lppupuseria.com","password":"Admin1234"}
                """;
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }

    // ---------- Validación de cuerpo (@Valid) ----------

    @Test
    void pedidoConCamposInvalidosDevuelveProblemDetailConErroresPorCampo() throws Exception {
        mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteNombre":"","items":[]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Error de validación"))
                .andExpect(jsonPath("$.detail").value("Error de validación en los campos enviados."))
                .andExpect(jsonPath("$.instance").value("/api/pedidos"))
                .andExpect(jsonPath("$.errors.clienteNombre").value("El nombre del cliente es obligatorio."))
                .andExpect(jsonPath("$.errors.items").value("El pedido debe incluir al menos un producto."));
    }

    @Test
    void insumoConCamposInvalidosDevuelveProblemDetailConErroresPorCampo() throws Exception {
        String bearer = "Bearer " + tokenAdmin();

        mockMvc.perform(post("/api/insumos")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"","unidadMedida":"","stockActual":-1,"stockMinimo":null,"precioExtra":-0.5}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Error de validación"))
                .andExpect(jsonPath("$.errors.nombre").value("El nombre es obligatorio."))
                .andExpect(jsonPath("$.errors.unidadMedida").value("La unidad de medida es obligatoria."))
                .andExpect(jsonPath("$.errors.stockActual").value("El stock actual no puede ser negativo."))
                .andExpect(jsonPath("$.errors.stockMinimo").value("El stock mínimo es obligatorio."))
                .andExpect(jsonPath("$.errors.precioExtra").value("El precio extra no puede ser negativo."));
    }

    @Test
    void parametrosDeListadoInvalidosDevuelven400ConErroresPorCampo() throws Exception {
        mockMvc.perform(get("/api/productos").param("pagina", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.pagina").value("La página no puede ser negativa."));

        mockMvc.perform(get("/api/productos").param("tamano", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tamano").value("El tamaño de página no debe superar 100."));

        mockMvc.perform(get("/api/productos").param("orden", "campoInvalido,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Solicitud inválida"))
                .andExpect(jsonPath("$.detail", containsString("no está permitido")));
    }

    // ---------- Peticiones mal formadas y recursos inexistentes ----------

    @Test
    void jsonMalFormadoDevuelve400ProblemDetail() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"roto\","))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Solicitud inválida"))
                .andExpect(jsonPath("$.detail").value("El cuerpo de la petición no es válido o está mal formado."));
    }

    @Test
    void recursoInexistenteDevuelve404ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/productos/999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"))
                .andExpect(jsonPath("$.detail").value("Producto no encontrado con id 999999."))
                .andExpect(jsonPath("$.instance").value("/api/productos/999999"));
    }

    // ---------- Reglas de negocio: también 400 ProblemDetail y sin efectos en BD ----------

    @Test
    void pedidoConStockInsuficienteDevuelve400YNoCreaNada() throws Exception {
        long pedidosAntes = pedidoRepository.count();
        long quesoId = idInsumo("Queso");

        mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteNombre":"Sin Stock","items":[{"productoId":%d,"cantidad":1,
                                 "agregarInsumos":[{"insumoId":%d,"cantidad":99999}]}]}
                                """.formatted(idProducto("Pupusa de queso"), quesoId)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Solicitud inválida"))
                .andExpect(jsonPath("$.detail", containsString("Stock insuficiente")));

        assertThat(pedidoRepository.count()).isEqualTo(pedidosAntes);
    }

    @Test
    void pedidoConInsumoQuitadoYAgregadoAlMismoTiempoDevuelve400() throws Exception {
        long quesoId = idInsumo("Queso");

        mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteNombre":"Ajuste Invalido","items":[{"productoId":%d,"cantidad":1,
                                 "quitarInsumoIds":[%d],"agregarInsumos":[{"insumoId":%d,"cantidad":1}]}]}
                                """.formatted(idProducto("Pupusa de queso"), quesoId, quesoId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Solicitud inválida"))
                .andExpect(jsonPath("$.detail", containsString("No se puede quitar y agregar al mismo tiempo")));
    }

    @Test
    void pedidoConInsumoQueNoEstaEnLaRecetaDevuelve400() throws Exception {
        long lorocoId = idInsumo("Loroco");

        mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteNombre":"Receta Invalida","items":[{"productoId":%d,"cantidad":1,
                                 "quitarInsumoIds":[%d]}]}
                                """.formatted(idProducto("Pupusa de queso"), lorocoId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Solicitud inválida"))
                .andExpect(jsonPath("$.detail", containsString("no forma parte de la receta")));
    }
}
