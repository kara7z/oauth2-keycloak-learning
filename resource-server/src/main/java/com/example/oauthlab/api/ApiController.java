package com.example.oauthlab.api;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class ApiController {

    @GetMapping("/public")
    Map<String, String> publicInfo() {
        return Map.of("message", "This endpoint is public.");
    }

    @GetMapping("/me")
    Profile profile(JwtAuthenticationToken authentication) {
        Jwt token = authentication.getToken();
        String username = authentication.getName();
        String subject = token.getSubject();
        String issuer = token.getClaimAsString("iss");
        Instant expiration = token.getExpiresAt();

        List<String> permissions = new ArrayList<>();
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            permissions.add(authority.getAuthority());
        }
        permissions.sort(String::compareTo);
        return new Profile(username, subject, issuer, expiration, permissions);
    }

    @GetMapping("/admin/stats")
    Map<String, Object> stats() {
        return Map.of("message", "Admin access granted.", "sampleUserCount", 42);
    }

    record Profile(String username, String subject, String issuer, Instant expiresAt, List<String> authorities) {
    }
}
