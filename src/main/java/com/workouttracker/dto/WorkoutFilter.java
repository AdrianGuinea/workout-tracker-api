package com.workouttracker.dto;

import com.workouttracker.model.WorkoutType;
import jakarta.validation.constraints.AssertTrue;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

// filters for GET /api/workouts
public record WorkoutFilter(
        WorkoutType type,
        String name,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
) {

    @AssertTrue(message = "'from' must be on or before 'to'")
    public boolean isDateRangeValid() {
        return from == null || to == null || !from.isAfter(to);
    }
}
