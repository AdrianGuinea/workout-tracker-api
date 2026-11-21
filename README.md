# Workout Tracker API

A backend-only CRUD REST API built with **Java 21 + Spring Boot 3.5**, backed by **PostgreSQL** and secured with **JWT** authentication.
Each registered user keeps a private log of their workouts: they can create, read, update, delete, page through and filter their own records, and nobody else can see them.

> Built for the *Java CRUD project* course assignment: a backend-only CRUD REST API with authentication.

---

## 1. Topic

**Domain:** Fitness · **Main resource:** `Workout`

I chose a workout tracker because it is something I would actually use: logging training sessions and looking back at them by type or date range. It also fits the assignment well:

- every record clearly **belongs to one user** (your training log is personal);
- it has a natural mix of field types: text (`name`, `notes`), numbers (`durationMinutes`, `caloriesBurned`), a date (`workoutDate`) and an enum (`type`);
- filtering is useful in practice (by workout type, name, or date range).

---

## 2. Tech stack

| Area           | Technology                                                    |
|----------------|---------------------------------------------------------------|
| Language       | Java 21 (also builds and runs on newer JDKs)                  |
| Framework      | Spring Boot 3.5 (Web, Data JPA, Validation, Security)         |
| Build tool     | Maven (wrapper included, no install needed)                   |
| Database       | PostgreSQL 17 (any 14+ works)                                 |
| Migrations     | Flyway (`ddl-auto=validate`, Hibernate never changes the schema) |
| Security       | Spring Security, stateless JWT (HS256), BCrypt password hashing |
| API docs       | Swagger UI / OpenAPI (springdoc)                              |
| Tests          | JUnit 5, MockMvc, Spring Security Test, Testcontainers        |
| API testing    | Postman collection + environment                              |
| Containers     | Docker Compose (PostgreSQL + the API), multi-stage Dockerfile |

---

## 3. Data model

```mermaid
erDiagram
    USERS ||--o{ WORKOUTS : owns
    USERS {
        BIGINT id PK
        VARCHAR(50) username "unique, not null"
        VARCHAR(100) email "unique, not null"
        VARCHAR(255) password "BCrypt hash"
        VARCHAR(20) role "USER | ADMIN, default USER"
        TIMESTAMPTZ created_at "set automatically"
    }
    WORKOUTS {
        BIGINT id PK
        VARCHAR(100) name "not null"
        VARCHAR(20) type "enum, not null"
        INTEGER duration_minutes "1..600"
        INTEGER calories_burned "0..10000"
        DATE workout_date "not in the future"
        VARCHAR(500) notes "optional"
        BIGINT user_id FK "not null"
        TIMESTAMPTZ created_at "set automatically"
        TIMESTAMPTZ updated_at "set automatically"
    }
```

### `users`

| Column       | Type         | Constraints                     |
|--------------|--------------|---------------------------------|
| `id`         | BIGINT       | Primary key, auto-generated     |
| `username`   | VARCHAR(50)  | Unique, not null                |
| `email`      | VARCHAR(100) | Unique, not null, valid email   |
| `password`   | VARCHAR(255) | Not null, BCrypt hash           |
| `role`       | VARCHAR(20)  | `USER` (default) or `ADMIN`     |
| `created_at` | TIMESTAMPTZ  | Set automatically               |

### `workouts`

| Column             | Type         | Constraints / validation                                              |
|--------------------|--------------|-----------------------------------------------------------------------|
| `id`               | BIGINT       | Primary key, auto-generated                                           |
| `name`             | VARCHAR(100) | Not blank, max 100 characters                                         |
| `type`             | VARCHAR(20)  | Required. One of `CARDIO`, `STRENGTH`, `HIIT`, `YOGA`, `CYCLING`, `SWIMMING`, `OTHER` |
| `duration_minutes` | INTEGER      | Required, 1–600                                                       |
| `calories_burned`  | INTEGER      | Required, 0–10000                                                     |
| `workout_date`     | DATE         | Required, today or in the past                                       |
| `notes`            | VARCHAR(500) | Optional, max 500 characters                                          |
| `user_id`          | BIGINT       | Foreign key → `users.id`, not null (owner)                            |
| `created_at`       | TIMESTAMPTZ  | Set automatically                                                     |
| `updated_at`       | TIMESTAMPTZ  | Set automatically on every update                                     |

