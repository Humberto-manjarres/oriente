package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.libro;

import com.biblioteca.oriente.domain.model.exception.CampoObligatorioException;
import com.biblioteca.oriente.domain.model.exception.RecursoDuplicadoException;
import com.biblioteca.oriente.domain.model.exception.RecursoNoEncontradoException;
import com.biblioteca.oriente.domain.model.libro.Libro;
import com.biblioteca.oriente.domain.usecase.libro.LibroUseCase;
import com.biblioteca.oriente.infraestructure.entry_points.reactive_web.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LibroControllerTest {

    @Mock
    private LibroUseCase libroUseCase;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        LibroController controller = new LibroController(Mappers.getMapper(LibroTransformer.class), libroUseCase);
        webTestClient = WebTestClient.bindToController(controller)
                .controllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static LibroDTO solicitud() {
        return new LibroDTO(null, "L-001", "Cien años de soledad", "Novela", null);
    }

    @Test
    void crearDebeRetornar201ConLocationYLibroCreado() {
        when(libroUseCase.crearLibro(any(Libro.class)))
                .thenReturn(Mono.just(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", null)));

        webTestClient.post()
                .uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(solicitud())
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().location("/libro/L-001")
                .expectBody(LibroDTO.class)
                .isEqualTo(new LibroDTO("lib123", "L-001", "Cien años de soledad", "Novela", null));
    }

    @Test
    void crearDebeRetornar409CuandoLaIdentificacionYaExiste() {
        when(libroUseCase.crearLibro(any(Libro.class)))
                .thenReturn(Mono.error(new RecursoDuplicadoException("Libro", "L-001")));

        webTestClient.post()
                .uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(solicitud())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.error").isEqualTo("Conflict")
                .jsonPath("$.message").isEqualTo("Libro ya existe con identificador: L-001")
                .jsonPath("$.path").isEqualTo("/libro");
    }

    @Test
    void crearDebeRetornar400CuandoFaltanCamposObligatorios() {
        when(libroUseCase.crearLibro(any(Libro.class)))
                .thenReturn(Mono.error(new CampoObligatorioException("Libro", List.of("identificacion", "titulo"))));

        webTestClient.post()
                .uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"descripcion\": \"Novela\"}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.message").isEqualTo("Libro: los siguientes campos son obligatorios: identificacion, titulo")
                .jsonPath("$.path").isEqualTo("/libro");
    }

    @Test
    void crearDebeRetornar400CuandoElJsonEsInvalido() {
        webTestClient.post()
                .uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"identificacion\": \"L-001\", \"titulo\": ")
                .exchange()
                .expectStatus().isBadRequest();

        verifyNoInteractions(libroUseCase);
    }

    @Test
    void crearDebeRetornar500CuandoFallaElCasoDeUso() {
        when(libroUseCase.crearLibro(any(Libro.class)))
                .thenReturn(Mono.error(new IllegalStateException("fallo mongo")));

        webTestClient.post()
                .uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(solicitud())
                .exchange()
                .expectStatus().isEqualTo(500)
                .expectBody()
                .jsonPath("$.message").isEqualTo("Ocurrió un error interno en el servidor");
    }

    @Test
    void consultarPorIdentificacionDebeRetornarLibroExistente() {
        when(libroUseCase.consultarLibro("L-001"))
                .thenReturn(Mono.just(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "portada.pdf")));

        webTestClient.get()
                .uri("/libro/{identificacion}", "L-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody(LibroDTO.class)
                .isEqualTo(new LibroDTO("lib123", "L-001", "Cien años de soledad", "Novela", "portada.pdf"));
    }

    @Test
    void consultarPorIdentificacionDebeRetornar404CuandoNoExiste() {
        when(libroUseCase.consultarLibro("L-999"))
                .thenReturn(Mono.error(new RecursoNoEncontradoException("Libro", "L-999")));

        webTestClient.get()
                .uri("/libro/{identificacion}", "L-999")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.message").isEqualTo("Libro no encontrado con identificador: L-999")
                .jsonPath("$.path").isEqualTo("/libro/L-999");
    }
}
