package com.workouttracker.dto;

import com.workouttracker.model.Workout;
import com.workouttracker.model.WorkoutType;

import java.time.Instant;
import java.time.LocalDate;

public record WorkoutResponse(
        Long id,
        String name,
        WorkoutType type,
        Integer durationMinutes,
        Integer caloriesBurned,
        LocalDate workoutDate,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {

    public static WorkoutResponse from(Workout workout) {
        return new WorkoutResponse(
                workout.getId(),
                workout.getName(),
                workout.getType(),
                workout.getDurationMinutes(),
                workout.getCaloriesBurned(),
                workout.getWorkoutDate(),
                workout.getNotes(),
                workout.getCreatedAt(),
                workout.getUpdatedAt());
    }
}
