package com.biblioteca.oriente.infraestructure.entry_points.reactive_web.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Convierte el JWT de Keycloak en la autenticación de Spring Security.
 * Keycloak envía los roles del realm en {"realm_access": {"roles": [...]}}; cada rol se convierte en
 * la autoridad ROLE_<rol> (p. ej. "admin" → ROLE_admin) para usarlo con hasRole("admin").
 * El nombre del usuario autenticado se toma de preferred_username.
 */
@Component
public class KeycloakRolesConverter implements Converter<Jwt, Mono<AbstractAuthenticationToken>> {

    static final String CLAIM_REALM_ACCESS = "realm_access";
    static final String CLAIM_ROLES = "roles";
    static final String CLAIM_USUARIO = "preferred_username";

    private final ReactiveJwtAuthenticationConverterAdapter delegado;

    public KeycloakRolesConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(KeycloakRolesConverter::roles);
        converter.setPrincipalClaimName(CLAIM_USUARIO);
        this.delegado = new ReactiveJwtAuthenticationConverterAdapter(converter);
    }

    @Override
    public Mono<AbstractAuthenticationToken> convert(Jwt jwt) {
        return delegado.convert(jwt);
    }

    static Collection<GrantedAuthority> roles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap(CLAIM_REALM_ACCESS);
        if (realmAccess == null || !(realmAccess.get(CLAIM_ROLES) instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(rol -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + rol))
                .toList();
    }
}
