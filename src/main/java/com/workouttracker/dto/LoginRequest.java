package com.workouttracker.dto;

import jakarta.validation.constraints.NotBlank;

/** {@code username} accepts either the username or the email address. */
public record LoginRequest(
        @NotBlank(message = "Username or email is required") String username,
        @NotBlank(message = "Password is required") String password
) {
}
