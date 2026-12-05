package com.biblioteca.oriente.domain.usecase.libro;

import com.biblioteca.oriente.domain.model.escritor.Escritor;
import com.biblioteca.oriente.domain.model.escritor.gateway.EscritorGateway;
import com.biblioteca.oriente.domain.model.exception.CampoObligatorioException;
import com.biblioteca.oriente.domain.model.exception.RecursoDuplicadoException;
import com.biblioteca.oriente.domain.model.exception.RecursoNoEncontradoException;
import com.biblioteca.oriente.domain.model.exception.RecursoRelacionadoNoEncontradoException;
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
    private EscritorGateway escritorGateway;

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
                .identificacionEscritor("1001")
                .build();
    }

    private static Libro libroGuardado() {
        Libro guardado = libroNuevo();
        guardado.setId("lib123");
        return guardado;
    }

    private void escritorExiste() {
        when(escritorGateway.consultarEscritor("1001"))
                .thenReturn(Mono.just(new Escritor("esc1", "1001", "Gabriel García Márquez", "Colombiana")));
    }

    // ---------- crear ----------

    @Test
    void crearLibroDebeGuardarYPublicarCuandoElEscritorExisteYLaIdentificacionNo() {
        Libro nuevo = libroNuevo();
        Libro guardado = libroGuardado();
        escritorExiste();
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
        escritorExiste();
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
        Libro sinDescripcion = Libro.builder()
                .identificacion("L-001").titulo("Cien años de soledad").identificacionEscritor("1001").build();
        Libro guardado = new Libro("lib123", "L-001", "Cien años de soledad", null, "1001", null);
        escritorExiste();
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
        Libro libro = libroNuevo();
        libro.setIdentificacion(identificacion);

        verificarCamposFaltantes(libro, "identificacion");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void crearLibroDebeFallarCuandoFaltaTitulo(String titulo) {
        Libro libro = libroNuevo();
        libro.setTitulo(titulo);

        verificarCamposFaltantes(libro, "titulo");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void crearLibroDebeFallarCuandoFaltaIdentificacionEscritor(String identificacionEscritor) {
        Libro libro = libroNuevo();
        libro.setIdentificacionEscritor(identificacionEscritor);

        verificarCamposFaltantes(libro, "identificacionEscritor");
    }

    @Test
    void crearLibroDebeReportarTodosLosCamposFaltantes() {
        Libro libro = Libro.builder().descripcion("Novela").build();

        verificarCamposFaltantes(libro, "identificacion", "titulo", "identificacionEscritor");
    }

    private void verificarCamposFaltantes(Libro libro, String... campos) {
        StepVerifier.create(libroUseCase.crearLibro(libro))
                .expectErrorSatisfies(error -> {
                    assertThat(error)
                            .isInstanceOf(CampoObligatorioException.class)
                            .hasMessage("Libro: los siguientes campos son obligatorios: " + String.join(", ", campos));
                    CampoObligatorioException faltantes = (CampoObligatorioException) error;
                    assertThat(faltantes.getRecurso()).isEqualTo("Libro");
                    assertThat(faltantes.getCampos()).containsExactly(campos);
                })
                .verify();

        verifyNoInteractions(libroGateway, escritorGateway, libroPublisherGateway);
    }

    @Test
    void crearLibroDebeFallarConRecursoRelacionadoCuandoElEscritorNoExiste() {
        when(escritorGateway.consultarEscritor("1001")).thenReturn(Mono.empty());

        StepVerifier.create(libroUseCase.crearLibro(libroNuevo()))
                .expectErrorSatisfies(error -> {
                    assertThat(error)
                            .isInstanceOf(RecursoRelacionadoNoEncontradoException.class)
                            .hasMessage("Escritor no existe con identificador: 1001");
                    RecursoRelacionadoNoEncontradoException relacionado = (RecursoRelacionadoNoEncontradoException) error;
                    assertThat(relacionado.getRecurso()).isEqualTo("Escritor");
                    assertThat(relacionado.getIdentificador()).isEqualTo("1001");
                })
                .verify();

        verifyNoInteractions(libroGateway, libroPublisherGateway);
    }

    @Test
    void crearLibroDebePropagarErrorAlConsultarElEscritor() {
        when(escritorGateway.consultarEscritor("1001")).thenReturn(Mono.error(new IllegalStateException("fallo mongo")));

        StepVerifier.create(libroUseCase.crearLibro(libroNuevo()))
                .expectErrorMessage("fallo mongo")
                .verify();

        verifyNoInteractions(libroGateway, libroPublisherGateway);
    }

    @Test
    void crearLibroDebeFallarConDuplicadoCuandoLaIdentificacionYaExiste() {
        escritorExiste();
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
        escritorExiste();
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.empty());
        when(libroGateway.crearLibro(nuevo)).thenReturn(Mono.error(new IllegalStateException("fallo mongo")));

        StepVerifier.create(libroUseCase.crearLibro(nuevo))
                .expectErrorMessage("fallo mongo")
                .verify();

        verifyNoInteractions(libroPublisherGateway);
    }

    @Test
    void crearLibroDebePropagarErrorAlConsultarSinGuardar() {
        escritorExiste();
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.error(new IllegalStateException("fallo mongo")));

        StepVerifier.create(libroUseCase.crearLibro(libroNuevo()))
                .expectErrorMessage("fallo mongo")
                .verify();

        verify(libroGateway, never()).crearLibro(any());
        verifyNoInteractions(libroPublisherGateway);
    }

    // ---------- consultar ----------

    @Test
    void consultarLibroDebeRetornarLibroConEscritorYCaratula() {
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.just(libroGuardado()));
        when(libroConsumerGateway.consultarCaratulaLibro("L-001")).thenReturn(Mono.just(new Caratula("portada.pdf")));

        StepVerifier.create(libroUseCase.consultarLibro("L-001"))
                .expectNext(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", "portada.pdf"))
                .verifyComplete();

        verifyNoInteractions(escritorGateway);
    }

    @Test
    void consultarLibroDebeRetornarLibroSinCaratulaCuandoNoHay() {
        when(libroGateway.consultarLibro("L-001")).thenReturn(Mono.just(libroGuardado()));
        when(libroConsumerGateway.consultarCaratulaLibro("L-001")).thenReturn(Mono.empty());

        StepVerifier.create(libroUseCase.consultarLibro("L-001"))
                .expectNext(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", null))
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
