package com.workouttracker.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.workouttracker.model.Workout;

/** Admin view of a workout: the regular fields (flattened into the same JSON object) plus its owner. */
public record AdminWorkoutResponse(
        Long ownerId,
        String ownerUsername,
        @JsonUnwrapped WorkoutResponse workout
) {

    public static AdminWorkoutResponse from(Workout workout) {
        return new AdminWorkoutResponse(
                workout.getUser().getId(),
                workout.getUser().getUsername(),
                WorkoutResponse.from(workout));
    }
}
