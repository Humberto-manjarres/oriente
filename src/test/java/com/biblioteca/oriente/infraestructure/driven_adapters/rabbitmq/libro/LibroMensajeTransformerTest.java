package com.biblioteca.oriente.infraestructure.driven_adapters.rabbitmq.libro;

import com.biblioteca.oriente.domain.model.libro.Libro;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class LibroMensajeTransformerTest {

    private final LibroMensajeTransformer transformer = Mappers.getMapper(LibroMensajeTransformer.class);

    @Test
    void toMensajeDebeCopiarLosDatosDelLibro() {
        Libro libro = new Libro("lib123", "L-001", "Cien años de soledad", null, "1001", "portada.pdf");

        assertThat(transformer.toMensaje(libro))
                .isEqualTo(new LibroCreadoMensaje("lib123", "L-001", "Cien años de soledad", null, "1001"));
    }

    @Test
    void debeRetornarNullCuandoLaEntradaEsNull() {
        assertThat(transformer.toMensaje(null)).isNull();
    }
}
