package com.biblioteca.oriente.infraestructure.driven_adapters.reactive_repository.libro_mongo;

import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

public interface LibroRepository extends ReactiveMongoRepository<LibroEntity, String> {
    Mono<LibroEntity> findByIdentificacion(String identificacion);
}
