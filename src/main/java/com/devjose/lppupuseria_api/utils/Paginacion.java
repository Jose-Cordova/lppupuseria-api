package com.devjose.lppupuseria_api.utils;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import org.springframework.data.domain.Pageable;
import java.util.Map;

//Arma la pagina y el orden que pide el frontend (?pagina=0&tamano=10&orden=nombre,asc).
//Solo se ordena por los campos permitidos de cada listado y el tamano va de 1 a 100.
public final class Paginacion {
    public static final int TAMANO_POR_DEFECTO = 10;
    public static final int TAMANO_MAXIMO = 100;

    private Paginacion() {
    }

    //permitidos: nombre del parametro "orden" -> propiedad de la entidad
    public static Pageable crear(Integer pagina, Integer tamano, String orden,
                                 Map<String, String> permitidos, Sort porDefecto) {
        int p = pagina == null || pagina < 0 ? 0 : pagina;
        int t = tamano == null || tamano < 1 ? TAMANO_POR_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);
        return PageRequest.of(p, t, ordenar(orden, permitidos, porDefecto));
    }
    private static Sort ordenar(String orden, Map<String, String> permitidos, Sort porDefecto) {
        if (orden == null || orden.isBlank()) {
            return porDefecto;
        }
        String[] partes = orden.split(",");
        String propiedad = permitidos.get(partes[0].trim());
        if (propiedad == null) {
            return porDefecto;
        }
        boolean asc = partes.length > 1 && "asc".equalsIgnoreCase(partes[1].trim());
        Sort principal = asc ? Sort.by(Sort.Order.asc(propiedad)) : Sort.by(Sort.Order.desc(propiedad));
        //Desempate estable por id para que las paginas no repitan ni salten filas
        return principal.and(Sort.by(Sort.Order.asc("id")));
    }

    //Texto para LIKE (minusculas y comodines escapados); null si viene vacio
    public static String patron(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpio = texto.trim().toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + limpio + "%";
    }
}
