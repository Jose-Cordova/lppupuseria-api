package com.devjose.lppupuseria_api.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

//Respuesta paginada con la misma forma para todos los listados.
public record PaginacionDTO<T>(List<T> contenido, long total, int pagina, int tamanio) {

    //Convertir recibe toda la lista de la pagina: asi se cargan datos relacionados con una consulta
    public static <E, T> PaginacionDTO<T> de(Page<E> pagina, Function<List<E>, List<T>> convertir) {
        return new PaginacionDTO<>(
                convertir.apply(pagina.getContent()),
                pagina.getTotalElements(),
                pagina.getNumber(),
                pagina.getSize());
    }
}
