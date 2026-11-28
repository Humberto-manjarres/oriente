package com.biblioteca.oriente.infraestructure.driven_adapters.reactive_repository.libro_mongo;

import com.biblioteca.oriente.domain.model.exception.RecursoDuplicadoException;
import com.biblioteca.oriente.domain.model.libro.Libro;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;


@Slf4j
@RequiredArgsConstructor
@Repository
public class LibroAdapter implements LibroGateway {

    private final LibroRepository libroRepository;

    private final LibroTransformerRepository libroTransformerRepository;

    /**
     * Usa insert (no save) para no sobrescribir documentos. Si dos peticiones simultáneas pasan la
     * validación del caso de uso, el índice único sobre identificacion rechaza la segunda.
     */
    @Override
    public Mono<Libro> crearLibro(Libro libro) {
        return Mono.fromSupplier(() -> libroTransformerRepository.toEntity(libro))
                .flatMap(libroRepository::insert)
                .doOnNext(guardado -> log.debug("Libro guardado: id={} identificacion={}",
                        guardado.getId(), guardado.getIdentificacion()))
                .onErrorMap(DuplicateKeyException.class,
                        error -> new RecursoDuplicadoException("Libro", libro.getIdentificacion()))
                .map(libroTransformerRepository::toDomain);
    }

    @Override
    public Mono<Libro> consultarLibro(String identificacion) {
        return libroRepository.findByIdentificacion(identificacion)
                .map(libroTransformerRepository::toDomain);
    }
}
