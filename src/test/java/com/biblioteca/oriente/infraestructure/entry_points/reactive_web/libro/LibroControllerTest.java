package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.libro;

import com.biblioteca.oriente.domain.model.exception.CampoObligatorioException;
import com.biblioteca.oriente.domain.model.exception.RecursoDuplicadoException;
import com.biblioteca.oriente.domain.model.exception.RecursoNoEncontradoException;
import com.biblioteca.oriente.domain.model.exception.RecursoRelacionadoNoEncontradoException;
import com.biblioteca.oriente.domain.model.libro.Libro;
import com.biblioteca.oriente.domain.usecase.libro.LibroUseCase;
import com.biblioteca.oriente.infraestructure.entry_points.reactive_web.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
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
        return new LibroDTO(null, "L-001", "Cien años de soledad", "Novela", "1001", null);
    }

    @Test
    void crearDebeRetornar201ConLibroCreado() {
        when(libroUseCase.crearLibro(any(Libro.class)))
                .thenReturn(Mono.just(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", null)));

        webTestClient.post()
                .uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(solicitud())
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().doesNotExist("Location")
                .expectBody(LibroDTO.class)
                .isEqualTo(new LibroDTO("lib123", "L-001", "Cien años de soledad", "Novela", "1001", null));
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
    void crearDebeEnviarLaIdentificacionDelEscritorAlCasoDeUso() {
        when(libroUseCase.crearLibro(any(Libro.class)))
                .thenReturn(Mono.just(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", null)));

        webTestClient.post()
                .uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"identificacion\": \"L-001\", \"titulo\": \"Cien años de soledad\", "
                        + "\"identificacionEscritor\": \"1001\"}")
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.identificacionEscritor").isEqualTo("1001");

        ArgumentCaptor<Libro> captor = ArgumentCaptor.forClass(Libro.class);
        verify(libroUseCase).crearLibro(captor.capture());
        assertThat(captor.getValue().getIdentificacionEscritor()).isEqualTo("1001");
    }

    @Test
    void crearDebeRetornar422CuandoElEscritorNoExiste() {
        when(libroUseCase.crearLibro(any(Libro.class)))
                .thenReturn(Mono.error(new RecursoRelacionadoNoEncontradoException("Escritor", "9999")));

        webTestClient.post()
                .uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(solicitud())
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.status").isEqualTo(422)
                .jsonPath("$.error").isEqualTo("Unprocessable Content")
                .jsonPath("$.message").isEqualTo("Escritor no existe con identificador: 9999")
                .jsonPath("$.path").isEqualTo("/libro")
                .jsonPath("$.timestamp").exists();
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
                .thenReturn(Mono.just(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", "portada.pdf")));

        webTestClient.get()
                .uri("/libro/{identificacion}", "L-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody(LibroDTO.class)
                .isEqualTo(new LibroDTO("lib123", "L-001", "Cien años de soledad", "Novela", "1001", "portada.pdf"));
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
