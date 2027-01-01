package com.devjose.lppupuseria_api;

import com.devjose.lppupuseria_api.entities.Insumo;
import com.devjose.lppupuseria_api.repository.InsumoRepository;
import com.devjose.lppupuseria_api.repository.ProductoRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Subida de una imagen por producto: se guarda en disco con nombre UUID,
 * en la BD solo queda el nombre del archivo y se sirve pública en /uploads/**.
 */
class ProductoImagenIntegrationTest extends AbstractIntegrationTest {

    private static final String RUTA_PRODUCTOS = "/uploads/productos/";

    @Autowired
    private InsumoRepository insumoRepository;
    @Autowired
    private ProductoRepository productoRepository;

    private String bearer;
    private long masaId;

    @BeforeEach
    void preparar() throws Exception {
        String respuesta = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@lppupuseria.com","password":"Admin1234"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        bearer = "Bearer " + JsonPath.read(respuesta, "$.token");
        masaId = insumoRepository.findByNombre("Masa de maíz").map(Insumo::getId).orElseThrow();
    }

    private MockMultipartFile dto(String nombre, String descripcion, boolean quitarImagen) {
        String json = """
                {"nombre":"%s","descripcion":"%s","precio":1.50,
                 "insumos":[{"insumoId":%d,"cantidad":2.000}],"quitarImagen":%s}
                """.formatted(nombre, descripcion, masaId, quitarImagen);
        return new MockMultipartFile("dto", "", MediaType.APPLICATION_JSON_VALUE,
                json.getBytes(StandardCharsets.UTF_8));
    }

    private MockMultipartFile imagen(String nombre, String tipo, byte[] contenido) {
        return new MockMultipartFile("archivo", nombre, tipo, contenido);
    }

    private String crearConImagen(String nombre, String archivoNombre, String tipo, byte[] contenido) throws Exception {
        String respuesta = mockMvc.perform(multipart("/api/productos")
                        .file(dto(nombre, "Con imagen", false))
                        .file(imagen(archivoNombre, tipo, contenido))
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.imagenUrl");
    }

    private Path archivoEnDisco(String urlImagen) {
        String nombreArchivo = urlImagen.substring(RUTA_PRODUCTOS.length());
        return UPLOAD_DIR.resolve("productos").resolve(nombreArchivo);
    }

    @Test
    void adminPuedeCrearProductoConImagenYSeSirvePublicamente() throws Exception {
        byte[] contenido = "contenido-de-pupusa".getBytes(StandardCharsets.UTF_8);
        String url = crearConImagen("Pupusa con foto (crear)", "pupusa.jpg", "image/jpeg", contenido);

        assertThat(url).matches(RUTA_PRODUCTOS + "[a-f0-9]{32}\\.jpg");
        Path guardado = archivoEnDisco(url);
        assertThat(guardado).exists();
        assertThat(Files.readAllBytes(guardado)).isEqualTo(contenido);

        // La imagen se sirve sin token (necesario para el catálogo público)
        mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().bytes(contenido));
    }

    @Test
    void actualizarConOtraImagenReemplazaYBorraLaAnterior() throws Exception {
        String urlOriginal = crearConImagen("Pupusa con foto (reemplazar)", "vieja.jpg", "image/jpeg",
                "imagen-vieja".getBytes(StandardCharsets.UTF_8));
        long id = productoRepository.findByNombre("Pupusa con foto (reemplazar)").orElseThrow().getId();
        Path archivoOriginal = archivoEnDisco(urlOriginal);

        byte[] nueva = "imagen-nueva".getBytes(StandardCharsets.UTF_8);
        String respuesta = mockMvc.perform(multipart("/api/productos/{id}", id)
                        .file(dto("Pupusa con foto (reemplazar)", "Con imagen nueva", false))
                        .file(imagen("nueva.png", "image/png", nueva))
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("Con imagen nueva"))
                .andReturn().getResponse().getContentAsString();

        String urlNueva = JsonPath.read(respuesta, "$.imagenUrl");
        assertThat(urlNueva).matches(RUTA_PRODUCTOS + "[a-f0-9]{32}\\.png");
        assertThat(urlNueva).isNotEqualTo(urlOriginal);
        assertThat(archivoOriginal).doesNotExist();
        assertThat(Files.readAllBytes(archivoEnDisco(urlNueva))).isEqualTo(nueva);
    }

