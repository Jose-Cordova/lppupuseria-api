package com.devjose.lppupuseria_api;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EsquemaFlywayIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private Flyway flyway;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void lasMigracionesVersionadasEstanAplicadasYEnEstadoSuccess() {
        MigrationInfo[] aplicadas = flyway.info().applied();

        assertThat(aplicadas)
                .extracting(info -> info.getVersion().getVersion())
                .containsExactly("1", "2", "3", "4");
        assertThat(aplicadas)
                .allMatch(info -> info.getState() == MigrationState.SUCCESS);
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void elEsquemaTieneLasSieteTablasDelModelo() {
        List<String> tablas = jdbcTemplate.queryForList(
                "select table_name from information_schema.tables "
                        + "where table_schema = 'public' and table_type = 'BASE TABLE'",
                String.class);

        assertThat(tablas).contains(
                "usuarios",
                "insumos",
                "productos",
                "producto_insumos",
                "pedidos",
                "pedido_detalles",
                "pedido_detalle_insumos",
                "flyway_schema_history");
    }

    @Test
    void lasTablasPrincipalesYaNoTienenColumnaActualizadoEn() {
        List<String> columnas = jdbcTemplate.queryForList(
                "select table_name from information_schema.columns "
                        + "where table_schema = 'public' and column_name = 'actualizado_en'",
                String.class);

        assertThat(columnas).isEmpty();
    }

    @Test
    void losDatosDeEjemploTienenUsuariosDeAmbosRoles() {
        List<String> roles = jdbcTemplate.queryForList(
                "select distinct rol from usuarios order by rol", String.class);

        assertThat(roles).containsExactly("ADMIN", "VENDEDOR");
    }
}
