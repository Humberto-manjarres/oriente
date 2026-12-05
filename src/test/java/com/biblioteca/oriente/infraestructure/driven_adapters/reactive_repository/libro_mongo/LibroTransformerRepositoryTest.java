package com.biblioteca.oriente.infraestructure.driven_adapters.reactive_repository.libro_mongo;

import com.biblioteca.oriente.domain.model.libro.Libro;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class LibroTransformerRepositoryTest {

    private final LibroTransformerRepository mapper = Mappers.getMapper(LibroTransformerRepository.class);

    @Test
    void toEntityDebeCopiarTodosLosCampos() {
        Libro libro = new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", "portada.pdf");

        LibroEntity entity = mapper.toEntity(libro);

        assertThat(entity.getId()).isEqualTo("lib123");
        assertThat(entity.getIdentificacion()).isEqualTo("L-001");
        assertThat(entity.getTitulo()).isEqualTo("Cien años de soledad");
        assertThat(entity.getDescripcion()).isEqualTo("Novela");
        assertThat(entity.getIdentificacionEscritor()).isEqualTo("1001");
    }

    @Test
    void toDomainDebeCopiarTodosLosCampos() {
        LibroEntity entity = new LibroEntity("lib123", "L-001", "Cien años de soledad", "Novela", "1001");

        Libro libro = mapper.toDomain(entity);

        assertThat(libro).isEqualTo(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", null));
    }

    @Test
    void debeRetornarNullCuandoLaEntradaEsNull() {
        assertThat(mapper.toEntity(null)).isNull();
        assertThat(mapper.toDomain(null)).isNull();
    }
}