Relationship: one `User` has many `Workout`s (`@OneToMany` / `@ManyToOne`).
The schema lives in [`src/main/resources/db/migration/V1__create_users_and_workouts.sql`](src/main/resources/db/migration/V1__create_users_and_workouts.sql) and is applied automatically by Flyway on startup.

---

## 4. Prerequisites

- **JDK 21 or newer** (`java -version`)
- **Maven**: not required, use the included wrapper `./mvnw` (`mvnw.cmd` on Windows)
- **PostgreSQL 14+**, either:
  - **Docker** with Docker Compose (recommended, one command), or
  - a local PostgreSQL installation
- **Postman** (or Newman) to run the API collection
- Docker is also needed to run the automated tests (Testcontainers starts a throwaway PostgreSQL)

---

## 5. Configuration (environment variables)

No secrets are stored in the repository. All of them are read from environment variables. For local development, copy the template and fill it in:

```bash
cp .env.example .env
# generate a strong JWT secret:
openssl rand -base64 48
```

The application loads `.env` automatically (`spring.config.import=optional:file:.env[.properties]`) and Docker Compose reads it too. `.env` is git-ignored. Real environment variables always take precedence.

| Variable            | Required | Default                                       | Description                                   |
|---------------------|----------|-----------------------------------------------|-----------------------------------------------|
| `DB_URL`            | no       | `jdbc:postgresql://localhost:5432/workoutdb`  | JDBC URL of the database                      |
| `DB_USER`           | **yes**  |                                               | Database user                                 |
| `DB_PASSWORD`       | **yes**  |                                               | Database password                             |
| `JWT_SECRET`        | **yes**  |                                               | HS256 signing key, **at least 32 characters** (the app refuses to start otherwise) |
| `JWT_EXPIRATION_MS` | no       | `3600000` (1 hour)                            | Token lifetime in milliseconds                |
| `ADMIN_USERNAME`    | no       |                                               | If all three `ADMIN_*` are set, an `ADMIN` account is created on startup |
| `ADMIN_EMAIL`       | no       |                                               |                                               |
| `ADMIN_PASSWORD`    | no       |                                               | At least 8 characters                         |

Setting variables without a `.env` file (Linux/macOS):

```bash
export DB_USER=workout DB_PASSWORD=change-me JWT_SECRET="$(openssl rand -base64 48)"
```

---

## 6. Database setup

### Option A: Docker (recommended)

```bash
docker compose up -d postgres
```

This starts PostgreSQL 17 with a database called `workoutdb`, using `DB_USER` / `DB_PASSWORD` from `.env`. Data is kept in the `pgdata` volume.

### Option B: local PostgreSQL

```sql
CREATE USER workout WITH PASSWORD 'change-me';
CREATE DATABASE workoutdb OWNER workout;
```

In both cases you do **not** create tables by hand: Flyway creates them the first time the application starts.

---

## 7. Running the application

```bash
./mvnw spring-boot:run
```

Or build a jar and run it:

```bash
./mvnw clean package
java -jar target/workout-tracker-1.0.0.jar
```

Or run **everything** (database + API) in Docker:

```bash
docker compose up -d --build
```

The API listens on **http://localhost:8080**.
Interactive documentation: **http://localhost:8080/swagger-ui.html** (click *Authorize* and paste the token from `/api/auth/login`).

### Running the tests

```bash
./mvnw test
```

`WorkoutApiIntegrationTest` starts a real PostgreSQL in Docker (Testcontainers) and checks every rule in the specification end to end: registration and duplicates, BCrypt storage, login, 401 without/with an invalid token, full CRUD, validation errors, 404s, ownership isolation between users, pagination, filters (including date ranges), tokens of deleted accounts and the admin role (13 tests).

---

## 8. API endpoints

Base path: `/api`. Every endpoint except register and login requires `Authorization: Bearer <token>`.

### Auth (public)

| Method | Endpoint             | Description                                  | Success     |
|--------|----------------------|----------------------------------------------|-------------|
| POST   | `/api/auth/register` | Register a new user                          | 201 Created |
| POST   | `/api/auth/login`    | Log in with username **or** email, get a JWT | 200 OK      |

