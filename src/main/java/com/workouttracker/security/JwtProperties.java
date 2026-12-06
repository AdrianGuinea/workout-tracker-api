package com.workouttracker.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        // HS256 needs at least 32 bytes
        @NotBlank @Size(min = 32, message = "must be at least 32 characters (set JWT_SECRET)") String secret,
        @Positive long expirationMs
) {
}
