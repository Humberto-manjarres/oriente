package com.biblioteca.oriente.infraestructure.driven_adapters.reactive_web.libro;

import com.biblioteca.oriente.domain.model.libro.Caratula;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import reactor.test.StepVerifier;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

/**
 * Prueba el adapter contra un servidor HTTP local (JDK) que simula el servicio de carátulas.
 */
class LibroConsumerAdapterTest {

    private static final String RUTA = "/caratula/libro/";

    private HttpServer server;
    private LibroConsumerAdapter adapter;

    private final AtomicReference<String> rutaRecibida = new AtomicReference<>();
    private volatile int estado = 200;
    private volatile String cuerpo = "{\"caratula\": \"portada.pdf\"}";
    private volatile long demoraMs = 0;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            rutaRecibida.set(exchange.getRequestURI().getRawPath());
            esperar(demoraMs);
            byte[] respuesta = cuerpo.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(estado, respuesta.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(respuesta);
            }
        });
        server.start();
        // Timeout amplio: la primera conexión de Netty en la JVM puede tardar varios segundos en arrancar.
        adapter = new LibroConsumerAdapter(baseUrl(), RUTA, Duration.ofSeconds(10));
    }

    private String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private static void esperar(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void debeRetornarLaCaratulaDelServicio() {
        StepVerifier.create(adapter.consultarCaratulaLibro("123"))
                .expectNext(new Caratula("portada.pdf"))
                .verifyComplete();

        assertThat(rutaRecibida.get()).isEqualTo("/caratula/libro/123");
    }

    @Test
    void debeCodificarLaIdentificacionEnLaRuta() {
        StepVerifier.create(adapter.consultarCaratulaLibro("CC 10/01"))
                .expectNext(new Caratula("portada.pdf"))
                .verifyComplete();

        assertThat(rutaRecibida.get()).isEqualTo("/caratula/libro/CC%2010%2F01");
    }

    @Test
    void debeCompletarVacioCuandoElServicioResponde404() {
        estado = 404;
        cuerpo = "{\"error\": \"no encontrado\"}";

        StepVerifier.create(adapter.consultarCaratulaLibro("L-001"))
                .verifyComplete();
    }

    @Test
    void debeCompletarVacioCuandoElServicioFalla() {
        estado = 500;
        cuerpo = "{}";

        StepVerifier.create(adapter.consultarCaratulaLibro("123"))
                .verifyComplete();
    }

    @Test
    void debeCompletarVacioCuandoLaRespuestaNoTraeCaratula() {
        cuerpo = "{\"message\": \"Petición no valida!\"}";

        StepVerifier.create(adapter.consultarCaratulaLibro("2"))
                .verifyComplete();
    }

    @Test
    void debeCompletarVacioCuandoElServicioNoRespondeATiempo() {
        demoraMs = 2000;
        LibroConsumerAdapter adapterConTimeoutCorto = new LibroConsumerAdapter(baseUrl(), RUTA, Duration.ofMillis(500));

        StepVerifier.create(adapterConTimeoutCorto.consultarCaratulaLibro("123"))
                .verifyComplete();
    }

    @Test
    void debeCompletarVacioCuandoElServicioNoEstaDisponible() {
        server.stop(0);

        StepVerifier.create(adapter.consultarCaratulaLibro("123"))
                .verifyComplete();
    }

    @Test
    void configureHeadersNoAgregaHeaders() {
        HttpHeaders headers = new HttpHeaders();

        assertThatNoException().isThrownBy(() -> adapter.configureHeaders(headers));
        assertThat(headers.isEmpty()).isTrue();
    }
}
