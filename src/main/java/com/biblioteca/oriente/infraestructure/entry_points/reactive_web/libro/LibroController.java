package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.libro;

import com.biblioteca.oriente.domain.usecase.libro.LibroUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequiredArgsConstructor
@RequestMapping("/libro")
public class LibroController {

    private final LibroTransformer transformer;

    private final LibroUseCase libroUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<LibroDTO> crear(@RequestBody LibroDTO libroDTO) {
        return libroUseCase.crearLibro(transformer.toEntity(libroDTO))
                .map(transformer::toDTO);
    }

    @GetMapping(path = "/{identificacion}")
    public Mono<LibroDTO> consultarPorIdentificacion(@PathVariable String identificacion) {
        return libroUseCase.consultarLibro(identificacion)
                .map(transformer::toDTO);
    }

}
