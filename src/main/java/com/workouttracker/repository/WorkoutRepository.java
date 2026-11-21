package com.workouttracker.repository;

import com.workouttracker.model.Workout;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface WorkoutRepository extends JpaRepository<Workout, Long>, JpaSpecificationExecutor<Workout> {

    /** Ownership-aware lookup: another user's record is indistinguishable from a missing one. */
    Optional<Workout> findByIdAndUserId(Long id, Long userId);
}
