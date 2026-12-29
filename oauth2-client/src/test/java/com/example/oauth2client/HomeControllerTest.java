package com.example.oauth2client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class HomeControllerTest {

    @Test
    void forwardsAccessTokenAndReturnsApiResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://localhost:8081/api/hello"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer user-access-token"))
                .andRespond(withSuccess("{\"message\":\"accepted\",\"subject\":\"user-id\"}", MediaType.APPLICATION_JSON));
        ClientRegistration registration = ClientRegistration.withRegistrationId("keycloak")
                .clientId("spring-client")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/callback")
                .authorizationUri("http://localhost/authorize")
                .tokenUri("http://localhost/token")
                .build();
        Instant now = Instant.now();
        OAuth2AccessToken token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER,
                "user-access-token", now, now.plusSeconds(60));
        OAuth2AuthorizedClient client = new OAuth2AuthorizedClient(registration, "user-id", token);

        assertThat(new HomeController(builder).callApi(client)).containsEntry("subject", "user-id");
        server.verify();
    }

    @Test
    void tokenInfoReturnsSelectedClaimsWithoutExposingTokens() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://localhost:8081/api/token-info"))
                .andExpect(header("Authorization", "Bearer user-access-token"))
                .andRespond(withSuccess("{\"subject\":\"user-id\",\"audience\":[\"api\"]}", MediaType.APPLICATION_JSON));
        ClientRegistration registration = ClientRegistration.withRegistrationId("keycloak")
                .clientId("spring-client")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/callback")
                .authorizationUri("http://localhost/authorize")
                .tokenUri("http://localhost/token")
                .build();
        Instant now = Instant.now();
        OAuth2AccessToken accessToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER,
                "user-access-token", now, now.plusSeconds(60));
        OAuth2AuthorizedClient client = new OAuth2AuthorizedClient(registration, "user-id", accessToken);
        OidcIdToken idToken = new OidcIdToken("id-token", now, now.plusSeconds(60),
                Map.of("sub", "user-id", "iss", "http://localhost:8180/realms/learning",
                        "aud", List.of("spring-client")));
        DefaultOidcUser user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_USER")), idToken);

        Map<String, Object> result = new HomeController(builder).tokenInfo(user, client);
        Map<?, ?> idInfo = (Map<?, ?>) result.get("idToken");
        Map<?, ?> accessInfo = (Map<?, ?>) result.get("accessToken");
        assertThat(idInfo.get("subject")).isEqualTo("user-id");
        assertThat(idInfo.get("audience")).isEqualTo(List.of("spring-client"));
        assertThat(accessInfo.get("subject")).isEqualTo("user-id");
        assertThat(accessInfo.get("audience")).isEqualTo(List.of("api"));
        assertThat(result.toString()).doesNotContain("user-access-token", "id-token");
        server.verify();
    }

    @Test
    void preservesForbiddenStatusFromResourceServer() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://localhost:8081/api/admin"))
                .andExpect(header("Authorization", "Bearer user-access-token"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));
        ClientRegistration registration = ClientRegistration.withRegistrationId("keycloak")
                .clientId("spring-client")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/callback")
                .authorizationUri("http://localhost/authorize")
                .tokenUri("http://localhost/token")
                .build();
        Instant now = Instant.now();
        OAuth2AccessToken token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER,
                "user-access-token", now, now.plusSeconds(60));
        OAuth2AuthorizedClient client = new OAuth2AuthorizedClient(registration, "user-id", token);

        assertThatThrownBy(() -> new HomeController(builder).callAdminApi(client))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.FORBIDDEN));
        server.verify();
    }
}
