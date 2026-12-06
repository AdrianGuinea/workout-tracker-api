# Workout Tracker API

REST API (backend only) to log workouts. Made with Java 21, Spring Boot 3.5, PostgreSQL and JWT login.
Each user can only see and change their own workouts.

## Topic

I go to the gym and log my sets on my phone, so I used this uni project to learn how apps like that work on the inside.
The main resource is `Workout`. Every workout belongs to the user who created it.

## Data model

One user has many workouts (`@OneToMany` / `@ManyToOne`).

**users**

| Column     | Type         | Notes                  |
|------------|--------------|------------------------|
| id         | BIGINT       | primary key            |
| username   | VARCHAR(50)  | unique, not null       |
| email      | VARCHAR(100) | unique, not null       |
| password   | VARCHAR(255) | BCrypt hash            |
| role       | VARCHAR(20)  | USER (default) or ADMIN |
| created_at | TIMESTAMP    | set automatically      |

**workouts**

| Column           | Type         | Notes                                   |
|------------------|--------------|-----------------------------------------|
| id               | BIGINT       | primary key                             |
| name             | VARCHAR(100) | not blank                               |
| type             | VARCHAR(20)  | CARDIO, STRENGTH, HIIT, YOGA, CYCLING, SWIMMING, OTHER |
| duration_minutes | INTEGER      | 1 to 600                                |
| calories_burned  | INTEGER      | 0 to 10000                              |
| workout_date     | DATE         | can't be in the future                  |
| notes            | VARCHAR(500) | optional                                |
| user_id          | BIGINT       | foreign key to users                    |
| created_at, updated_at | TIMESTAMP | set automatically                  |

The tables are created with Flyway (`src/main/resources/db/migration`).

## Prerequisites

- JDK 21
- Docker (for PostgreSQL), or PostgreSQL 14+ installed locally
- Maven is not needed, the project has `./mvnw`
- Postman

## Environment variables

Copy the example file and fill it in. `.env` is in `.gitignore`, so no passwords go to GitHub.

```bash
cp .env.example .env
```

| Variable          | What it is |
|-------------------|------------|
| DB_URL            | default `jdbc:postgresql://localhost:5432/workoutdb` |
| DB_USER           | database user |
| DB_PASSWORD       | database password |
| JWT_SECRET        | key to sign tokens, at least 32 characters |
| JWT_EXPIRATION_MS | token lifetime, default 3600000 (1 hour) |
| ADMIN_USERNAME, ADMIN_EMAIL, ADMIN_PASSWORD | optional, creates an admin user at startup |

## Database setup

With Docker:

```bash
docker compose up -d postgres
```

Without Docker, create the database by hand:

```sql
CREATE USER workout WITH PASSWORD 'change-me';
CREATE DATABASE workoutdb OWNER workout;
```

## Run

```bash
./mvnw spring-boot:run
```

The API runs on http://localhost:8080. Swagger UI is on http://localhost:8080/swagger-ui.html.

Tests (need Docker): `./mvnw test`

## Endpoints

All `/api/workouts` and `/api/admin` requests need the header `Authorization: Bearer <token>`.

| Method | Endpoint                 | Description                 | Success |
|--------|--------------------------|-----------------------------|---------|
| POST   | /api/auth/register       | register                    | 201 |
| POST   | /api/auth/login          | login, returns the JWT      | 200 |
| POST   | /api/workouts            | create a workout            | 201 |
| GET    | /api/workouts            | list my workouts            | 200 |
| GET    | /api/workouts/{id}       | get one workout             | 200 |
| PUT    | /api/workouts/{id}       | update a workout            | 200 |
| DELETE | /api/workouts/{id}       | delete a workout            | 204 |
| GET    | /api/admin/workouts      | admin: list all workouts    | 200 |
| DELETE | /api/admin/workouts/{id} | admin: delete any workout   | 204 |

Workout body:

```json
{
  "name": "Morning run",
  "type": "CARDIO",
  "durationMinutes": 30,
  "caloriesBurned": 320,
  "workoutDate": "2026-11-01",
  "notes": "Easy pace"
}
```

The list has pagination and filters, all optional:

```
GET /api/workouts?type=CARDIO&name=run&from=2026-01-01&to=2026-12-31&page=0&size=10&sort=workoutDate,desc
```

Errors always have the same format:

```json
{
  "timestamp": "2026-10-19T17:00:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "Workout with id 5 not found",
  "path": "/api/workouts/5"
}
```

If you try to open another user's workout you get 404, the same as if it didn't exist.

## Postman

1. Start the database and the app.
2. In Postman, click Import and select the two files in `postman/`.
3. Choose the "Workout Tracker - Local" environment.
4. Run the collection in order. The login request saves the token, and the next requests use it.

The collection tests register, login, the CRUD, pagination, filters and the errors (401, 400, 404, 409 and 403 for the admin endpoint).
