package com.biblioteca.oriente.infraestructure.driven_adapters.rabbitmq.libro;

import com.biblioteca.oriente.domain.model.libro.Libro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import reactor.test.StepVerifier;

import java.net.ConnectException;
import java.time.Duration;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class LibroPublisherAdapterTest {

    private static final String EXCHANGE = "biblioteca.libros";
    private static final String ROUTING_KEY = "libro.creado";

    @Mock
    private RabbitTemplate rabbitTemplate;

    private LibroPublisherAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new LibroPublisherAdapter(rabbitTemplate, Mappers.getMapper(LibroMensajeTransformer.class),
                EXCHANGE, ROUTING_KEY, Duration.ofMillis(300));
    }

    private static Libro libro() {
        return new Libro("lib123", "L-001", "Cien años de soledad", "Novela", "1001", "portada.pdf");
    }

    /** Simula la respuesta del broker sobre el CorrelationData que recibe el template. */
    private void brokerResponde(Consumer<CorrelationData> respuesta) {
        doAnswer(invocacion -> {
            respuesta.accept(invocacion.getArgument(3));
            return null;
        }).when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));
    }

    @Test
    void debeCompletarCuandoElBrokerConfirmaElMensaje() {
        brokerResponde(correlacion -> correlacion.getFuture().complete(new CorrelationData.Confirm(true, null)));

        StepVerifier.create(adapter.publicarLibroCreado(libro()))
                .verifyComplete();

        ArgumentCaptor<CorrelationData> correlacion = ArgumentCaptor.forClass(CorrelationData.class);
        verify(rabbitTemplate).convertAndSend(eq(EXCHANGE), eq(ROUTING_KEY),
                eq((Object) new LibroCreadoMensaje("lib123", "L-001", "Cien años de soledad", "Novela", "1001")),
                correlacion.capture());
        assertThat(correlacion.getValue().getId()).isEqualTo("L-001");
    }

    @Test
    void debeFallarCuandoElBrokerRespondeNack() {
        brokerResponde(correlacion -> correlacion.getFuture().complete(new CorrelationData.Confirm(false, "disco lleno")));

        StepVerifier.create(adapter.publicarLibroCreado(libro()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(PublicacionNoConfirmadaException.class)
                        .hasMessage("RabbitMQ rechazó el mensaje (nack): disco lleno"))
                .verify();
    }

    @Test
    void debeFallarCuandoElMensajeNoLlegaANingunaCola() {
        brokerResponde(correlacion -> {
            correlacion.setReturned(new ReturnedMessage(
                    new Message(new byte[0], new MessageProperties()), 312, "NO_ROUTE", EXCHANGE, ROUTING_KEY));
            correlacion.getFuture().complete(new CorrelationData.Confirm(true, null));
        });

        StepVerifier.create(adapter.publicarLibroCreado(libro()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(PublicacionNoConfirmadaException.class)
                        .hasMessage("RabbitMQ devolvió el mensaje porque no llegó a ninguna cola: "
                                + "312 NO_ROUTE (exchange=biblioteca.libros, routingKey=libro.creado)"))
                .verify();
    }

    @Test
    void debeFallarCuandoElBrokerNoConfirmaATiempo() {
        brokerResponde(correlacion -> {
            // El broker nunca responde.
        });

        StepVerifier.create(adapter.publicarLibroCreado(libro()))
                .expectError(TimeoutException.class)
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void debePropagarElErrorCuandoElBrokerNoEstaDisponible() {
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));

        StepVerifier.create(adapter.publicarLibroCreado(libro()))
                .expectError(AmqpConnectException.class)
                .verify();
    }

    @Test
    void noDebePublicarHastaQueSeSuscriba() {
        adapter.publicarLibroCreado(libro());

        verifyNoInteractions(rabbitTemplate);
    }

    // ---------- log ----------

    private static final String PREFIJO_LOG =
            "No se pudo publicar el libro L-001 en exchange=biblioteca.libros routingKey=libro.creado: ";

    @Test
    void brokerNoDisponibleDebeRegistrarseEnUnaSolaLinea(CapturedOutput salida) {
        doThrow(new AmqpConnectException(new ConnectException("Connection refused: getsockopt")))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));

        StepVerifier.create(adapter.publicarLibroCreado(libro()))
                .expectError(AmqpConnectException.class)
                .verify();

        assertThat(salida.getOut())
                .contains(PREFIJO_LOG + "RabbitMQ no disponible (Connection refused: getsockopt)")
                .doesNotContain("\tat ");
    }

    @Test
    void rechazoDelBrokerDebeRegistrarseEnUnaSolaLinea(CapturedOutput salida) {
        brokerResponde(correlacion -> correlacion.getFuture().complete(new CorrelationData.Confirm(false, "disco lleno")));

        StepVerifier.create(adapter.publicarLibroCreado(libro()))
                .expectError(PublicacionNoConfirmadaException.class)
                .verify();

        assertThat(salida.getOut())
                .contains(PREFIJO_LOG + "RabbitMQ rechazó el mensaje (nack): disco lleno")
                .doesNotContain("\tat ");
    }

    @Test
    void faltaDeConfirmacionDebeRegistrarseEnUnaSolaLinea(CapturedOutput salida) {
        brokerResponde(correlacion -> {
            // El broker nunca responde.
        });

        StepVerifier.create(adapter.publicarLibroCreado(libro()))
                .expectError(TimeoutException.class)
                .verify(Duration.ofSeconds(5));

        assertThat(salida.getOut())
                .contains(PREFIJO_LOG + "RabbitMQ no confirmó el mensaje en 300 ms")
                .doesNotContain("\tat ");
    }

    @Test
    void errorInesperadoDebeRegistrarseConStackTrace(CapturedOutput salida) {
        doThrow(new IllegalStateException("error inesperado"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));

        StepVerifier.create(adapter.publicarLibroCreado(libro()))
                .expectError(IllegalStateException.class)
                .verify();

        assertThat(salida.getOut())
                .contains("No se pudo publicar el libro L-001 en exchange=biblioteca.libros routingKey=libro.creado")
                .contains("java.lang.IllegalStateException: error inesperado")
                .contains("\tat ");
    }
}
