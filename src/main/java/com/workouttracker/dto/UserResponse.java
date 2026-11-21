package com.workouttracker.dto;

import com.workouttracker.model.Role;
import com.workouttracker.model.User;

import java.time.Instant;

public record UserResponse(Long id, String username, String email, Role role, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }
}
