package com.biblioteca.oriente.infraestructure.driven_adapters.rabbitmq.libro;

import com.biblioteca.oriente.domain.model.libro.Libro;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroPublisherGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;

/**
 * Publica con confirmación del broker (publisher confirms + returns, ver spring.rabbitmq.* en application.yml):
 * solo se considera publicado cuando RabbitMQ responde ack y el mensaje llegó a una cola.
 */
@Slf4j
@Component
public class LibroPublisherAdapter implements LibroPublisherGateway {

    private final RabbitTemplate rabbitTemplate;

    private final LibroMensajeTransformer transformer;

    private final String exchange;

    private final String routingKey;

    private final Duration timeoutConfirmacion;

    public LibroPublisherAdapter(RabbitTemplate rabbitTemplate,
                                 LibroMensajeTransformer transformer,
                                 @Value("${rabbitmq.libro.exchange}") String exchange,
                                 @Value("${rabbitmq.libro.routing-key-creado}") String routingKey,
                                 @Value("${rabbitmq.libro.timeout-confirmacion:3s}") Duration timeoutConfirmacion) {
        this.rabbitTemplate = rabbitTemplate;
        this.transformer = transformer;
        this.exchange = exchange;
        this.routingKey = routingKey;
        this.timeoutConfirmacion = timeoutConfirmacion;
    }

    /**
     * El cliente AMQP es bloqueante: el envío se ejecuta en boundedElastic. Luego se espera, sin bloquear,
     * la confirmación del broker. Spring AMQP registra la devolución (mensaje no enrutable) en
     * CorrelationData antes de completar la confirmación.
     */
    @Override
    public Mono<Void> publicarLibroCreado(Libro libro) {
        return Mono.defer(() -> {
                    CorrelationData correlacion = new CorrelationData(libro.getIdentificacion());
                    return Mono.fromRunnable(() -> rabbitTemplate.convertAndSend(
                                    exchange, routingKey, transformer.toMensaje(libro), correlacion))
                            .subscribeOn(Schedulers.boundedElastic())
                            .then(Mono.fromFuture(correlacion::getFuture))
                            .timeout(timeoutConfirmacion)
                            .flatMap(confirmacion -> validarConfirmacion(confirmacion, correlacion.getReturned()));
                })
                .doOnSuccess(ignorado -> log.info("Libro {} publicado y confirmado en exchange={} routingKey={}",
                        libro.getIdentificacion(), exchange, routingKey))
                .doOnError(error -> log.error("No se pudo publicar el libro {} en exchange={} routingKey={}",
                        libro.getIdentificacion(), exchange, routingKey, error));
    }

    private static Mono<Void> validarConfirmacion(CorrelationData.Confirm confirmacion, ReturnedMessage devuelto) {
        if (!confirmacion.ack()) {
            return Mono.error(new PublicacionNoConfirmadaException(
                    "RabbitMQ rechazó el mensaje (nack): " + confirmacion.reason()));
        }
        if (devuelto != null) {
            return Mono.error(new PublicacionNoConfirmadaException(String.format(
                    "RabbitMQ devolvió el mensaje porque no llegó a ninguna cola: %d %s (exchange=%s, routingKey=%s)",
                    devuelto.getReplyCode(), devuelto.getReplyText(), devuelto.getExchange(), devuelto.getRoutingKey())));
        }
        return Mono.empty();
    }
}
