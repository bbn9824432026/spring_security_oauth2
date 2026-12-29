package com.example.oauth2client;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class HomeController {

    private final RestClient restClient;

    public HomeController(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    @GetMapping("/")
    Map<String, String> home(@AuthenticationPrincipal OidcUser user) {
        return Map.of("message", "You are signed in!", "subject", user.getSubject());
    }

    @GetMapping("/signed-out")
    Map<String, String> signedOut() {
        return Map.of("message", "You are signed out. Visit / to sign in again.");
    }

    @GetMapping("/call-api")
    Map<String, String> callApi(@RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client) {
        return getApiResponse("/api/hello", client);
    }

    @GetMapping("/call-api/profile")
    Map<String, String> callProfileApi(@RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client) {
        return getApiResponse("/api/profile", client);
    }

    @GetMapping("/call-api/admin")
    Map<String, String> callAdminApi(@RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client) {
        return getApiResponse("/api/admin", client);
    }

    private Map<String, String> getApiResponse(String path, OAuth2AuthorizedClient client) {
        RestClient.RequestHeadersSpec<?> request = restClient.get()
                .uri("http://localhost:8081" + path);
        request.headers(headers -> headers.setBearerAuth(client.getAccessToken().getTokenValue()));
        try {
            return request.retrieve().body(new ParameterizedTypeReference<Map<String, String>>() {});
        } catch (HttpClientErrorException exception) {
            throw new ResponseStatusException(exception.getStatusCode(), "Resource server rejected the request");
        }
    }

    @GetMapping("/token-info")
    Map<String, Object> tokenInfo(@AuthenticationPrincipal OidcUser user,
            @RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client) {
        OidcIdToken idToken = user.getIdToken();
        Map<String, Object> idInfo = new LinkedHashMap<>();
        idInfo.put("issuer", idToken.getIssuer());
        idInfo.put("subject", idToken.getSubject());
        idInfo.put("audience", idToken.getAudience());
        idInfo.put("expiresAt", idToken.getExpiresAt());

        RestClient.RequestHeadersSpec<?> request = restClient.get()
                .uri("http://localhost:8081/api/token-info");
        request.headers(headers -> headers.setBearerAuth(client.getAccessToken().getTokenValue()));
        Map<String, Object> accessInfo = request.retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("idToken", idInfo);
        result.put("accessToken", accessInfo);
        return result;
    }
}