    @Test
    void actualizarSinArchivoNiQuitarConservaLaImagenActual() throws Exception {
        String urlOriginal = crearConImagen("Pupusa con foto (conservar)", "foto.jpg", "image/jpeg",
                "contenido".getBytes(StandardCharsets.UTF_8));
        long id = productoRepository.findByNombre("Pupusa con foto (conservar)").orElseThrow().getId();

        mockMvc.perform(multipart("/api/productos/{id}", id)
                        .file(dto("Pupusa con foto (conservar)", "Solo cambia descripcion", false))
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("Solo cambia descripcion"))
                .andExpect(jsonPath("$.imagenUrl").value(urlOriginal));

        assertThat(archivoEnDisco(urlOriginal)).exists();
    }

    @Test
    void quitarImagenBorraElArchivoYDevuelveImagenUrlNull() throws Exception {
        String urlOriginal = crearConImagen("Pupusa con foto (quitar)", "quitar.webp", "image/webp",
                "contenido".getBytes(StandardCharsets.UTF_8));
        long id = productoRepository.findByNombre("Pupusa con foto (quitar)").orElseThrow().getId();
        Path archivoOriginal = archivoEnDisco(urlOriginal);

        mockMvc.perform(multipart("/api/productos/{id}", id)
                        .file(dto("Pupusa con foto (quitar)", "Sin imagen", true))
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imagenUrl").value(nullValue()));

        assertThat(archivoOriginal).doesNotExist();
        mockMvc.perform(get(urlOriginal)).andExpect(status().isNotFound());
    }

    @Test
    void dtoInvalidoEnMultipartDevuelve400ConErroresPorCampo() throws Exception {
        MockMultipartFile invalido = new MockMultipartFile("dto", "", MediaType.APPLICATION_JSON_VALUE,
                """
                {"nombre":"","descripcion":"Sin nombre ni receta","precio":1.50,"insumos":[]}
                """.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/productos")
                        .file(invalido)
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Error de validación"))
                .andExpect(jsonPath("$.errors.nombre").exists())
                .andExpect(jsonPath("$.errors.insumos").exists());
    }

    @Test
    void archivoQueNoEsImagenDevuelve400ProblemDetailYSinCrearProducto() throws Exception {
        mockMvc.perform(multipart("/api/productos")
                        .file(dto("Pupusa con archivo invalido", "No deberia crearse", false))
                        .file(imagen("notas.txt", "text/plain", "no soy imagen".getBytes(StandardCharsets.UTF_8)))
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("El archivo no es una imagen: notas.txt"));

        assertThat(productoRepository.existsByNombre("Pupusa con archivo invalido")).isFalse();
    }

    @Test
    void extensionNoPermitidaDevuelve400() throws Exception {
        mockMvc.perform(multipart("/api/productos")
                        .file(dto("Pupusa con extension rara", "No deberia crearse", false))
                        .file(imagen("dibujo.bmp", "image/bmp", "bitmap".getBytes(StandardCharsets.UTF_8)))
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Formato de imagen no permitido: dibujo.bmp"));

        assertThat(productoRepository.existsByNombre("Pupusa con extension rara")).isFalse();
    }

    @Test
    void imagenDeMasDe5MbDevuelve400YSinCrearProducto() throws Exception {
        byte[] grande = new byte[5 * 1024 * 1024 + 1];
        mockMvc.perform(multipart("/api/productos")
                        .file(dto("Pupusa con imagen enorme", "No deberia crearse", false))
                        .file(imagen("grande.jpg", "image/jpeg", grande))
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail", containsString("5 MB")));

        assertThat(productoRepository.existsByNombre("Pupusa con imagen enorme")).isFalse();
    }
}
