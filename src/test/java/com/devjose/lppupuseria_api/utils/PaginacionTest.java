package com.devjose.lppupuseria_api.utils;

import com.devjose.lppupuseria_api.exceptions.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaginacionTest {

    private static final Map<String, String> PERMITIDOS = Map.of(
            "nombre", "nombre",
            "precio", "precio");
    private static final Sort DEFECTO = Sort.by(Sort.Order.asc("nombre"), Sort.Order.asc("id"));

    @Test
    void usaValoresPorDefectoCuandoNoSeEnvianParametros() {
        Pageable pagina = Paginacion.crear(null, null, null, PERMITIDOS, DEFECTO);

        assertThat(pagina.getPageNumber()).isZero();
        assertThat(pagina.getPageSize()).isEqualTo(Paginacion.TAMANO_POR_DEFECTO);
        assertThat(pagina.getSort()).isEqualTo(DEFECTO);
    }

    @Test
    void ordenaPorCampoPermitidoConDesempateEstablePorId() {
        Pageable pagina = Paginacion.crear(1, 25, "precio,desc", PERMITIDOS, DEFECTO);

        assertThat(pagina.getPageNumber()).isEqualTo(1);
        assertThat(pagina.getPageSize()).isEqualTo(25);
        assertThat(pagina.getSort()).isEqualTo(
                Sort.by(Sort.Order.desc("precio"), Sort.Order.asc("id")));
    }

    @Test
    void siNoSeIndicaDireccionOrdenaAscendente() {
        Pageable pagina = Paginacion.crear(0, 10, "nombre", PERMITIDOS, DEFECTO);

        assertThat(pagina.getSort()).isEqualTo(
                Sort.by(Sort.Order.asc("nombre"), Sort.Order.asc("id")));
    }

    @Test
    void rechazaCampoDeOrdenNoPermitido() {
        assertThatThrownBy(() -> Paginacion.crear(0, 10, "stock,asc", PERMITIDOS, DEFECTO))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("no está permitido")
                .hasMessageContaining("nombre")
                .hasMessageContaining("precio");
    }

    @Test
    void rechazaDireccionDeOrdenInvalida() {
        assertThatThrownBy(() -> Paginacion.crear(0, 10, "precio,arriba", PERMITIDOS, DEFECTO))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("'asc' o 'desc'");
    }

    @Test
    void limitaElTamanoMaximoYCorrigeValoresNulos() {
        Pageable pagina = Paginacion.crear(-5, 500, null, PERMITIDOS, DEFECTO);

        assertThat(pagina.getPageNumber()).isZero();
        assertThat(pagina.getPageSize()).isEqualTo(Paginacion.TAMANO_MAXIMO);
        assertThat(pagina).isEqualTo(PageRequest.of(0, 100, DEFECTO));
    }

    @Test
    void patronEscapaComodinesYNormalizaAMinusculas() {
        assertThat(Paginacion.patron("  Queso%_ ")).isEqualTo("%queso\\%\\_%");
        assertThat(Paginacion.patron("   ")).isNull();
        assertThat(Paginacion.patron(null)).isNull();
    }
}
