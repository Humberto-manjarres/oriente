package com.biblioteca.oriente.infraestructure.driven_adapters.rabbitmq.libro;

/**
 * El broker no confirmó el mensaje: respondió nack o lo devolvió por no poder enrutarlo a ninguna cola.
 */
public class PublicacionNoConfirmadaException extends RuntimeException {

    public PublicacionNoConfirmadaException(String message) {
        super(message);
    }
}
