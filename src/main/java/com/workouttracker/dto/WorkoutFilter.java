package com.workouttracker.dto;

import com.workouttracker.model.WorkoutType;
import jakarta.validation.constraints.AssertTrue;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * Optional query parameters for listing workouts, e.g.
 * {@code ?type=CARDIO&name=run&from=2026-01-01&to=2026-12-31}.
 */
public record WorkoutFilter(
        WorkoutType type,
        String name,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
) {

    /** Reported as the "dateRangeValid" field error when it fails. */
    @AssertTrue(message = "'from' must be on or before 'to'")
    public boolean isDateRangeValid() {
        return from == null || to == null || !from.isAfter(to);
    }
}
