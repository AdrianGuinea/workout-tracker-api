# Demo commands

Basic commands to run the API and try the full CRUD from the terminal (Linux or macOS, bash).

## 0. Start everything (terminal 1)

```bash
docker compose up -d postgres
docker compose exec postgres pg_isready     # wait for "accepting connections"
./mvnw spring-boot:run                      # wait for "Started WorkoutTrackerApplication"
```

## 1. Log in (terminal 2) → saves the token

```bash
curl -s -w '\nHTTP %{http_code}\n' -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' -d '{"username":"adrian","email":"adrian@test.com","password":"StrongPass123"}'

TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"username":"adrian","password":"StrongPass123"}' | sed -E 's/.*"token":"([^"]*)".*/\1/'); echo $TOKEN
```

If the user already exists, registration returns 409. That's fine, just carry on with the login.

## 2. CREATE → POST (201)

```bash
RESP=$(curl -s -X POST localhost:8080/api/workouts -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" -d '{"name":"Morning run","type":"CARDIO","durationMinutes":30,"caloriesBurned":320,"workoutDate":"2026-12-01","notes":"Easy pace"}'); echo $RESP; WID=$(echo $RESP | sed -E 's/.*"id":([0-9]*).*/\1/'); echo $WID
```

## 3. READ → GET (200)

```bash
# All of them (paginated)
curl -s -w '\nHTTP %{http_code}\n' "localhost:8080/api/workouts?page=0&size=5" -H "Authorization: Bearer $TOKEN"

# With a filter
curl -s -w '\nHTTP %{http_code}\n' "localhost:8080/api/workouts?type=CARDIO&name=run" -H "Authorization: Bearer $TOKEN"

# One by id
curl -s -w '\nHTTP %{http_code}\n' localhost:8080/api/workouts/$WID -H "Authorization: Bearer $TOKEN"
```

## 4. UPDATE → PUT (200)

```bash
curl -s -w '\nHTTP %{http_code}\n' -X PUT localhost:8080/api/workouts/$WID -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" -d '{"name":"Morning run","type":"CARDIO","durationMinutes":45,"caloriesBurned":410,"workoutDate":"2026-12-01","notes":"Faster"}'
```

## 5. DELETE → DELETE (204, then 404)

```bash
curl -s -w '\nHTTP %{http_code}\n' -X DELETE localhost:8080/api/workouts/$WID -H "Authorization: Bearer $TOKEN"

curl -s -w '\nHTTP %{http_code}\n' localhost:8080/api/workouts/$WID -H "Authorization: Bearer $TOKEN"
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

## CRUD summary

| Letter | Method | URL | Status |
|--------|--------|-----|--------|
| **C**reate | POST | `/api/workouts` | 201 |
| **R**ead | GET | `/api/workouts` or `/api/workouts/$WID` | 200 |
| **U**pdate | PUT | `/api/workouts/$WID` | 200 |
| **D**elete | DELETE | `/api/workouts/$WID` | 204 |

Run steps 1 to 5 in the same terminal, because that's where `$TOKEN` and `$WID` live. The token expires after one hour: if requests start returning 401, log in again.
