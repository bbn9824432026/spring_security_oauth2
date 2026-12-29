package com.example.resourceserver;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApiController {

    @GetMapping("/api/public")
    Map<String, String> publicMessage() {
        return Map.of("message", "This endpoint is public.");
    }

    @GetMapping("/api/hello")
    Map<String, String> hello(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("message", "Your access token was accepted.", "subject", jwt.getSubject());
    }

    @GetMapping("/api/profile")
    Map<String, String> profile() {
        return Map.of("message", "Your access token has the profile scope.");
    }

    @GetMapping("/api/admin")
    Map<String, String> admin() {
        return Map.of("message", "Your access token has the api-admin realm role.");
    }

    @GetMapping("/api/token-info")
    Map<String, Object> tokenInfo(@AuthenticationPrincipal Jwt jwt) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("issuer", jwt.getIssuer());
        info.put("subject", jwt.getSubject());
        info.put("audience", jwt.getAudience());
        info.put("expiresAt", jwt.getExpiresAt());
        info.put("scope", jwt.getClaimAsString("scope"));
        return info;
    }
}
