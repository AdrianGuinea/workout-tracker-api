# Demo guide – Workout Tracker API

What each demo command does, how to explain it, and in which order to show it, to prove that the project works. The copy-paste commands with their expected output are in [DEMO.md](DEMO.md). The lines marked **Say** are meant to be said out loud.

## 1. Before you start: two terminals and a fixed order

The demo needs **two open terminals** and a start-up order you can't skip: first the database, then the API, and only then the requests.

| Terminal | What it's for | When to close it |
|----------|---------------|------------------|
| Terminal 1 | Start PostgreSQL and the API. Spring's logs appear here | Never during the demo |
| Terminal 2 | Send the requests with curl and open the database | At the end |

The order, and why:

1. **PostgreSQL first** (`docker compose up -d postgres`). The API needs the database to start: Flyway creates the tables as soon as it starts.
2. **Wait until it's ready** (`pg_isready` must say "accepting connections"). If you start the API too early, it fails with "connection attempt failed".
3. **The API** (`./mvnw spring-boot:run`), and wait for "Started WorkoutTrackerApplication".
4. **The requests**, in terminal 2. Steps 3 to 6 must run in the same terminal, because that's where `$TOKEN` and `$WID` are stored.

**Tip:** start the database and the API before the demo and leave terminal 1 open.

## 2. Anatomy of a curl command

`curl` is a command-line program that sends HTTP requests, like Postman but typed. Almost every demo command has the same shape:

```bash
curl -s -w '\nHTTP %{http_code}\n' -X POST localhost:8080/api/workouts \
  -H 'Content-Type: application/json' \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"name":"Morning run","type":"CARDIO", ...}'
```

| Part | Meaning |
|------|---------|
| `curl` | The program that sends the HTTP request |
| `-s` | Silent: hides the progress bar and shows only the response |
| `-w '\nHTTP %{http_code}\n'` | Write-out: after the response, prints "HTTP" and the status code (201, 404…) |
| `-X POST` | The HTTP method: POST, GET, PUT or DELETE. Without it, curl uses GET |
| `localhost:8080/api/workouts` | The endpoint URL. `localhost` = your own computer, `8080` = the port Spring Boot listens on |
| `-H 'Content-Type: application/json'` | A header that says "the body I'm sending is JSON" |
| `-H "Authorization: Bearer $TOKEN"` | The header carrying the JWT. `$TOKEN` is a shell variable holding the token from the login |
| `-d '{...}'` | Data: the request body, the JSON with the values |
| `\` at the end of a line | Continues the same command on the next line, only for readability |
| `# text` | A comment: the shell ignores it |

**Single or double quotes:** the JSON goes in single quotes (`'...'`) so the shell doesn't touch anything inside. The Authorization header goes in double quotes (`"..."`) because there we want the shell to replace `$TOKEN` with the real token.

**Shell variables:** `VARIABLE=$(command)` stores the output of a command in a variable, which you then use as `$VARIABLE`. Variables only exist in the terminal where they were created.

## 3. Command by command

### Step 1. Create the .env file (first time only)

```bash
cp .env.example .env
openssl rand -base64 48
```

- `cp .env.example .env` copies the configuration template. The `.env` file holds the database password and the JWT key. It's listed in `.gitignore`, so it never goes to GitHub.
- `openssl rand -base64 48` generates a random 64-character string to use as `JWT_SECRET`. HS256 needs at least 32 characters.

**Say:** "The secrets are not in the code. They are in a .env file that is ignored by Git, and the repository only has a template."

### Step 2. Start the database and the API

```bash
docker compose up -d postgres
docker compose exec postgres pg_isready
./mvnw spring-boot:run
```

- `docker compose up -d postgres` starts the postgres service defined in `docker-compose.yml`. `up` = start it, `-d` = detached (in the background), so the terminal stays free.
- `docker compose exec postgres pg_isready`: `exec` runs a command inside the container. `pg_isready` tells you whether the database accepts connections yet.
- `./mvnw spring-boot:run`: `mvnw` is the Maven Wrapper (Maven without installing it). `spring-boot:run` compiles and starts the project. On start-up, Flyway creates the tables and Tomcat starts listening on port 8080.

**Say:** "PostgreSQL runs in Docker, so I don't need to install it. Then Spring Boot starts the API on port 8080, and Flyway creates the tables automatically."

