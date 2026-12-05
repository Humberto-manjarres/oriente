package com.biblioteca.oriente.infraestructure.driven_adapters.rabbitmq.libro;

/**
 * Contrato del mensaje publicado en RabbitMQ cuando se crea un libro (se serializa como JSON).
 */
public record LibroCreadoMensaje(
        String id,
        String identificacion,
        String titulo,
        String descripcion,
        String identificacionEscritor
) {
}
