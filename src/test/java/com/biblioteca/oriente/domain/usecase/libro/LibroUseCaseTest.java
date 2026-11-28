package com.biblioteca.oriente.domain.usecase.libro;

import com.biblioteca.oriente.domain.model.exception.CampoObligatorioException;
import com.biblioteca.oriente.domain.model.exception.RecursoDuplicadoException;
import com.biblioteca.oriente.domain.model.exception.RecursoNoEncontradoException;
import com.biblioteca.oriente.domain.model.libro.Caratula;
import com.biblioteca.oriente.domain.model.libro.Libro;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroConsumerGateway;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroGateway;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroPublisherGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LibroUseCaseTest {

    @Mock
    private LibroGateway libroGateway;

    @Mock
    private LibroConsumerGateway libroConsumerGateway;

    @Mock
    private LibroPublisherGateway libroPublisherGateway;

    @InjectMocks
    private LibroUseCase libroUseCase;

    private static Libro libroNuevo() {
        return Libro.builder()
                .identificacion("L-001")
                .titulo("Cien años de soledad")
                .descripcion("Novela")
                .build();
    }

    private static Libro libroGuardado() {
        Libro guardado = libroNuevo();
        guardado.setId("lib123");
        return guardado;
    }

    @Test
    void crearLibroDebeGuardarCuandoLaIdentificacionNoExiste() {
        Libro nuevo = libroNuevo();
        Libro guardado = libroGuardado();
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.empty());
        when(libroGateway.crearLibro(nuevo)).thenReturn(Mono.just(guardado));
        when(libroPublisherGateway.publicarLibroCreado(guardado)).thenReturn(Mono.empty());

        StepVerifier.create(libroUseCase.crearLibro(nuevo))
                .expectNext(guardado)
                .verifyComplete();

        verify(libroGateway).crearLibro(nuevo);
        verify(libroPublisherGateway).publicarLibroCreado(guardado);
        verifyNoInteractions(libroConsumerGateway);
    }

    @Test
    void crearLibroDebeRetornarLibroCreadoAunqueFalleLaPublicacion() {
        Libro nuevo = libroNuevo();
        Libro guardado = libroGuardado();
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.empty());
        when(libroGateway.crearLibro(nuevo)).thenReturn(Mono.just(guardado));
        when(libroPublisherGateway.publicarLibroCreado(guardado))
                .thenReturn(Mono.error(new IllegalStateException("broker caído")));

        StepVerifier.create(libroUseCase.crearLibro(nuevo))
                .expectNext(guardado)
                .verifyComplete();
    }

    @Test
    void crearLibroDebePermitirDescripcionVacia() {
        Libro sinDescripcion = Libro.builder().identificacion("L-001").titulo("Cien años de soledad").build();
        Libro guardado = new Libro("lib123", "L-001", "Cien años de soledad", null, null);
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.empty());
        when(libroGateway.crearLibro(sinDescripcion)).thenReturn(Mono.just(guardado));
        when(libroPublisherGateway.publicarLibroCreado(guardado)).thenReturn(Mono.empty());

        StepVerifier.create(libroUseCase.crearLibro(sinDescripcion))
                .expectNext(guardado)
                .verifyComplete();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void crearLibroDebeFallarCuandoFaltaIdentificacion(String identificacion) {
        Libro libro = Libro.builder().identificacion(identificacion).titulo("Cien años de soledad").build();

        StepVerifier.create(libroUseCase.crearLibro(libro))
                .expectErrorSatisfies(error -> {
                    assertThat(error)
                            .isInstanceOf(CampoObligatorioException.class)
                            .hasMessage("Libro: los siguientes campos son obligatorios: identificacion");
                    assertThat(((CampoObligatorioException) error).getCampos()).containsExactly("identificacion");
                })
                .verify();

        verifyNoInteractions(libroGateway, libroPublisherGateway);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void crearLibroDebeFallarCuandoFaltaTitulo(String titulo) {
        Libro libro = Libro.builder().identificacion("L-001").titulo(titulo).build();

        StepVerifier.create(libroUseCase.crearLibro(libro))
                .expectErrorSatisfies(error -> {
                    assertThat(error)
                            .isInstanceOf(CampoObligatorioException.class)
                            .hasMessage("Libro: los siguientes campos son obligatorios: titulo");
                    assertThat(((CampoObligatorioException) error).getCampos()).containsExactly("titulo");
                })
                .verify();

        verifyNoInteractions(libroGateway, libroPublisherGateway);
    }

    @Test
    void crearLibroDebeReportarTodosLosCamposFaltantes() {
        Libro libro = Libro.builder().descripcion("Novela").build();

        StepVerifier.create(libroUseCase.crearLibro(libro))
                .expectErrorSatisfies(error -> {
                    assertThat(error)
                            .isInstanceOf(CampoObligatorioException.class)
                            .hasMessage("Libro: los siguientes campos son obligatorios: identificacion, titulo");
                    CampoObligatorioException faltantes = (CampoObligatorioException) error;
                    assertThat(faltantes.getRecurso()).isEqualTo("Libro");
                    assertThat(faltantes.getCampos()).containsExactly("identificacion", "titulo");
                })
                .verify();

        verifyNoInteractions(libroGateway, libroPublisherGateway);
    }

    @Test
    void crearLibroDebeFallarConDuplicadoCuandoLaIdentificacionYaExiste() {
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.just(libroGuardado()));

        StepVerifier.create(libroUseCase.crearLibro(libroNuevo()))
                .expectErrorSatisfies(error -> {
                    assertThat(error)
                            .isInstanceOf(RecursoDuplicadoException.class)
                            .hasMessage("Libro ya existe con identificador: L-001");
                    RecursoDuplicadoException duplicado = (RecursoDuplicadoException) error;
                    assertThat(duplicado.getRecurso()).isEqualTo("Libro");
                    assertThat(duplicado.getIdentificador()).isEqualTo("L-001");
                })
                .verify();

        verify(libroGateway, never()).crearLibro(any());
        verifyNoInteractions(libroPublisherGateway);
    }

    @Test
    void crearLibroDebePropagarErrorAlGuardar() {
        Libro nuevo = libroNuevo();
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.empty());
        when(libroGateway.crearLibro(nuevo)).thenReturn(Mono.error(new IllegalStateException("fallo mongo")));

        StepVerifier.create(libroUseCase.crearLibro(nuevo))
                .expectErrorMessage("fallo mongo")
                .verify();
    }

    @Test
    void crearLibroDebePropagarErrorAlConsultarSinGuardar() {
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.error(new IllegalStateException("fallo mongo")));

        StepVerifier.create(libroUseCase.crearLibro(libroNuevo()))
                .expectErrorMessage("fallo mongo")
                .verify();

        verify(libroGateway, never()).crearLibro(any());
        verifyNoInteractions(libroPublisherGateway);
    }

    @Test
    void consultarLibroDebeRetornarLibroConCaratula() {
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.just(libroGuardado()));
        when(libroConsumerGateway.consultarCaratulaLibro("L-001")).thenReturn(Mono.just(new Caratula("portada.pdf")));

        StepVerifier.create(libroUseCase.consultarLibro("L-001"))
                .expectNext(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "portada.pdf"))
                .verifyComplete();
    }

    @Test
    void consultarLibroDebeRetornarLibroSinCaratulaCuandoNoHay() {
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.just(libroGuardado()));
        when(libroConsumerGateway.consultarCaratulaLibro("L-001")).thenReturn(Mono.empty());

        StepVerifier.create(libroUseCase.consultarLibro("L-001"))
                .expectNext(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", null))
                .verifyComplete();
    }

    @Test
    void consultarLibroDebeFallarConRecursoNoEncontradoSinConsultarCaratula() {
        when(libroGateway.consultarLibro("L-999")).thenReturn(Mono.empty());

        StepVerifier.create(libroUseCase.consultarLibro("L-999"))
                .expectErrorSatisfies(error -> {
                    assertThat(error)
                            .isInstanceOf(RecursoNoEncontradoException.class)
                            .hasMessage("Libro no encontrado con identificador: L-999");
                    RecursoNoEncontradoException noEncontrado = (RecursoNoEncontradoException) error;
                    assertThat(noEncontrado.getRecurso()).isEqualTo("Libro");
                    assertThat(noEncontrado.getIdentificador()).isEqualTo("L-999");
                })
                .verify();

        verifyNoInteractions(libroConsumerGateway);
    }

    @Test
    void consultarLibroDebePropagarErrorDelGateway() {
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.error(new IllegalStateException("fallo mongo")));

        StepVerifier.create(libroUseCase.consultarLibro("L-001"))
                .expectErrorMessage("fallo mongo")
                .verify();

        verifyNoInteractions(libroConsumerGateway);
    }
}
