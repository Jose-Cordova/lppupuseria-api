package com.devjose.lppupuseria_api;

import com.devjose.lppupuseria_api.entities.Insumo;
import com.devjose.lppupuseria_api.repository.InsumoRepository;
import com.devjose.lppupuseria_api.repository.ProductoRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Núcleo punto 5: autenticación JWT con dos roles y acción exclusiva de un rol (403).
 * Todo corre contra PostgreSQL 17 real vía Testcontainers.
 */
@Transactional
class SeguridadIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private InsumoRepository insumoRepository;
    @Autowired
    private ProductoRepository productoRepository;

    // ---------- Helpers ----------

    private String login(String email, String password) throws Exception {
        String body = """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }

    private String tokenAdmin() throws Exception {
        return login("admin@lppupuseria.com", "Admin1234");
    }

    private String tokenVendedor() throws Exception {
        return login("vendedor@lppupuseria.com", "Vendedor1234");
    }

    private MockMultipartFile dtoProducto(String json) {
        return new MockMultipartFile("dto", "", MediaType.APPLICATION_JSON_VALUE,
                json.getBytes(StandardCharsets.UTF_8));
    }

    private long crearPedidoPublico() throws Exception {
        long productoId = productoRepository.findByNombre("Pupusa de queso").orElseThrow().getId();
        String body = """
                {"clienteNombre":"Cliente Prueba","clienteTelefono":"7000-0000",
                 "items":[{"productoId":%d,"cantidad":1}]}
                """.formatted(productoId);
        String response = mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    // ---------- Login ----------

    @Test
    void loginDevuelveTokenBearerConElRolDelUsuario() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@lppupuseria.com","password":"Admin1234"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(blankOrNullString())))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.email").value("admin@lppupuseria.com"))
                .andExpect(jsonPath("$.rol").value("ADMIN"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"vendedor@lppupuseria.com","password":"Vendedor1234"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(blankOrNullString())))
                .andExpect(jsonPath("$.rol").value("VENDEDOR"));
    }

    @Test
    void loginConCredencialesInvalidasDevuelve401ProblemDetail() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@lppupuseria.com","password":"Incorrecta1"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("No autenticado"))
                .andExpect(jsonPath("$.detail").value("Credenciales inválidas o usuario inactivo."))
                .andExpect(jsonPath("$.instance").value("/api/auth/login"));
    }

    @Test
    void loginConEmailInvalidoDevuelve400ConErrorPorCampo() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"no-es-un-email","password":"x"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Error de validación"))
                .andExpect(jsonPath("$.errors.email").value("El email no tiene un formato válido."));
    }

    // ---------- 401 / público ----------

    @Test
    void sinTokenOConTokenInvalidoDevuelve401ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/pedidos"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("No autenticado"))
                .andExpect(jsonPath("$.detail")
                        .value("Debes iniciar sesión con un token JWT válido para acceder a este recurso."))
                .andExpect(jsonPath("$.instance").value("/api/pedidos"));

        mockMvc.perform(get("/api/insumos").header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.firma"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.instance").value("/api/insumos"));
    }

    @Test
    void catalogoDeProductosEsPublico() throws Exception {
        mockMvc.perform(get("/api/productos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido").isArray());
    }

    // ---------- VENDEDOR ----------

    @Test
    void vendedorPuedeVerPedidosYCambiarSuEstado() throws Exception {
        String token = tokenVendedor();
        long pedidoId = crearPedidoPublico();

        mockMvc.perform(get("/api/pedidos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.contenido[0].id").value(pedidoId));

        mockMvc.perform(get("/api/pedidos/{id}", pedidoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));

        mockMvc.perform(patch("/api/pedidos/{id}/estado", pedidoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado":"EN_PREPARACION"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"));

        mockMvc.perform(patch("/api/pedidos/{id}/estado", pedidoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado":"ENTREGADO"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflicto"));
    }

    @Test
    void vendedorRecibe403EnRutasExclusivasDeAdmin() throws Exception {
        String token = tokenVendedor();
        String bearer = "Bearer " + token;

        mockMvc.perform(get("/api/insumos").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Acceso denegado"))
                .andExpect(jsonPath("$.detail").value("No tienes permisos para realizar esta acción."))
                .andExpect(jsonPath("$.instance").value("/api/insumos"));

        mockMvc.perform(post("/api/insumos")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(patch("/api/insumos/1/activo")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activo":false}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/productos/gestion").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.instance").value("/api/productos/gestion"));

        mockMvc.perform(multipart("/api/productos")
                        .file(dtoProducto("{}"))
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isForbidden());
    }

    // ---------- ADMIN ----------

    @Test
    void adminPuedeVerPedidosYGestionarInsumosYProductos() throws Exception {
        String token = tokenAdmin();
        String bearer = "Bearer " + token;

        mockMvc.perform(get("/api/insumos").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido").isArray());
        mockMvc.perform(get("/api/productos/gestion").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido").isArray());
        mockMvc.perform(get("/api/pedidos").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());

        // Acción exclusiva de ADMIN: crear un insumo y desactivarlo
        String creado = mockMvc.perform(post("/api/insumos")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Cebolla morada (prueba)","unidadMedida":"oz",
                                 "stockActual":10.000,"stockMinimo":2.000,"precioExtra":0.30}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/insumos/")))
                .andExpect(jsonPath("$.nombre").value("Cebolla morada (prueba)"))
                .andReturn().getResponse().getContentAsString();
        long insumoId = ((Number) JsonPath.read(creado, "$.id")).longValue();

        mockMvc.perform(patch("/api/insumos/{id}/activo", insumoId)
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activo":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        long masaId = insumoRepository.findByNombre("Masa de maíz").map(Insumo::getId).orElseThrow();
        mockMvc.perform(multipart("/api/productos")
                        .file(dtoProducto("""
                                {"nombre":"Pupusa de prueba (admin)","descripcion":"Solo para test",
                                 "precio":1.25,"insumos":[{"insumoId":%d,"cantidad":2.000}]}
                                """.formatted(masaId)))
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Pupusa de prueba (admin)"))
                .andExpect(jsonPath("$.insumos", hasSize(1)));
    }
}