### Step 3. Register and log in

- **Register** → `HTTP 201` with the user's data, **without the password**. Run it again → `HTTP 409`, because the user already exists.
- **Login with the wrong password** → `HTTP 401`.
- **Login with the right password**, saving the token:

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"username":"adrian","password":"StrongPass123"}' | sed -E 's/.*"token":"([^"]*)".*/\1/'); echo $TOKEN
```

- `TOKEN=$( ... )` stores the result in the `TOKEN` variable.
- `|` (pipe) passes the login response on to the next command.
- `sed -E 's/.*"token":"([^"]*)".*/\1/'`: `sed` edits text, and `-E` turns on modern regular-expression syntax. It finds `"token":"..."` in the JSON and keeps only what is between the quotes: the token.
- `echo $TOKEN` prints the stored token, a long string starting with `eyJ`.

**Say:** "Registration returns 201 and never returns the password. A duplicate user gets 409. When the login is correct, I get a JWT, and I save it in a variable to use in the next requests."

### Step 4. CRUD, pagination and filters

Creating a workout returns `201`; the command also stores its id in `$WID`, using `sed` like for the token.

| Command (short form) | What it does | Result |
|----------------------|--------------|--------|
| `POST /api/workouts` with "Leg day" | Creates a second workout, so there is something to filter | 201 |
| `GET "/api/workouts?page=0&size=5"` | Lists your workouts: first page, 5 per page | 200 with `content` and `page` |
| `GET "/api/workouts?type=CARDIO&name=run"` | Filters by type and by text in the name | 200, only "Morning run" |
| `GET "/api/workouts?from=2026-12-01&to=2026-12-31"` | Filters by date range | 200 |
| `GET /api/workouts/$WID` | Gets one workout by id | 200 |
| `PUT /api/workouts/$WID` | Replaces it completely (duration 45, notes "Faster") | 200, `updatedAt` changes |

**Important:** URLs containing `?` and `&` go in quotes (`"..."`). Without them, the shell reads `&` as "run in the background" and cuts the command.

**Say:** "Every request carries the token. The list is paginated with page and size, and I can combine filters by type, name and date range. All the filters are optional."

### Step 5. Errors

| Test | How | Result | Why |
|------|-----|--------|-----|
| No token | `GET /api/workouts` without the Authorization header | 401 | Spring Security doesn't know who you are |
| Invalid token | `Authorization: Bearer abc.def.ghi` | 401 | The HS256 signature is not valid |
| Invalid data | Empty name, 900 minutes, date in 2030 | 400 with one message per field | The DTO validation fails (`@NotBlank`, `@Max`, `@PastOrPresent`) |
| Doesn't exist | `GET /api/workouts/99999` | 404 | `findByIdAndUserId` finds nothing |
| Another user's workout | Register "maria", store her token in `TOKEN2` and request workout `$WID` | 404 | It isn't hers, so for her it doesn't exist |
| USER on an admin endpoint | `GET /api/admin/workouts` with your token | 403 | The API knows who you are, but you don't have the ADMIN role |

**Say:** "All errors use the same JSON format. Without a valid token I get 401, invalid data gets 400 with one message per field, and another user's workout returns 404, so I don't even reveal that it exists. A normal user calling the admin endpoint gets 403."

### Step 6. Delete

`DELETE /api/workouts/$WID` → `204` (no body). Asking for it again → `404`: it no longer exists.

**Say:** "Delete returns 204 No Content, and if I ask for it again, it's 404."

### Step 7. Show the database

```bash
docker compose exec postgres psql -U "$(grep '^DB_USER=' .env | cut -d= -f2)" -d workoutdb
```

- `psql` is PostgreSQL's command-line client, run inside the container with `exec`.
- `-U "$(grep '^DB_USER=' .env | cut -d= -f2)"` is the database user: `grep` finds the `DB_USER=` line in `.env` and `cut` keeps what comes after the `=`.
- `-d workoutdb` is the database to open.

| Command inside psql | What it shows |
|---------------------|---------------|
| `\dt` | The tables: users, workouts and flyway_schema_history |
| `SELECT id, username, role, password FROM users;` | The users. The password is a BCrypt hash starting with `$2a$` |
| `SELECT id, name, type, duration_minutes, user_id FROM workouts;` | The workouts and the `user_id` foreign key |
| `SELECT version, script, success FROM flyway_schema_history;` | The V1 migration that Flyway applied |
| `\q` | Exit psql |

Commands starting with `\` don't need `;`. SQL queries must end with `;`, otherwise psql waits (the prompt changes from `workoutdb=#` to `workoutdb-#`; press Ctrl+C to reset).

