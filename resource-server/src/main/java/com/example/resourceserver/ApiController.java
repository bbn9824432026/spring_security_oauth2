package com.example.resourceserver;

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
}
