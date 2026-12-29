package com.example.resourceserver;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ApiSecurityTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @Test
    void publicEndpointDoesNotRequireAuthentication() throws Exception {
        mvc.perform(get("/api/public")).andExpect(status().isOk());
    }

    @Test
    void protectedEndpointRejectsMissingOrInvalidTokens() throws Exception {
        mvc.perform(get("/api/hello")).andExpect(status().isUnauthorized());
        when(jwtDecoder.decode(anyString())).thenThrow(new BadJwtException("Invalid token"));
        mvc.perform(get("/api/hello").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointReturnsAuthenticatedSubject() throws Exception {
        mvc.perform(get("/api/hello").with(jwt().jwt(token -> token.subject("learner-id"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("learner-id"));
    }

    @Test
    void tokenInfoRequiresAuthenticationAndReturnsSelectedClaims() throws Exception {
        mvc.perform(get("/api/token-info")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/token-info").with(jwt().jwt(token -> token
                        .subject("learner-id")
                        .audience(java.util.List.of("example-api"))
                        .claim("scope", "openid profile"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("learner-id"))
                .andExpect(jsonPath("$.audience[0]").value("example-api"))
                .andExpect(jsonPath("$.scope").value("openid profile"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }
}
