package com.example.oauthlab.api;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    private final JwtGrantedAuthoritiesConverter scopeConverter = new JwtGrantedAuthoritiesConverter();

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        JwtAuthenticationConverter tokenConverter = new JwtAuthenticationConverter();
        tokenConverter.setPrincipalClaimName("preferred_username");
        tokenConverter.setJwtGrantedAuthoritiesConverter(this::readAuthorities);

        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, "/api/public").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(tokenConverter)))
                .build();
    }

    private Collection<GrantedAuthority> readAuthorities(Jwt token) {
        Collection<GrantedAuthority> authorities = new LinkedHashSet<>(scopeConverter.convert(token));

        Map<String, List<String>> realmAccess = token.getClaim("realm_access");
        if (realmAccess == null) {
            return authorities;
        }
        List<String> realmRoles = realmAccess.get("roles");
        if (realmRoles == null) {
            return authorities;
        }

        for (String roleName : realmRoles) {
            if (roleName != null && !roleName.isBlank()) {
                String authorityName = "ROLE_" + roleName.toUpperCase(Locale.ROOT);
                authorities.add(new SimpleGrantedAuthority(authorityName));
            }
        }
        return authorities;
    }
}
