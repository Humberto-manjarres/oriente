package com.biblioteca.oriente.infraestructure.driven_adapters.rabbitmq;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;

import static org.assertj.core.api.Assertions.assertThat;

class RabbitMQConfigTest {

    private final RabbitMQConfig config = new RabbitMQConfig();

    @Test
    void debeDeclararExchangeColaYBindingDurables() {
        DirectExchange exchange = config.libroExchange("biblioteca.libros");
        Queue cola = config.libroCaratulaQueue("libro.caratula.generar");
        Binding binding = config.libroCaratulaBinding(cola, exchange, "libro.creado");

        assertThat(exchange.getName()).isEqualTo("biblioteca.libros");
        assertThat(exchange.isDurable()).isTrue();
        assertThat(cola.getName()).isEqualTo("libro.caratula.generar");
        assertThat(cola.isDurable()).isTrue();
        assertThat(binding.getExchange()).isEqualTo("biblioteca.libros");
        assertThat(binding.getDestination()).isEqualTo("libro.caratula.generar");
        assertThat(binding.getRoutingKey()).isEqualTo("libro.creado");
    }

    @Test
    void debeUsarConversorJson() {
        assertThat(config.jsonMessageConverter()).isInstanceOf(JacksonJsonMessageConverter.class);
    }
}
