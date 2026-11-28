package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.libro;

import com.biblioteca.oriente.domain.model.libro.Libro;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface LibroTransformer {
    LibroDTO toDTO(Libro libro);

    // La carátula la entrega el servicio externo; no se acepta desde el cliente.
    @Mapping(target = "caratula", ignore = true)
    Libro toEntity(LibroDTO libroDTO);
}
