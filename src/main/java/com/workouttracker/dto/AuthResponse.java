package com.workouttracker.dto;

public record AuthResponse(String token, String type, long expiresIn) {
}
