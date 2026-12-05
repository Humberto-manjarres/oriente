package com.biblioteca.oriente.domain.model.exception;

/**
 * La petición hace referencia a otro recurso que no existe (p. ej. un libro con un escritor inexistente).
 * Se diferencia de RecursoNoEncontradoException (404), que indica que no existe el recurso consultado.
 */
public class RecursoRelacionadoNoEncontradoException extends RuntimeException {

    private final String recurso;
    private final String identificador;

    public RecursoRelacionadoNoEncontradoException(String recurso, String identificador) {
        super(recurso + " no existe con identificador: " + identificador);
        this.recurso = recurso;
        this.identificador = identificador;
    }

    public String getRecurso() {
        return recurso;
    }

    public String getIdentificador() {
        return identificador;
    }
}
