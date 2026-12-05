package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.libro;

import com.biblioteca.oriente.domain.model.libro.Libro;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class LibroTransformerTest {

    private final LibroTransformer transformer = Mappers.getMapper(LibroTransformer.class);

    @Test
    void toEntityDebeConvertirDtoADominioIgnorandoLaCaratula() {
        LibroDTO dto = new LibroDTO("lib123", "L-001", "Cien años de soledad", "Novela", "1001", "inyectada.pdf");

        Libro libro = transformer.toEntity(dto);

        assertThat(libro).isEqualTo(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", null));
    }

    @Test
    void toDtoDebeConvertirDominioADto() {
        Libro libro = new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", "portada.pdf");

        LibroDTO dto = transformer.toDTO(libro);

        assertThat(dto).isEqualTo(new LibroDTO("lib123", "L-001", "Cien años de soledad", "Novela", "1001", "portada.pdf"));
    }

    @Test
    void debeRetornarNullCuandoLaEntradaEsNull() {
        assertThat(transformer.toEntity(null)).isNull();
        assertThat(transformer.toDTO(null)).isNull();
    }
}
