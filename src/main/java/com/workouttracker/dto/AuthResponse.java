package com.workouttracker.dto;

/** {@code expiresIn} is in seconds. */
public record AuthResponse(String token, String type, long expiresIn) {
}
