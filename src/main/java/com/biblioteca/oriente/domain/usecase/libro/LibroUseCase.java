package com.biblioteca.oriente.domain.usecase.libro;

import com.biblioteca.oriente.domain.model.escritor.gateway.EscritorGateway;
import com.biblioteca.oriente.domain.model.exception.CampoObligatorioException;
import com.biblioteca.oriente.domain.model.exception.RecursoDuplicadoException;
import com.biblioteca.oriente.domain.model.exception.RecursoNoEncontradoException;
import com.biblioteca.oriente.domain.model.exception.RecursoRelacionadoNoEncontradoException;
import com.biblioteca.oriente.domain.model.libro.Libro;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroConsumerGateway;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroGateway;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroPublisherGateway;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
public class LibroUseCase {

    private static final String RECURSO = "Libro";

    private static final String RECURSO_ESCRITOR = "Escritor";

    private final LibroGateway libroGateway;

    private final EscritorGateway escritorGateway;

    private final LibroConsumerGateway libroConsumerGateway;

    private final LibroPublisherGateway libroPublisherGateway;

    /**
     * Crea el libro si:
     * <ol>
     *     <li>trae los campos obligatorios (identificacion, titulo, identificacionEscritor),</li>
     *     <li>el escritor existe,</li>
     *     <li>no existe otro libro con la misma identificación.</li>
     * </ol>
     * Después publica el libro creado para que se genere su carátula; si la publicación falla,
     * el libro igual se considera creado.
     */
    public Mono<Libro> crearLibro(Libro libro) {
        List<String> faltantes = camposObligatoriosFaltantes(libro);
        if (!faltantes.isEmpty()) {
            return Mono.error(new CampoObligatorioException(RECURSO, faltantes));
        }
        return validarEscritorExistente(libro.getIdentificacionEscritor())
                .then(Mono.defer(() -> libroGateway.consultarLibro(libro.getIdentificacion())))
                .flatMap(existente -> Mono.<Libro>error(
                        new RecursoDuplicadoException(RECURSO, libro.getIdentificacion())))
                .switchIfEmpty(Mono.defer(() -> libroGateway.crearLibro(libro)))
                .flatMap(this::publicarLibroCreado);
    }

    private Mono<Void> validarEscritorExistente(String identificacionEscritor) {
        return escritorGateway.consultarEscritor(identificacionEscritor)
                .switchIfEmpty(Mono.error(() ->
                        new RecursoRelacionadoNoEncontradoException(RECURSO_ESCRITOR, identificacionEscritor)))
                .then();
    }

    private Mono<Libro> publicarLibroCreado(Libro creado) {
        return libroPublisherGateway.publicarLibroCreado(creado)
                .onErrorResume(error -> Mono.empty())
                .thenReturn(creado);
    }

    /**
     * Consulta el libro y le agrega la carátula del servicio externo. Si no hay carátula,
     * el libro se devuelve igual con caratula en null.
     */
    public Mono<Libro> consultarLibro(String identificacion) {
        return libroGateway.consultarLibro(identificacion)
                .switchIfEmpty(Mono.error(() -> new RecursoNoEncontradoException(RECURSO, identificacion)))
                .flatMap(this::agregarCaratula);
    }

    private Mono<Libro> agregarCaratula(Libro libro) {
        return libroConsumerGateway.consultarCaratulaLibro(libro.getIdentificacion())
                .map(caratula -> {
                    libro.setCaratula(caratula.getCaratula());
                    return libro;
                })
                .defaultIfEmpty(libro);
    }

    private static List<String> camposObligatoriosFaltantes(Libro libro) {
        List<String> faltantes = new ArrayList<>();
        if (estaVacio(libro.getIdentificacion())) {
            faltantes.add("identificacion");
        }
        if (estaVacio(libro.getTitulo())) {
            faltantes.add("titulo");
        }
        if (estaVacio(libro.getIdentificacionEscritor())) {
            faltantes.add("identificacionEscritor");
        }
        return faltantes;
    }

    private static boolean estaVacio(String valor) {
        return valor == null || valor.isBlank();
    }
}
