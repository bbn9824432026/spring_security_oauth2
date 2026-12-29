package com.example.oauth2client;

import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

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

    @GetMapping("/call-api")
    Map<String, String> callApi(@RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client) {
        RestClient.RequestHeadersSpec<?> request = restClient.get()
                .uri("http://localhost:8081/api/hello");
        request.headers(headers -> headers.setBearerAuth(client.getAccessToken().getTokenValue()));
        return request.retrieve()
                .body(new ParameterizedTypeReference<Map<String, String>>() {});
    }
}
