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

    // also loads the user (for the admin list)
    @Override
    @EntityGraph(attributePaths = "user")
    Page<Workout> findAll(Specification<Workout> spec, Pageable pageable);

    // only finds it if it belongs to that user
    Optional<Workout> findByIdAndUserId(Long id, Long userId);
}