```json
// POST /api/auth/register
{ "username": "john", "email": "john@example.com", "password": "StrongPass123" }

// POST /api/auth/login
{ "username": "john", "password": "StrongPass123" }

// login response
{ "token": "<jwt>", "type": "Bearer", "expiresIn": 3600 }
```

Password rules: 8–72 characters, at least one letter and one digit. Username: 3–50 characters, letters, digits, `.`, `_`, `-`.

### Workouts (authenticated, own records only)

| Method | Endpoint             | Description                         | Success        |
|--------|----------------------|-------------------------------------|----------------|
| POST   | `/api/workouts`      | Create a workout                    | 201 Created    |
| GET    | `/api/workouts`      | List own workouts (paged, filtered) | 200 OK         |
| GET    | `/api/workouts/{id}` | Get one workout                     | 200 OK         |
| PUT    | `/api/workouts/{id}` | Full update of a workout            | 200 OK         |
| DELETE | `/api/workouts/{id}` | Delete a workout                    | 204 No Content |

Request body (POST and PUT):

```json
{
  "name": "Morning run",
  "type": "CARDIO",
  "durationMinutes": 30,
  "caloriesBurned": 320,
  "workoutDate": "2026-11-01",
  "notes": "Easy pace along the river"
}
```

Responses additionally include `id`, `createdAt` and `updatedAt`.

**List query parameters** (all optional, can be combined):

| Parameter | Example               | Description                                       |
|-----------|-----------------------|---------------------------------------------------|
| `page`    | `0`                   | Page number (0-based), default `0`                |
| `size`    | `10`                  | Page size, default `10`, max `100`                |
| `sort`    | `workoutDate,desc`    | Sort field and direction, default `workoutDate,desc` |
| `type`    | `CARDIO`              | Exact workout type                                |
| `name`    | `run`                 | Case-insensitive "name contains"                  |
| `from`    | `2026-01-01`          | Workouts on or after this date                    |
| `to`      | `2026-12-31`          | Workouts on or before this date (`from` after `to` returns 400) |

Example: `GET /api/workouts?type=CARDIO&name=run&page=0&size=5`

```json
{
  "content": [ { "id": 1, "name": "Morning run", "type": "CARDIO", "...": "..." } ],
  "page": { "size": 5, "number": 0, "totalElements": 1, "totalPages": 1 }
}
```

### Admin (role `ADMIN` only)

| Method | Endpoint                   | Description                                       | Success        |
|--------|----------------------------|---------------------------------------------------|----------------|
| GET    | `/api/admin/workouts`      | List **all users'** workouts (same paging/filters) | 200 OK         |
| DELETE | `/api/admin/workouts/{id}` | Delete any workout                                | 204 No Content |

Each item in the admin list also includes the owner (`ownerId`, `ownerUsername`):

```json
{ "ownerId": 7, "ownerUsername": "john", "id": 1, "name": "Morning run", "type": "CARDIO", "...": "..." }
```

Registration always creates `USER` accounts; the admin account is created from the `ADMIN_*` environment variables.

### Error format

Every error, including 401/403 from the security layer, uses the same JSON shape:

```json
{
  "timestamp": "2026-10-19T17:00:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "Workout with id 5 not found",
  "path": "/api/workouts/5"
}
```

Validation errors (400) add field-level messages:

```json
{
  "timestamp": "2026-10-19T17:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/workouts",
  "errors": {
    "durationMinutes": "Duration must be at least 1 minute",
    "workoutDate": "Workout date cannot be in the future"
  }
}
```

### HTTP status codes

| Code | When                                                                 |
|------|----------------------------------------------------------------------|
| 200  | Successful read / update / login                                     |
| 201  | Resource created (with a `Location` header)                          |
| 204  | Successful delete                                                    |
| 400  | Validation error, malformed JSON, invalid enum/date/sort parameter, `from` after `to` |
| 401  | Missing, invalid or expired token; wrong username or password; token of a deleted account |
| 403  | Authenticated but not allowed (a `USER` calling an admin endpoint)    |
| 404  | Workout not found, **or owned by another user** (existence is not revealed) |
| 409  | Duplicate username or email                                          |
| 500  | Unexpected server error (details are logged, never returned)         |

---

## 9. Postman

Files in [`postman/`](postman):

