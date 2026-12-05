package com.biblioteca.oriente.domain.model.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RecursoRelacionadoNoEncontradoExceptionTest {

    @Test
    void debeConstruirMensajeConRecursoEIdentificador() {
        RecursoRelacionadoNoEncontradoException exception =
                new RecursoRelacionadoNoEncontradoException("Escritor", "9999");

        assertThat(exception)
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Escritor no existe con identificador: 9999");
        assertThat(exception.getRecurso()).isEqualTo("Escritor");
        assertThat(exception.getIdentificador()).isEqualTo("9999");
    }
}
