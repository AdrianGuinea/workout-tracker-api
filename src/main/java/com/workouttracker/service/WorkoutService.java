package com.workouttracker.service;

import com.workouttracker.dto.AdminWorkoutResponse;
import com.workouttracker.dto.WorkoutFilter;
import com.workouttracker.dto.WorkoutRequest;
import com.workouttracker.dto.WorkoutResponse;
import com.workouttracker.exception.ResourceNotFoundException;
import com.workouttracker.model.User;
import com.workouttracker.model.Workout;
import com.workouttracker.repository.UserRepository;
import com.workouttracker.repository.WorkoutRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.workouttracker.repository.WorkoutSpecifications.matching;

/**
 * All user-facing operations take the caller's id and only ever touch that user's records.
 * A record owned by someone else is reported as 404, so its existence is never revealed.
 */
@Service
@Transactional
public class WorkoutService {

    private static final Logger log = LoggerFactory.getLogger(WorkoutService.class);
    private static final String RESOURCE = "Workout";

    private final WorkoutRepository workoutRepository;
    private final UserRepository userRepository;

    public WorkoutService(WorkoutRepository workoutRepository, UserRepository userRepository) {
        this.workoutRepository = workoutRepository;
        this.userRepository = userRepository;
    }

    public WorkoutResponse create(Long userId, WorkoutRequest request) {
        // A token can outlive its user (account deleted); reject it instead of failing on the foreign key.
        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new InsufficientAuthenticationException("User account no longer exists"));
        Workout workout = new Workout(owner);
        apply(workout, request);
        Workout saved = workoutRepository.save(workout);
        log.info("User {} created workout {}", userId, saved.getId());
        return WorkoutResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public WorkoutResponse get(Long userId, Long id) {
        return WorkoutResponse.from(findOwned(userId, id));
    }

    @Transactional(readOnly = true)
    public Page<WorkoutResponse> list(Long userId, WorkoutFilter filter, Pageable pageable) {
        return workoutRepository.findAll(matching(userId, filter), pageable).map(WorkoutResponse::from);
    }

    public WorkoutResponse update(Long userId, Long id, WorkoutRequest request) {
        Workout workout = findOwned(userId, id);
        apply(workout, request);
        // Flush now so @UpdateTimestamp is applied before the response is built.
        return WorkoutResponse.from(workoutRepository.saveAndFlush(workout));
    }

    public void delete(Long userId, Long id) {
        workoutRepository.delete(findOwned(userId, id));
        log.info("User {} deleted workout {}", userId, id);
    }

    // --- Admin operations (authorization is enforced in AdminWorkoutController) ---

    @Transactional(readOnly = true)
    public Page<AdminWorkoutResponse> listAll(WorkoutFilter filter, Pageable pageable) {
        return workoutRepository.findAll(matching(null, filter), pageable).map(AdminWorkoutResponse::from);
    }

    public void deleteAny(Long id) {
        Workout workout = workoutRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
        workoutRepository.delete(workout);
        log.info("Admin deleted workout {}", id);
    }

    private Workout findOwned(Long userId, Long id) {
        return workoutRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    private static void apply(Workout workout, WorkoutRequest request) {
        workout.setName(request.name().trim());
        workout.setType(request.type());
        workout.setDurationMinutes(request.durationMinutes());
        workout.setCaloriesBurned(request.caloriesBurned());
        workout.setWorkoutDate(request.workoutDate());
        workout.setNotes(request.notes());
    }
}
