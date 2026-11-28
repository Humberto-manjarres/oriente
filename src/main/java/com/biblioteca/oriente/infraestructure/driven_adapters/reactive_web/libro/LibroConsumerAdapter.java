package com.biblioteca.oriente.infraestructure.driven_adapters.reactive_web.libro;

import com.biblioteca.oriente.domain.model.libro.Caratula;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroConsumerGateway;
import com.biblioteca.oriente.infraestructure.driven_adapters.reactive_web.base.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;


@Slf4j
@Service
public class LibroConsumerAdapter extends Consumer implements LibroConsumerGateway {

    private final String uri;

    private final Duration timeout;

    public LibroConsumerAdapter(@Value("${api.caratula.url}") String baseUrl,
                                @Value("${caratula.uri}") String uri,
                                @Value("${api.caratula.timeout:3s}") Duration timeout) {
        super(baseUrl);
        this.uri = uri;
        this.timeout = timeout;
    }

    /**
     * La carátula es información complementaria: si el servicio responde con error, no responde a tiempo
     * o no trae carátula, se completa vacío para que la consulta del libro no falle.
     */
    @Override
    public Mono<Caratula> consultarCaratulaLibro(String identificacion) {
        return getRequest(uri + "{identificacion}", Caratula.class, identificacion)
                .timeout(timeout)
                .filter(caratula -> caratula.getCaratula() != null)
                .onErrorResume(error -> {
                    log.warn("No se pudo consultar la carátula del libro {}: {}", identificacion, error.toString());
                    return Mono.empty();
                });
    }

    @Override
    public void configureHeaders(HttpHeaders headers) {
        // El servicio de carátulas no requiere headers adicionales.
    }
}
