package com.biblioteca.oriente.application;

import com.biblioteca.oriente.domain.model.escritor.gateway.EscritorGateway;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroConsumerGateway;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroGateway;
import com.biblioteca.oriente.domain.model.libro.gateway.LibroPublisherGateway;
import com.biblioteca.oriente.domain.usecase.escritor.EscritorUseCase;
import com.biblioteca.oriente.domain.usecase.libro.LibroUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UsecaseConfig {

    @Bean
    public EscritorUseCase escritorUseCase(EscritorGateway escritorGateway) {
        return new EscritorUseCase(escritorGateway);
    }

    @Bean
    public LibroUseCase libroUseCase(LibroGateway libroGateway,
                                     EscritorGateway escritorGateway,
                                     LibroConsumerGateway libroConsumerGateway,
                                     LibroPublisherGateway libroPublisherGateway) {
        return new LibroUseCase(libroGateway, escritorGateway, libroConsumerGateway, libroPublisherGateway);
    }
}
