package com.workouttracker.controller;

import com.workouttracker.dto.WorkoutFilter;
import com.workouttracker.dto.WorkoutResponse;
import com.workouttracker.service.WorkoutService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** ADMIN only: view every user's workouts and delete any record. */
@RestController
@RequestMapping("/api/admin/workouts")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
public class AdminWorkoutController {

    private final WorkoutService workoutService;

    public AdminWorkoutController(WorkoutService workoutService) {
        this.workoutService = workoutService;
    }

    @GetMapping
    public Page<WorkoutResponse> listAll(WorkoutFilter filter,
                                         @PageableDefault(sort = "workoutDate", direction = Sort.Direction.DESC)
                                         Pageable pageable) {
        return workoutService.listAll(filter, pageable);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        workoutService.deleteAny(id);
        return ResponseEntity.noContent().build();
    }
}
