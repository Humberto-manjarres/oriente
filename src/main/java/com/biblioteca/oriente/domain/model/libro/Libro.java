package com.biblioteca.oriente.domain.model.libro;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Libro {
    private String id;
    private String identificacion;         // Identificador único del libro
    private String titulo;
    private String descripcion;
    private String identificacionEscritor; // Escritor del libro (un escritor puede tener muchos libros)
    private String caratula;               // Se obtiene del servicio externo al consultar; no se persiste
}
