package com.devjose.lppupuseria_api.utils;

import com.devjose.lppupuseria_api.exceptions.BadRequestException;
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
        String clave = partes[0].trim();
        String propiedad = permitidos.get(clave);
        if (propiedad == null) {
            String disponibles = String.join(", ", permitidos.keySet().stream().sorted().toList());
            throw new BadRequestException(
                    "El campo de orden '" + clave + "' no está permitido. Usa uno de: " + disponibles + ".");
        }
        String direccion = partes.length > 1 ? partes[1].trim() : "asc";
        if (!"asc".equalsIgnoreCase(direccion) && !"desc".equalsIgnoreCase(direccion)) {
            throw new BadRequestException("La dirección de orden debe ser 'asc' o 'desc'.");
        }
        Sort principal = "asc".equalsIgnoreCase(direccion)
                ? Sort.by(Sort.Order.asc(propiedad))
                : Sort.by(Sort.Order.desc(propiedad));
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
