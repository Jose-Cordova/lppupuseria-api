package com.devjose.lppupuseria_api.utils;

import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import jakarta.persistence.criteria.Predicate;

//Filtros genericos para consultas paginadas. Cada filtro devuelve null si el valor no viene
public final class Filtros {
    private Filtros() {
    }

    public static <T> Specification<T> igual(String campo, Object valor) {
        if (valor == null || (valor instanceof String s && s.isBlank())) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get(campo), valor);
    }

    //El texto aparece (sin importar mayusculas) en alguno de los campos de texto indicados
    public static <T> Specification<T> contiene(String texto, String... campos) {
        String patron = Paginacion.patron(texto);
        if (patron == null) {
            return null;
        }
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            for (String campo : campos) {
                condiciones.add(cb.like(
                        cb.lower(cb.coalesce(root.get(campo).as(String.class), "")),
                        patron,
                        '\\'));
            }
            return cb.or(condiciones.toArray(Predicate[]::new));
        };
    }

    //Une los filtros que vengan (los null se ignoran: filtro vacio = sin restriccion)
    @SafeVarargs
    public static <T> Specification<T> todos(Specification<T>... filtros) {
        List<Specification<T>> activos = Arrays.stream(filtros).filter(Objects::nonNull).toList();
        return activos.isEmpty() ? Specification.unrestricted() : Specification.allOf(activos);
    }
}
