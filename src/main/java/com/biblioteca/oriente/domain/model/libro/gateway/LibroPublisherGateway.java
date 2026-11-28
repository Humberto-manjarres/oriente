package com.biblioteca.oriente.domain.model.libro.gateway;

import com.biblioteca.oriente.domain.model.libro.Libro;
import reactor.core.publisher.Mono;

public interface LibroPublisherGateway {

    /**
     * Publica el libro recién creado para que otro servicio genere su carátula.
     */
    Mono<Void> publicarLibroCreado(Libro libro);
}
