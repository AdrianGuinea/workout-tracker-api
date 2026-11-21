CREATE TABLE users (
    id         BIGSERIAL    PRIMARY KEY,
    username   VARCHAR(50)  NOT NULL UNIQUE,
    email      VARCHAR(100) NOT NULL UNIQUE,
    password   VARCHAR(255) NOT NULL,
    role       VARCHAR(20)  NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE workouts (
    id               BIGSERIAL    PRIMARY KEY,
    name             VARCHAR(100) NOT NULL,
    type             VARCHAR(20)  NOT NULL
        CHECK (type IN ('CARDIO', 'STRENGTH', 'HIIT', 'YOGA', 'CYCLING', 'SWIMMING', 'OTHER')),
    duration_minutes INTEGER      NOT NULL CHECK (duration_minutes BETWEEN 1 AND 600),
    calories_burned  INTEGER      NOT NULL CHECK (calories_burned BETWEEN 0 AND 10000),
    workout_date     DATE         NOT NULL,
    notes            VARCHAR(500),
    user_id          BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL
);

-- Every list query filters by owner and sorts by date.
CREATE INDEX idx_workouts_user_date ON workouts (user_id, workout_date DESC);
