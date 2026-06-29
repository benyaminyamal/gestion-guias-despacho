package com.transportes.guias.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Convierte los claims del JWT emitido por Azure AD B2C / Entra ID en authorities de Spring Security.
 *
 * Azure puede entregar los permisos en distintos claims:
 *  - "roles": App Roles asignados a la aplicacion o al usuario (array).
 *  - "scp":   Scopes delegados, separados por espacio (string).
 *  - "extension_Roles" / "groups": en algunos user flows de B2C.
 *
 * Se recogen todos y se exponen tal cual como authorities, de modo que en la
 * configuracion de seguridad se usa hasAuthority("Guias.Descargar"), etc.
 */
public class JwtRoleConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    @SuppressWarnings("unchecked")
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Collection<GrantedAuthority> authorities = new ArrayList<>();

        Object roles = jwt.getClaim("roles");
        if (roles instanceof Collection) {
            for (Object rol : (Collection<Object>) roles) {
                authorities.add(new SimpleGrantedAuthority(String.valueOf(rol)));
            }
        }

        Object scp = jwt.getClaim("scp");
        if (scp instanceof String scopeString && !scopeString.isBlank()) {
            for (String scope : scopeString.split(" ")) {
                authorities.add(new SimpleGrantedAuthority(scope));
            }
        }

        Object extensionRoles = jwt.getClaim("extension_Roles");
        if (extensionRoles instanceof String rolesString && !rolesString.isBlank()) {
            for (String rol : rolesString.split("[ ,]")) {
                if (!rol.isBlank()) {
                    authorities.add(new SimpleGrantedAuthority(rol));
                }
            }
        }

        return new JwtAuthenticationToken(jwt, List.copyOf(authorities));
    }
}
