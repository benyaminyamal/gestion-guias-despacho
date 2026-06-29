package com.transportes.guias.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class SecurityConfig {

    @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri:}")
    private String issuerUri;

    @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri:}")
    private String jwkSetUri;

    @Value("${spring.security.oauth2.resourceserver.jwt.audiences:}")
    private String audience;

    @Value("${app.roles.descargas}")
    private String rolDescargas;

    @Value("${app.roles.gestor}")
    private String rolGestor;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Endpoints publicos (salud para EC2/Docker y consola H2 de desarrollo)
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                .requestMatchers("/h2-console/**").permitAll()

                // Descargar guias: SOLO el rol de descargas.
                .requestMatchers(HttpMethod.GET, "/api/guias/*/descargar")
                    .hasAuthority(rolDescargas)

                // Resto de endpoints: SOLO el rol gestor.
                .requestMatchers(HttpMethod.POST, "/api/guias").hasAuthority(rolGestor)
                .requestMatchers(HttpMethod.POST, "/api/guias/*/subir").hasAuthority(rolGestor)
                .requestMatchers(HttpMethod.PUT, "/api/guias/*").hasAuthority(rolGestor)
                .requestMatchers(HttpMethod.DELETE, "/api/guias/*").hasAuthority(rolGestor)
                .requestMatchers(HttpMethod.GET, "/api/guias").hasAuthority(rolGestor)

                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(new JwtRoleConverter()))
            )
            // Permite que la consola H2 se renderice dentro de un frame.
            .headers(headers -> headers.frameOptions(frame -> frame.disable()));

        return http.build();
    }

    /**
     * Construye el JwtDecoder validando firma, emisor (issuer) y audiencia.
     * Se prioriza jwk-set-uri (no requiere red al iniciar); si solo hay issuer-uri
     * se resuelve la metadata OIDC desde el emisor.
     */
    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder;
        if (StringUtils.hasText(jwkSetUri)) {
            decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        } else if (StringUtils.hasText(issuerUri)) {
            decoder = (NimbusJwtDecoder) JwtDecoders.fromIssuerLocation(issuerUri);
        } else {
            throw new IllegalStateException(
                "Debe configurar AZURE_B2C_JWK_SET_URI o AZURE_B2C_ISSUER_URI para validar los tokens.");
        }

        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        if (StringUtils.hasText(issuerUri)) {
            validators.add(JwtValidators.createDefaultWithIssuer(issuerUri));
        } else {
            validators.add(JwtValidators.createDefault());
        }
        if (StringUtils.hasText(audience)) {
            validators.add(audienceValidator(audience));
        }
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }

    private OAuth2TokenValidator<Jwt> audienceValidator(String expectedAudience) {
        return jwt -> {
            if (jwt.getAudience() != null && jwt.getAudience().contains(expectedAudience)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "La audiencia del token no es valida", null));
        };
    }
}