- `workout-tracker.postman_collection.json`: 25 requests with test scripts
- `workout-tracker.postman_environment.json`: `baseUrl` (`http://localhost:8080`), `token`, `otherToken`, `username`, `otherUsername`, `workoutId`

**Import and run:**

1. Start the database and the application (sections 6 and 7).
2. In Postman: **Import** → select both files.
3. Select the **Workout Tracker - Local** environment (top right).
4. Right-click the collection → **Run collection** → **Run**. Run it **in order**: later requests use the token and ids saved by earlier ones.

The collection generates a fresh username on every run, so it can be run again and again without cleaning the database.

| Folder              | What it checks                                                                    |
|---------------------|-----------------------------------------------------------------------------------|
| 1. Auth             | Register (201), duplicate (409), invalid data (400), login + save JWT (`pm.environment.set("token", ...)`), wrong password (401), second user for isolation tests |
| 2. Workouts CRUD    | Create (201, saves `workoutId`), list with pagination, list with `type` + `name` filters, get by id, update |
| 3. Negative tests   | No token (401), invalid token (401), invalid data (400), non-existent id for GET/PUT/DELETE (404), another user's record for GET/PUT/DELETE (404), admin endpoint as user (403) |
| 4. Delete           | Delete (204), then get the deleted record (404)                                   |

From the command line (optional):

```bash
npx newman run postman/workout-tracker.postman_collection.json \
  -e postman/workout-tracker.postman_environment.json
```

---

## 10. Project structure

```
src/main/java/com/workouttracker
├── WorkoutTrackerApplication.java
├── config/       SecurityConfig (filter chain, JWT encoder/decoder, BCrypt), AdminInitializer
├── controller/   AuthController, WorkoutController, AdminWorkoutController (HTTP only, no business logic)
├── dto/          Request/response records with validation; entities are never exposed
├── exception/    ApiError, GlobalExceptionHandler (@RestControllerAdvice), custom exceptions
├── model/        JPA entities User, Workout and enums Role, WorkoutType
├── repository/   Spring Data repositories + WorkoutSpecifications (dynamic filters)
├── security/     JwtService, JwtProperties, AppUserDetailsService, JsonSecurityErrorHandler
└── service/      AuthService, WorkoutService (business rules, ownership checks)
src/main/resources
├── application.properties
└── db/migration/V1__create_users_and_workouts.sql
src/test/java/com/workouttracker/WorkoutApiIntegrationTest.java
postman/          Postman collection + environment
```

### Security design notes

- Passwords are hashed with **BCrypt** and never returned by any endpoint.
- Sessions are **stateless**: every request is authenticated only by its JWT. CSRF protection is disabled because no cookies are used.
- The JWT is signed with HS256. Its subject is the user id and it carries a `roles` claim; signature and expiry are checked on every request by Spring Security's Bearer token filter.
- Ownership is enforced in the **query itself** (`findByIdAndUserId`, owner predicate in every list query), so one user can never read or change another user's data, even by guessing ids.
- Login errors do not reveal whether the username exists.
- Database credentials and the JWT secret come only from the environment.

---

## 11. Acceptance criteria checklist

- [x] Main entity has at least 4 business fields with validation (6 fields, 5 validated)
- [x] Application starts and connects to PostgreSQL (schema created by Flyway)
- [x] Users can register; duplicate username/email is rejected with 409
- [x] Passwords are stored as BCrypt hashes
- [x] Login returns a valid JWT with configurable expiration
- [x] All workout endpoints reject requests without a valid token (401)
- [x] Users can create, read, update and delete their own records
- [x] Users cannot view or modify other users' records (404)
- [x] List endpoint supports pagination and filters (`type`, `name`, `from`, `to`)
- [x] Invalid input returns 400 with clear field-level messages
- [x] All errors follow one consistent JSON format
- [x] Postman collection runs end to end with all tests passing (verified with Newman: 25 requests, 43 assertions, 0 failures)
- [x] No secrets are committed to the repository

Optional extensions included: `USER`/`ADMIN` roles with admin endpoints, Flyway migrations, Docker Compose, Dockerized application, Swagger/OpenAPI, integration tests with Testcontainers.

---

## 12. License

This project is licensed under the MIT License. See [LICENSE](LICENSE) for details.
