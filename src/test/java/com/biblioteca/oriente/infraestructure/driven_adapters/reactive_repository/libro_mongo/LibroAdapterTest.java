package com.biblioteca.oriente.infraestructure.driven_adapters.reactive_repository.libro_mongo;

import com.biblioteca.oriente.domain.model.exception.RecursoDuplicadoException;
import com.biblioteca.oriente.domain.model.libro.Libro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LibroAdapterTest {

    @Mock
    private LibroRepository repository;

    private LibroAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new LibroAdapter(repository, Mappers.getMapper(LibroTransformerRepository.class));
    }

    @Test
    void crearLibroDebeInsertarEntityYRetornarDominio() {
        Libro nuevo = new Libro(null, "L-001", "Cien años de soledad", "Novela", "1001", null);
        LibroEntity guardada = new LibroEntity("lib123", "L-001", "Cien años de soledad", "Novela", "1001");
        when(repository.insert(any(LibroEntity.class))).thenReturn(Mono.just(guardada));

        StepVerifier.create(adapter.crearLibro(nuevo))
                .expectNext(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", null))
                .verifyComplete();

        ArgumentCaptor<LibroEntity> captor = ArgumentCaptor.forClass(LibroEntity.class);
        verify(repository).insert(captor.capture());
        verify(repository, never()).save(any(LibroEntity.class));
        assertThat(captor.getValue().getId()).isNull();
        assertThat(captor.getValue().getIdentificacion()).isEqualTo("L-001");
        assertThat(captor.getValue().getTitulo()).isEqualTo("Cien años de soledad");
        assertThat(captor.getValue().getDescripcion()).isEqualTo("Novela");
        assertThat(captor.getValue().getIdentificacionEscritor()).isEqualTo("1001");
    }

    @Test
    void crearLibroDebeTraducirLlaveDuplicadaAExcepcionDeDominio() {
        Libro nuevo = new Libro(null, "L-001", "Cien años de soledad", "Novela", "1001", null);
        when(repository.insert(any(LibroEntity.class)))
                .thenReturn(Mono.error(new DuplicateKeyException("E11000 duplicate key error")));

        StepVerifier.create(adapter.crearLibro(nuevo))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(RecursoDuplicadoException.class)
                        .hasMessage("Libro ya existe con identificador: L-001"))
                .verify();
    }

    @Test
    void crearLibroDebePropagarOtrosErroresDelRepositorio() {
        Libro nuevo = new Libro(null, "L-001", "Cien años de soledad", "Novela", "1001", null);
        when(repository.insert(any(LibroEntity.class))).thenReturn(Mono.error(new IllegalStateException("fallo mongo")));

        StepVerifier.create(adapter.crearLibro(nuevo))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage("fallo mongo"))
                .verify();
    }

    @Test
    void consultarLibroDebeRetornarDominioCuandoExiste() {
        LibroEntity entity = new LibroEntity("lib123", "L-001", "Cien años de soledad", "Novela", "1001");
        when(repository.findByIdentificacion("L-001")).thenReturn(Mono.just(entity));

        StepVerifier.create(adapter.consultarLibro("L-001"))
                .expectNext(new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", null))
                .verifyComplete();
    }

    @Test
    void consultarLibroDebeCompletarVacioCuandoNoExiste() {
        when(repository.findByIdentificacion("L-999")).thenReturn(Mono.empty());

        StepVerifier.create(adapter.consultarLibro("L-999"))
                .verifyComplete();
    }

    @Test
    void consultarLibroDebePropagarErrorDelRepositorio() {
        when(repository.findByIdentificacion("L-001")).thenReturn(Mono.error(new IllegalStateException("fallo mongo")));

        StepVerifier.create(adapter.consultarLibro("L-001"))
                .expectErrorMessage("fallo mongo")
                .verify();
    }
}
