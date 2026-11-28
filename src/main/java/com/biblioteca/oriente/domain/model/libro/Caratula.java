package com.biblioteca.oriente.domain.model.libro;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Carátula de un libro según el servicio externo de carátulas: {"caratula": "<archivo>"}.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Caratula {
    private String caratula;
}
