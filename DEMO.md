# Demo commands

Basic commands to run the API and try the full CRUD from the terminal (Linux or macOS, bash).

Each step shows an example of the expected output. Your ids, dates and token will be different.

## 0. Start everything (terminal 1)

```bash
docker compose up -d postgres
docker compose exec postgres pg_isready     # wait for "accepting connections"
./mvnw spring-boot:run                      # wait for "Started WorkoutTrackerApplication"
```

Example output:

```text
/run/postgresql:5432 - accepting connections
...
Tomcat started on port 8080 (http) with context path '/'
Started WorkoutTrackerApplication in 4.2 seconds
```

## 1. Log in (terminal 2) → saves the token

```bash
curl -s -w '\nHTTP %{http_code}\n' -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' -d '{"username":"adrian","email":"adrian@test.com","password":"StrongPass123"}'

TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"username":"adrian","password":"StrongPass123"}' | sed -E 's/.*"token":"([^"]*)".*/\1/'); echo $TOKEN
```

Example output:

```text
{"id":1,"username":"adrian","email":"adrian@test.com","role":"USER","createdAt":"2026-12-07T08:00:00.123456Z"}
HTTP 201

eyJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJ3b3Jrb3V0LXRyYWNrZXIiLCJzdWIiOiIxIiwiZXhwIjoxNzY1MDk...
```

If the user already exists, registration returns 409. That's fine, just carry on with the login:

```text
{"timestamp":"2026-12-07T08:00:00.123456Z","status":409,"error":"Conflict","message":"Username 'adrian' is already taken","path":"/api/auth/register"}
HTTP 409
```

## 2. CREATE → POST (201)

```bash
RESP=$(curl -s -X POST localhost:8080/api/workouts -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" -d '{"name":"Morning run","type":"CARDIO","durationMinutes":30,"caloriesBurned":320,"workoutDate":"2026-12-01","notes":"Easy pace"}'); echo $RESP; WID=$(echo $RESP | sed -E 's/.*"id":([0-9]*).*/\1/'); echo $WID
```

Example output:

```text
{"id":1,"name":"Morning run","type":"CARDIO","durationMinutes":30,"caloriesBurned":320,"workoutDate":"2026-12-01","notes":"Easy pace","createdAt":"2026-12-07T08:00:00.123456Z","updatedAt":"2026-12-07T08:00:00.123456Z"}
1
```

The first line is the new workout, the second one is its id, now saved in `$WID`.

## 3. READ → GET (200)

```bash
# All of them (paginated)
curl -s -w '\nHTTP %{http_code}\n' "localhost:8080/api/workouts?page=0&size=5" -H "Authorization: Bearer $TOKEN"

# With a filter
curl -s -w '\nHTTP %{http_code}\n' "localhost:8080/api/workouts?type=CARDIO&name=run" -H "Authorization: Bearer $TOKEN"

# One by id
curl -s -w '\nHTTP %{http_code}\n' localhost:8080/api/workouts/$WID -H "Authorization: Bearer $TOKEN"
```

Example output:

```text
# All of them (paginated)
{"content":[{"id":1,"name":"Morning run","type":"CARDIO","durationMinutes":30,"caloriesBurned":320,"workoutDate":"2026-12-01","notes":"Easy pace","createdAt":"2026-12-07T08:00:00.123456Z","updatedAt":"2026-12-07T08:00:00.123456Z"}],"page":{"size":5,"number":0,"totalElements":1,"totalPages":1}}
HTTP 200

# With a filter: only the workouts that match
{"content":[{"id":1,"name":"Morning run","type":"CARDIO","durationMinutes":30,"caloriesBurned":320,"workoutDate":"2026-12-01","notes":"Easy pace","createdAt":"2026-12-07T08:00:00.123456Z","updatedAt":"2026-12-07T08:00:00.123456Z"}],"page":{"size":10,"number":0,"totalElements":1,"totalPages":1}}
HTTP 200

# One by id
{"id":1,"name":"Morning run","type":"CARDIO","durationMinutes":30,"caloriesBurned":320,"workoutDate":"2026-12-01","notes":"Easy pace","createdAt":"2026-12-07T08:00:00.123456Z","updatedAt":"2026-12-07T08:00:00.123456Z"}
HTTP 200
```

## 4. UPDATE → PUT (200)

```bash
curl -s -w '\nHTTP %{http_code}\n' -X PUT localhost:8080/api/workouts/$WID -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" -d '{"name":"Morning run","type":"CARDIO","durationMinutes":45,"caloriesBurned":410,"workoutDate":"2026-12-01","notes":"Faster"}'
```

Example output:

```text
{"id":1,"name":"Morning run","type":"CARDIO","durationMinutes":45,"caloriesBurned":410,"workoutDate":"2026-12-01","notes":"Faster","createdAt":"2026-12-07T08:00:00.123456Z","updatedAt":"2026-12-07T08:05:30.654321Z"}
HTTP 200
```

The duration, calories and notes changed, and `updatedAt` is newer than `createdAt`.

## 5. DELETE → DELETE (204, then 404)

```bash
curl -s -w '\nHTTP %{http_code}\n' -X DELETE localhost:8080/api/workouts/$WID -H "Authorization: Bearer $TOKEN"

curl -s -w '\nHTTP %{http_code}\n' localhost:8080/api/workouts/$WID -H "Authorization: Bearer $TOKEN"
```

Example output:

```text
# DELETE: no body, only the status
HTTP 204

# GET again: it no longer exists
{"timestamp":"2026-12-07T08:00:00.123456Z","status":404,"error":"Not Found","message":"Workout with id 1 not found","path":"/api/workouts/1"}
HTTP 404
```

## 6. Look at the database

```bash
docker compose exec postgres psql -U "$(grep '^DB_USER=' .env | cut -d= -f2)" -d workoutdb
```

Inside psql, one line at a time:

```sql
\dt
SELECT id, username, role, password FROM users;
SELECT id, name, type, duration_minutes, user_id FROM workouts;
\q
```

Example output:

```text
workoutdb=# \dt
                 List of relations
 Schema |         Name          | Type  |  Owner
--------+-----------------------+-------+---------
 public | flyway_schema_history | table | workout
 public | users                 | table | workout
 public | workouts              | table | workout
(3 rows)

workoutdb=# SELECT id, username, role, password FROM users;
 id | username | role |                           password
----+----------+------+--------------------------------------------------------------
  1 | adrian   | USER | $2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy
(1 row)

workoutdb=# SELECT id, name, type, duration_minutes, user_id FROM workouts;
 id | name | type | duration_minutes | user_id
----+------+------+------------------+---------
(0 rows)
```

The password is stored as a BCrypt hash (it starts with `$2a$`), never in plain text. The workouts table is empty here because the workout was deleted in step 5; run psql before step 5 to see it.

## CRUD summary

| Letter | Method | URL | Status |
|--------|--------|-----|--------|
| **C**reate | POST | `/api/workouts` | 201 |
| **R**ead | GET | `/api/workouts` or `/api/workouts/$WID` | 200 |
| **U**pdate | PUT | `/api/workouts/$WID` | 200 |
| **D**elete | DELETE | `/api/workouts/$WID` | 204 |

Run steps 1 to 5 in the same terminal, because that's where `$TOKEN` and `$WID` live. The token expires after one hour: if requests start returning 401, log in again.
