package com.biblioteca.oriente.infraestructure.driven_adapters.reactive_repository.libro_mongo;

import com.biblioteca.oriente.domain.model.libro.Libro;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface LibroTransformerRepository {
    LibroEntity toEntity(Libro libro);

    // La carátula no se persiste: viene del servicio externo al consultar.
    @Mapping(target = "caratula", ignore = true)
    Libro toDomain(LibroEntity libroEntity);
}
