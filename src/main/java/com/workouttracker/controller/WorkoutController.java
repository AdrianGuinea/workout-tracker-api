package com.workouttracker.controller;

import com.workouttracker.dto.WorkoutFilter;
import com.workouttracker.dto.WorkoutRequest;
import com.workouttracker.dto.WorkoutResponse;
import com.workouttracker.service.WorkoutService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/workouts")
@SecurityRequirement(name = "bearerAuth")
public class WorkoutController {

    private final WorkoutService workoutService;

    public WorkoutController(WorkoutService workoutService) {
        this.workoutService = workoutService;
    }

    @PostMapping
    public ResponseEntity<WorkoutResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody WorkoutRequest request) {
        WorkoutResponse created = workoutService.create(userId(jwt), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    /** Supports ?page=&size=&sort=field,dir plus the filters in {@link WorkoutFilter}. */
    @GetMapping
    public Page<WorkoutResponse> list(@AuthenticationPrincipal Jwt jwt,
                                      @ParameterObject @Valid WorkoutFilter filter,
                                      @PageableDefault(sort = "workoutDate", direction = Sort.Direction.DESC)
                                      @ParameterObject Pageable pageable) {
        return workoutService.list(userId(jwt), filter, pageable);
    }

    @GetMapping("/{id}")
    public WorkoutResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return workoutService.get(userId(jwt), id);
    }

    @PutMapping("/{id}")
    public WorkoutResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                  @Valid @RequestBody WorkoutRequest request) {
        return workoutService.update(userId(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        workoutService.delete(userId(jwt), id);
        return ResponseEntity.noContent().build();
    }

    /** The token subject is the user id (see JwtService). */
    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