**Say:** "Here are the tables Flyway created. The passwords are stored as BCrypt hashes, never in plain text, and each workout has a user_id foreign key to its owner."

### Step 8. Tests and the Postman collection

```bash
./mvnw test
npx newman run postman/workout-tracker.postman_collection.json -e postman/workout-tracker.postman_environment.json
```

- `./mvnw test` runs the 14 integration tests. Testcontainers starts a temporary PostgreSQL in Docker just for the tests. It should end with `BUILD SUCCESS`.
- `npx newman run ...`: Newman is Postman for the terminal. It runs the 25 requests of the collection with its environment (`-e`). It needs Node.js; otherwise use *Run collection* in Postman.

**Say:** "Besides the manual tests, I have 14 automated integration tests with a real PostgreSQL, and a Postman collection with 25 requests that all pass."

### Step 9. Stop

`Ctrl+C` stops the API in terminal 1. `docker compose stop` stops PostgreSQL and keeps the data (`docker compose down -v` would delete it).

## 4. Simple demo script (about 5 minutes)

Before each command, say in one sentence **what you're going to do** and **what you expect to happen**. Afterwards, point at the HTTP code.

1. **Introduction (30 s).** "My project is a REST API for logging workouts. Users register, log in with JWT and manage only their own workouts, with pagination and filters. It uses Spring Boot, PostgreSQL in Docker, and Flyway."
2. **Structure (30 s).** Show the packages in the IDE. "The controller handles HTTP, the service has the business logic, and the repository talks to the database. DTOs control what goes in and out."
3. **It's already running.** Show terminal 1 with "Started WorkoutTrackerApplication". "PostgreSQL is running in Docker and the API is listening on port 8080."
4. **Auth (1 min).** Register → 201. Again → 409. Wrong password → 401. Login → token. "Now I have a JWT. Every request from now on sends it in the Authorization header."
5. **CRUD (1 min).** Create → 201. List with page and size. Filter by CARDIO. Update → 200. "The list only shows my own workouts, because every query filters by the user id in the token."
6. **Security and errors (1 min).** No token → 401. Bad data → 400 with messages. Another user → 404. Admin as USER → 403.
7. **Database (30 s).** `\dt` and the SELECT on users. "Passwords are BCrypt hashes, and Flyway created the tables."
8. **Wrap-up (30 s).** Delete → 204, then 404. "It also has 14 automated tests and a Postman collection with 25 requests."

**Tips:**

- **Predict the result before pressing Enter:** "This should return 409, because the user already exists."
- **Link each response to the code:** "This 404 comes from findByIdAndUserId in the repository."
- **If you don't know an answer**, say so calmly and explain how you'd find out.
- **Keep open in the IDE** WorkoutController, WorkoutService and WorkoutSpecifications.

## 5. If something fails during the demo

| What you see | Cause | What to do |
|--------------|-------|------------|
| `HTTP 000` | The API isn't running | Check terminal 1 and run `./mvnw spring-boot:run` again |
| "Connection attempt failed" on start-up | PostgreSQL wasn't ready yet | Wait until `pg_isready` says "accepting connections", then start the API again |
| "password authentication failed" | The database was created with a different password | `docker compose down -v`, then `docker compose up -d postgres`, wait, and start the API |
| "Port 8080 was already in use" | Another app is using the port | Stop it with Ctrl+C |
| 401 on requests that should work | The token expired (1 hour), or `$TOKEN` is empty because you're in another terminal | Repeat the login in that same terminal |
| 409 on the first registration | The user already exists from an earlier test | Use another name and email, or go straight to the login |
| `echo $WID` prints nothing | The create request failed (usually because of the token) | Run `echo $RESP` to see the error |
| DELETE returns 404 instead of 204 | That workout was already deleted | Create a new one first, so `$WID` gets a new id |

If something fails, explaining why it failed also shows you understand the project: "This is 401 because my token expired after one hour. I just log in again."
