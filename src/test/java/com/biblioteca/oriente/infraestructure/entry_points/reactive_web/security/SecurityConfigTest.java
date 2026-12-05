package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.security;

import com.biblioteca.oriente.application.TransformerConfig;
import com.biblioteca.oriente.domain.model.escritor.Escritor;
import com.biblioteca.oriente.domain.model.libro.Libro;
import com.biblioteca.oriente.domain.usecase.escritor.EscritorUseCase;
import com.biblioteca.oriente.domain.usecase.libro.LibroUseCase;
import com.biblioteca.oriente.infraestructure.entry_points.reactive_web.escritor.EscritorController;
import com.biblioteca.oriente.infraestructure.entry_points.reactive_web.libro.LibroController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

/**
 * Reglas de acceso de los endpoints con la cadena de seguridad real (SecurityConfig).
 * Los tokens se simulan con mockJwt(); el decodificador real de Keycloak no se usa.
 */
@WebFluxTest(controllers = {EscritorController.class, LibroController.class})
@Import({SecurityConfig.class, KeycloakRolesConverter.class, SecurityErrorHandler.class, TransformerConfig.class})
class SecurityConfigTest {

    private static final String LIBRO_JSON =
            "{\"identificacion\": \"20\", \"titulo\": \"Relato de un náufrago\", \"identificacionEscritor\": \"1001\"}";

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private EscritorUseCase escritorUseCase;

    @MockitoBean
    private LibroUseCase libroUseCase;

    @MockitoBean
    private ReactiveJwtDecoder jwtDecoder;

    private static SimpleGrantedAuthority rol(String rol) {
        return new SimpleGrantedAuthority("ROLE_" + rol);
    }

    private static Libro libro() {
        return new Libro("lib1", "20", "Relato de un náufrago", null, "1001", null);
    }

    // ---------- sin token / token inválido → 401 ----------

    @Test
    void getSinTokenDebeRetornar401ConErrorResponse() {
        webTestClient.get().uri("/libro/20")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("Unauthorized")
                .jsonPath("$.message").isEqualTo(SecurityErrorHandler.MENSAJE_NO_AUTENTICADO)
                .jsonPath("$.path").isEqualTo("/libro/20")
                .jsonPath("$.timestamp").exists();

        verifyNoInteractions(libroUseCase);
    }

    @Test
    void postSinTokenDebeRetornar401() {
        webTestClient.post().uri("/escritor")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"identificacion\": \"1001\", \"nombre\": \"Gabriel\"}")
                .exchange()
                .expectStatus().isUnauthorized();

        verifyNoInteractions(escritorUseCase);
    }

    @Test
    void tokenInvalidoDebeRetornar401() {
        when(jwtDecoder.decode(anyString())).thenReturn(Mono.error(new BadJwtException("firma inválida")));

        webTestClient.get().uri("/libro/20")
                .header(HttpHeaders.AUTHORIZATION, "Bearer token-falso")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.message").isEqualTo(SecurityErrorHandler.MENSAJE_NO_AUTENTICADO);

        verifyNoInteractions(libroUseCase);
    }

    // ---------- lector ----------

    @Test
    void lectorPuedeConsultarLibros() {
        when(libroUseCase.consultarLibro("20")).thenReturn(Mono.just(libro()));

        webTestClient.mutateWith(mockJwt().authorities(rol("lector")))
                .get().uri("/libro/20")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.identificacion").isEqualTo("20");
    }

    @Test
    void lectorPuedeConsultarEscritores() {
        when(escritorUseCase.obtenerEscritorPorId("1001"))
                .thenReturn(Mono.just(new Escritor("e1", "1001", "Gabriel García Márquez", "Colombiana")));

        webTestClient.mutateWith(mockJwt().authorities(rol("lector")))
                .get().uri("/escritor/1001")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void lectorNoPuedeCrearLibrosDebeRetornar403ConErrorResponse() {
        webTestClient.mutateWith(mockJwt().authorities(rol("lector")))
                .post().uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(LIBRO_JSON)
                .exchange()
                .expectStatus().isForbidden()
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(403)
                .jsonPath("$.error").isEqualTo("Forbidden")
                .jsonPath("$.message").isEqualTo(SecurityErrorHandler.MENSAJE_SIN_PERMISOS)
                .jsonPath("$.path").isEqualTo("/libro");

        verifyNoInteractions(libroUseCase);
    }

    @Test
    void lectorNoPuedeCrearEscritores() {
        webTestClient.mutateWith(mockJwt().authorities(rol("lector")))
                .post().uri("/escritor")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"identificacion\": \"1001\", \"nombre\": \"Gabriel\"}")
                .exchange()
                .expectStatus().isForbidden();

        verifyNoInteractions(escritorUseCase);
    }

    // ---------- admin ----------

    @Test
    void adminPuedeCrearLibros() {
        when(libroUseCase.crearLibro(any(Libro.class))).thenReturn(Mono.just(libro()));

        webTestClient.mutateWith(mockJwt().authorities(rol("admin")))
                .post().uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(LIBRO_JSON)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.identificacion").isEqualTo("20");
    }

    @Test
    void adminPuedeCrearEscritores() {
        when(escritorUseCase.crearEscritor(any(Escritor.class)))
                .thenReturn(Mono.just(new Escritor("e1", "1001", "Gabriel", null)));

        webTestClient.mutateWith(mockJwt().authorities(rol("admin")))
                .post().uri("/escritor")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"identificacion\": \"1001\", \"nombre\": \"Gabriel\"}")
                .exchange()
                .expectStatus().isCreated();
    }

    @Test
    void adminPuedeConsultarLibros() {
        when(libroUseCase.consultarLibro("20")).thenReturn(Mono.just(libro()));

        webTestClient.mutateWith(mockJwt().authorities(rol("admin")))
                .get().uri("/libro/20")
                .exchange()
                .expectStatus().isOk();
    }

    // ---------- rutas no declaradas ----------

    @Test
    void metodoNoDeclaradoDebeDenegarseAunqueSeaAdmin() {
        webTestClient.mutateWith(mockJwt().authorities(rol("admin")))
                .put().uri("/libro")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(LIBRO_JSON)
                .exchange()
                .expectStatus().isForbidden();

        verifyNoInteractions(libroUseCase);
    }

    @Test
    void tokenSinRolesNoPuedeConsultar() {
        webTestClient.mutateWith(mockJwt())
                .get().uri("/libro/20")
                .exchange()
                .expectStatus().isForbidden();

        verifyNoInteractions(libroUseCase);
    }
}
