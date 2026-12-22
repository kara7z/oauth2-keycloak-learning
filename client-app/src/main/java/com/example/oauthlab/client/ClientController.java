package com.example.oauthlab.client;

import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@RestController
class ClientController {

    private static final Set<String> API_PATHS = Set.of("/public", "/me", "/admin/stats");

    private final RestClient apiClient;

    ClientController(RestClient.Builder restClientBuilder, @Value("${lab.api-url}") String apiUrl) {
        this.apiClient = restClientBuilder.baseUrl(apiUrl).build();
    }

    @GetMapping(value = "/", produces = MediaType.TEXT_PLAIN_VALUE)
    ResponseEntity<String> home(@AuthenticationPrincipal OidcUser user,
                                @RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client) {
        OAuth2AccessToken accessToken = client.getAccessToken();
        String scopes = String.join(", ", accessToken.getScopes());
        String page = """
                Signed in as: %s
                Access token expires: %s
                Scopes: %s

                Access token (local lab only):
                %s

                Try /call/api/me and /call/api/admin/stats
                Sign out: /logout
                """.formatted(user.getPreferredUsername(), accessToken.getExpiresAt(),
                scopes, accessToken.getTokenValue());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(page);
    }

    @GetMapping("/call/api/{*path}")
    ResponseEntity<String> callApi(
            @PathVariable String path,
            @RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client) {
        if (!API_PATHS.contains(path)) {
            return ResponseEntity.notFound().build();
        }

        String apiPath = "/api" + path;
        String bearerToken = "Bearer " + client.getAccessToken().getTokenValue();

        try {
            ResponseEntity<String> response = apiClient.get()
                    .uri(apiPath)
                    .header(HttpHeaders.AUTHORIZATION, bearerToken)
                    .retrieve()
                    .toEntity(String.class);
            return ResponseEntity.status(response.getStatusCode())
                    .contentType(MediaType.APPLICATION_JSON)
                    .cacheControl(CacheControl.noStore())
                    .body(response.getBody());
        } catch (RestClientResponseException error) {
            return ResponseEntity.status(error.getStatusCode())
                    .contentType(MediaType.TEXT_PLAIN)
                    .cacheControl(CacheControl.noStore())
                    .body("API returned HTTP " + error.getStatusCode().value());
        } catch (ResourceAccessException error) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body("Could not reach the resource server.");
        }
    }
}
