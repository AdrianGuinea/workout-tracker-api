package com.workouttracker.repository;

import com.workouttracker.dto.WorkoutFilter;
import com.workouttracker.model.Workout;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class WorkoutSpecifications {

    private WorkoutSpecifications() {
    }

    /**
     * Builds the list query from optional filters.
     *
     * @param ownerId restricts results to one user; {@code null} means all users (admin only)
     */
    public static Specification<Workout> matching(Long ownerId, WorkoutFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (ownerId != null) {
                predicates.add(cb.equal(root.get("user").get("id"), ownerId));
            }
            if (filter.type() != null) {
                predicates.add(cb.equal(root.get("type"), filter.type()));
            }
            if (filter.name() != null && !filter.name().isBlank()) {
                String pattern = "%" + escapeLike(filter.name().trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.like(cb.lower(root.get("name")), pattern, '\\'));
            }
            if (filter.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("workoutDate"), filter.from()));
            }
            if (filter.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("workoutDate"), filter.to()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    // Treat user input literally: "%" and "_" must not act as wildcards.
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
