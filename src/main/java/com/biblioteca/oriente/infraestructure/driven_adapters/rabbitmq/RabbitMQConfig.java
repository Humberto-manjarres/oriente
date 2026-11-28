package com.biblioteca.oriente.infraestructure.driven_adapters.rabbitmq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declara (si no existen) el exchange, la cola y el binding de la publicación de libros creados.
 * RabbitAdmin los crea al abrir la primera conexión con el broker.
 */
@Configuration
public class RabbitMQConfig {

    @Bean
    public DirectExchange libroExchange(@Value("${rabbitmq.libro.exchange}") String exchange) {
        return ExchangeBuilder.directExchange(exchange).durable(true).build();
    }

    @Bean
    public Queue libroCaratulaQueue(@Value("${rabbitmq.libro.cola-caratula}") String cola) {
        return QueueBuilder.durable(cola).build();
    }

    @Bean
    public Binding libroCaratulaBinding(Queue libroCaratulaQueue,
                                        DirectExchange libroExchange,
                                        @Value("${rabbitmq.libro.routing-key-creado}") String routingKey) {
        return BindingBuilder.bind(libroCaratulaQueue).to(libroExchange).with(routingKey);
    }

    /** Mensajes en JSON (content-type application/json); Spring Boot lo asigna al RabbitTemplate. */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
