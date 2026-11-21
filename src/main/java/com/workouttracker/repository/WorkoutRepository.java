package com.workouttracker.repository;

import com.workouttracker.model.Workout;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface WorkoutRepository extends JpaRepository<Workout, Long>, JpaSpecificationExecutor<Workout> {

    /** Loads each owner in the same query, so the admin list does not run one extra query per row. */
    @Override
    @EntityGraph(attributePaths = "user")
    Page<Workout> findAll(Specification<Workout> spec, Pageable pageable);

    /** Ownership-aware lookup: another user's record is indistinguishable from a missing one. */
    Optional<Workout> findByIdAndUserId(Long id, Long userId);
}
