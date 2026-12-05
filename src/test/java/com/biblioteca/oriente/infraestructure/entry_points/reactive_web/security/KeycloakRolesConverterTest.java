package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakRolesConverterTest {

    private final KeycloakRolesConverter converter = new KeycloakRolesConverter();

    private static Jwt.Builder jwt() {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("2f1c-uuid")
                .claim("preferred_username", "admin")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300));
    }

    @Test
    void debeConvertirLosRolesDelRealmEnAutoridadesConPrefijoRole() {
        Jwt token = jwt().claim("realm_access", Map.of("roles", List.of("admin", "default-roles-biblioteca"))).build();

        StepVerifier.create(converter.convert(token))
                .assertNext(autenticacion -> {
                    // Spring Security 7 agrega además FACTOR_BEARER (factor de autenticación usado).
                    assertThat(autenticacion.getAuthorities())
                            .extracting(GrantedAuthority::getAuthority)
                            .contains("ROLE_admin", "ROLE_default-roles-biblioteca")
                            .noneMatch(autoridad -> autoridad.startsWith("SCOPE_"));
                    assertThat(autenticacion.getName()).isEqualTo("admin");
                    assertThat(autenticacion.isAuthenticated()).isTrue();
                })
                .verifyComplete();
    }

    @Test
    void debeRetornarSinAutoridadesCuandoNoHayRealmAccess() {
        Jwt token = jwt().build();

        assertThat(KeycloakRolesConverter.roles(token)).isEmpty();
    }

    @Test
    void debeRetornarSinAutoridadesCuandoRealmAccessNoTraeRoles() {
        Jwt token = jwt().claim("realm_access", Map.of("otro", "valor")).build();

        assertThat(KeycloakRolesConverter.roles(token)).isEmpty();
    }
}
