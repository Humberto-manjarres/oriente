package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;

/**
 * Seguridad de los endpoints: OAuth2 Resource Server con JWT emitidos por Keycloak
 * (spring.security.oauth2.resourceserver.jwt.issuer-uri en application.yml).
 * <ul>
 *     <li>GET de escritor y libro: rol lector o admin.</li>
 *     <li>POST de escritor y libro: rol admin.</li>
 *     <li>Cualquier otra ruta o método: denegado.</li>
 * </ul>
 * API sin estado: sin sesión, sin CSRF, sin login por formulario ni Basic.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    static final String ROL_LECTOR = "lector";
    static final String ROL_ADMIN = "admin";

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
                                                         KeycloakRolesConverter rolesConverter,
                                                         SecurityErrorHandler errorHandler) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.GET, "/escritor/*", "/libro/*").hasAnyRole(ROL_LECTOR, ROL_ADMIN)
                        .pathMatchers(HttpMethod.POST, "/escritor", "/libro").hasRole(ROL_ADMIN)
                        .anyExchange().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(rolesConverter))
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .build();
    }
}
