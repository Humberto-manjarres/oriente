package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.escritor;

import com.biblioteca.oriente.domain.usecase.escritor.EscritorUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequiredArgsConstructor
@RequestMapping("/escritor")
public class EscritorController {

    private final EscritorTransformer transformer;

    private final EscritorUseCase escritorUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<EscritorDTO> crear(@RequestBody EscritorDTO escritorDTO) {
        return escritorUseCase.crearEscritor(transformer.toEntity(escritorDTO))
                .map(transformer::toDTO);
    }

    @GetMapping(path = "/{identificacion}")
    public Mono<EscritorDTO> consultarPorIdentificacion(@PathVariable String identificacion) {
        return escritorUseCase.obtenerEscritorPorId(identificacion)
                .map(transformer::toDTO);
    }

}
