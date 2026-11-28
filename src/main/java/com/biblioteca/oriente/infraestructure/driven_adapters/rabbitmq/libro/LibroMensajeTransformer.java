package com.biblioteca.oriente.infraestructure.driven_adapters.rabbitmq.libro;

import com.biblioteca.oriente.domain.model.libro.Libro;
import org.mapstruct.Mapper;

@Mapper
public interface LibroMensajeTransformer {
    LibroCreadoMensaje toMensaje(Libro libro);
}
