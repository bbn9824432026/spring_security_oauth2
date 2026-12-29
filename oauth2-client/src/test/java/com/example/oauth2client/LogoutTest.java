package com.example.oauth2client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class LogoutTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ClientRegistrationRepository registrations;

    private ClientRegistration registration;

    @BeforeEach
    void setUp() {
        registration = ClientRegistration.withRegistrationId("keycloak")
                .clientId("spring-client")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost:8080/login/oauth2/code/keycloak")
                .authorizationUri("http://localhost:8180/authorize")
                .tokenUri("http://localhost:8180/token")
                .jwkSetUri("http://localhost:8180/certs")
                .scope("openid")
                .providerConfigurationMetadata(Map.of("end_session_endpoint", "http://localhost:8180/logout"))
                .build();
        when(registrations.findByRegistrationId("keycloak")).thenReturn(registration);
    }

    @Test
    void logoutRequiresCsrfAndRedirectsToKeycloak() throws Exception {
        mvc.perform(get("/logout").with(oidcLogin().clientRegistration(registration)))
                .andExpect(status().isOk());
        mvc.perform(post("/logout").with(oidcLogin().clientRegistration(registration)))
                .andExpect(status().isForbidden());
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/logout").session(session).with(oidcLogin().clientRegistration(registration)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost:8180/logout?id_token_hint=id-token"
                        + "&post_logout_redirect_uri=http://localhost/signed-out"));
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void signedOutPageIsPublicAndHomeStillRequiresLogin() throws Exception {
        mvc.perform(get("/signed-out")).andExpect(status().isOk());
        mvc.perform(get("/")).andExpect(status().is3xxRedirection());
    }
}
