package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.libro;

import com.biblioteca.oriente.domain.usecase.libro.LibroUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import java.net.URI;

@RestController
@RequiredArgsConstructor
@RequestMapping(LibroController.LIBRO_PATH)
public class LibroController {

    public static final String LIBRO_PATH = "/libro";

    private final LibroTransformer transformer;

    private final LibroUseCase libroUseCase;

    @PostMapping
    public Mono<ResponseEntity<LibroDTO>> crear(@RequestBody LibroDTO libroDTO) {
        return libroUseCase.crearLibro(transformer.toEntity(libroDTO))
                .map(transformer::toDTO)
                .map(creado -> ResponseEntity.created(ubicacion(creado.getIdentificacion())).body(creado));
    }

    @GetMapping(path = "/{identificacion}")
    public Mono<LibroDTO> consultarPorIdentificacion(@PathVariable String identificacion) {
        return libroUseCase.consultarLibro(identificacion)
                .map(transformer::toDTO);
    }

    private static URI ubicacion(String identificacion) {
        return UriComponentsBuilder.fromPath(LIBRO_PATH)
                .pathSegment("{identificacion}")
                .buildAndExpand(identificacion)
                .encode()
                .toUri();
    }

}
