package com.workouttracker.dto;

import com.workouttracker.model.WorkoutType;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

/** Used for both create (POST) and full update (PUT). */
public record WorkoutRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        String name,

        @NotNull(message = "Type is required")
        WorkoutType type,

        @NotNull(message = "Duration is required")
        @Min(value = 1, message = "Duration must be at least 1 minute")
        @Max(value = 600, message = "Duration must be at most 600 minutes")
        Integer durationMinutes,

        @NotNull(message = "Calories burned is required")
        @Min(value = 0, message = "Calories burned cannot be negative")
        @Max(value = 10000, message = "Calories burned must be at most 10000")
        Integer caloriesBurned,

        @NotNull(message = "Workout date is required")
        @PastOrPresent(message = "Workout date cannot be in the future")
        LocalDate workoutDate,

        @Size(max = 500, message = "Notes must be at most 500 characters")
        String notes
) {
}
