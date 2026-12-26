package com.devjose.lppupuseria_api.service;

import com.devjose.lppupuseria_api.dto.PaginacionDTO;
import com.devjose.lppupuseria_api.dto.insumo.InsumoRequest;
import com.devjose.lppupuseria_api.dto.insumo.InsumoResponse;
import com.devjose.lppupuseria_api.entities.Insumo;
import com.devjose.lppupuseria_api.exceptions.ConflictException;
import com.devjose.lppupuseria_api.exceptions.ResourceNotFoundException;
import com.devjose.lppupuseria_api.interfaces.IInsumoService;
import com.devjose.lppupuseria_api.mappers.InsumoMapper;
import com.devjose.lppupuseria_api.repository.InsumoRepository;
import com.devjose.lppupuseria_api.utils.Filtros;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InsumoService implements IInsumoService {
    private final InsumoRepository insumoRepository;
    private final InsumoMapper insumoMapper;

    @Override
    public PaginacionDTO<InsumoResponse> list(String texto, Boolean activo, Pageable pagina) {
        Specification<Insumo> filtros = Filtros.todos(
                Filtros.contiene(texto, "nombre", "unidadMedida"),
                Filtros.igual("activo", activo));
        Page<Insumo> resultado = insumoRepository.findAll(filtros, pagina);
        return PaginacionDTO.de(resultado, insumoMapper::toResponseList);
    }

    @Override
    public List<InsumoResponse> listAssets() {
        return insumoMapper.toResponseList(insumoRepository.findByActivoTrueOrderByNombreAsc());
    }

    @Override
    public InsumoResponse get(Long id) {
        return insumoMapper.toResponse(buscar(id));
    }

    @Override
    @Transactional
    public InsumoResponse create(InsumoRequest request) {
        String nombre = request.nombre().trim();
        if (insumoRepository.existsByNombre(nombre)) {
            throw new ConflictException("Ya existe un insumo con el nombre '" + nombre + "'.");
        }
        Insumo insumo = insumoMapper.toEntity(request);
        return insumoMapper.toResponse(insumoRepository.saveAndFlush(insumo));
    }

    @Override
    @Transactional
    public InsumoResponse update(Long id, InsumoRequest request) {
        Insumo insumo = buscar(id);
        String nombre = request.nombre().trim();
        if (insumoRepository.existsByNombreAndIdNot(nombre, id)) {
            throw new ConflictException("Ya existe otro insumo con el nombre '" + nombre + "'.");
        }
        insumoMapper.applyChanges(insumo, request);
        return insumoMapper.toResponse(insumoRepository.saveAndFlush(insumo));
    }

    @Override
    @Transactional
    public InsumoResponse changeAsset(Long id, boolean activo) {
        Insumo insumo = buscar(id);
        insumo.setActivo(activo);
        return insumoMapper.toResponse(insumoRepository.saveAndFlush(insumo));
    }

    //Metodo privado auxiliador
    private Insumo buscar(Long id) {
        return insumoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Insumo no encontrado con id " + id + "."));
    }
}
