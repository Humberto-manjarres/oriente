package com.biblioteca.oriente.domain.model.libro.gateway;

import com.biblioteca.oriente.domain.model.libro.Caratula;
import reactor.core.publisher.Mono;

public interface LibroConsumerGateway {

    /**
     * Consulta la carátula del libro en el servicio externo.
     * Completa vacío si el libro no tiene carátula o el servicio no responde correctamente.
     */
    Mono<Caratula> consultarCaratulaLibro(String identificacion);
}
