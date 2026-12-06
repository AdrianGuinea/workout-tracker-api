package com.workouttracker;

import com.jayway.jsonpath.JsonPath;
import com.workouttracker.config.AdminInitializer;
import com.workouttracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// integration tests, need Docker for PostgreSQL
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-that-is-at-least-32-characters-long",
        "app.admin.username=admin",
        "app.admin.email=admin@example.com",
        "app.admin.password=AdminPass123"
})
@AutoConfigureMockMvc
@Testcontainers
class WorkoutApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // auth

    @Test
    void registerReturns201AndNeverExposesPassword() throws Exception {
        String name = uniqueName();
        register(name)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(name))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist());

        String stored = userRepository.findByUsername(name).orElseThrow().getPassword();
        assertThat(stored).startsWith("$2").isNotEqualTo("StrongPass123");
    }

    @Test
    void duplicateUsernameOrEmailReturns409() throws Exception {
        String name = uniqueName();
        register(name).andExpect(status().isCreated());

        register(name).andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.path").value("/api/auth/register"));

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(uniqueName(), name + "@example.com")))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidRegistrationReturns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"a\",\"email\":\"not-an-email\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void passwordOver72BytesReturns400() throws Exception {
        String password = "a1" + "ñ".repeat(40); // 42 characters, 82 bytes
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"email\":\"%s@example.com\",\"password\":\"%s\"}"
                                .formatted(uniqueName(), uniqueName(), password)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.passwordWithinBcryptLimit").value("Password must be at most 72 bytes"));
    }

    @Test
    void adminInitializerSkipsEmailAlreadyInUse() throws Exception {
        String name = uniqueName();
        register(name).andExpect(status().isCreated());
        String adminName = uniqueName();

        new AdminInitializer(userRepository, passwordEncoder, adminName, name + "@example.com", "AdminPass123")
                .run(null);

        assertThat(userRepository.existsByUsername(adminName)).isFalse();
    }

    @Test
    void loginWorksWithUsernameOrEmailAndRejectsBadPassword() throws Exception {
        String name = uniqueName();
        register(name);

        login(name, "StrongPass123").andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.token").isString());
        login(name + "@example.com", "StrongPass123").andExpect(status().isOk());

        login(name, "WrongPass999").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void missingOrInvalidTokenReturns401() throws Exception {
        mvc.perform(get("/api/workouts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/workouts"));

        mvc.perform(get("/api/workouts").header("Authorization", "Bearer not.a.valid.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or expired token"));
    }

    // CRUD

    @Test
    void fullCrudLifecycle() throws Exception {
        String token = newUserToken();

        String created = mvc.perform(post("/api/workouts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(workoutJson("Morning run", "CARDIO", 30)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("http://localhost/api/workouts/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.updatedAt").isString())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();

        mvc.perform(get("/api/workouts/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Morning run"));

        mvc.perform(put("/api/workouts/" + id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(workoutJson("Evening run", "CARDIO", 45)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Evening run"))
                .andExpect(jsonPath("$.durationMinutes").value(45));

        mvc.perform(delete("/api/workouts/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/workouts/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Workout with id " + id + " not found"));
    }

    @Test
    void invalidWorkoutReturns400() throws Exception {
        String token = newUserToken();
        mvc.perform(post("/api/workouts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"type\":\"CARDIO\",\"durationMinutes\":0,"
                                + "\"caloriesBurned\":-5,\"workoutDate\":\"2999-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.durationMinutes").exists())
                .andExpect(jsonPath("$.errors.caloriesBurned").exists())
                .andExpect(jsonPath("$.errors.workoutDate").exists());

        mvc.perform(post("/api/workouts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"x\",\"type\":\"DANCING\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nonExistentRecordReturns404() throws Exception {
        String token = newUserToken();
        mvc.perform(get("/api/workouts/999999").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/workouts/999999").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(workoutJson("x", "YOGA", 10)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/workouts/999999").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void usersCannotSeeOrModifyEachOthersRecords() throws Exception {
        String owner = newUserToken();
        String intruder = newUserToken();
        long id = createWorkout(owner, "Private session", "STRENGTH");

        mvc.perform(get("/api/workouts/" + id).header("Authorization", bearer(intruder)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/workouts/" + id).header("Authorization", bearer(intruder))
                        .contentType(MediaType.APPLICATION_JSON).content(workoutJson("Hacked", "YOGA", 10)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/workouts/" + id).header("Authorization", bearer(intruder)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/workouts").header("Authorization", bearer(intruder)))
                .andExpect(jsonPath("$.content", hasSize(0)));

        mvc.perform(get("/api/workouts/" + id).header("Authorization", bearer(owner)))
                .andExpect(jsonPath("$.name").value("Private session"));
    }

    @Test
    void listSupportsPaginationAndFilters() throws Exception {
        String token = newUserToken();
        createWorkout(token, "Morning Run", "CARDIO");
        createWorkout(token, "Long run", "CARDIO");
        createWorkout(token, "Leg day", "STRENGTH");

        mvc.perform(get("/api/workouts?page=0&size=2").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mvc.perform(get("/api/workouts?type=CARDIO").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.content", hasSize(2)));

        mvc.perform(get("/api/workouts?name=RUN").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.content", hasSize(2)));

        mvc.perform(get("/api/workouts?type=CARDIO&name=long").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Long run"));

        mvc.perform(get("/api/workouts?type=DANCING").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/workouts?sort=doesNotExist").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dateRangeFilterWorksAndRejectsReversedRange() throws Exception {
        String token = newUserToken();
        createWorkout(token, "Today", "YOGA");
        String today = LocalDate.now().toString();
        String yesterday = LocalDate.now().minusDays(1).toString();

        mvc.perform(get("/api/workouts?from=" + today + "&to=" + today).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
        mvc.perform(get("/api/workouts?to=" + yesterday).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.content", hasSize(0)));

        mvc.perform(get("/api/workouts?from=" + today + "&to=" + yesterday).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.dateRangeValid").value("'from' must be on or before 'to'"));
    }

    @Test
    void tokenOfDeletedUserCannotCreateWorkouts() throws Exception {
        String name = uniqueName();
        register(name).andExpect(status().isCreated());
        String token = tokenFor(login(name, "StrongPass123"));
        userRepository.delete(userRepository.findByUsername(name).orElseThrow());

        mvc.perform(post("/api/workouts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(workoutJson("Ghost", "OTHER", 10)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("User account no longer exists"));
    }

    // roles

    @Test
    void adminEndpointsAreForbiddenForUsersAndWorkForAdmins() throws Exception {
        String user = newUserToken();
        long id = createWorkout(user, "Swim", "SWIMMING");

        mvc.perform(get("/api/admin/workouts").header("Authorization", bearer(user)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        String admin = tokenFor(login("admin", "AdminPass123"));
        mvc.perform(get("/api/admin/workouts?type=SWIMMING&size=100").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == " + id + ")].ownerUsername").isNotEmpty())
                .andExpect(jsonPath("$.content[?(@.id == " + id + ")].name").value("Swim"));
        mvc.perform(delete("/api/admin/workouts/" + id).header("Authorization", bearer(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/workouts/" + id).header("Authorization", bearer(user)))
                .andExpect(status().isNotFound());
    }

    // helpers

    private static String uniqueName() {
        return "user_" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String registerJson(String username, String email) {
        return "{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"StrongPass123\"}".formatted(username, email);
    }

    private static String workoutJson(String name, String type, int minutes) {
        return """
                {"name":"%s","type":"%s","durationMinutes":%d,"caloriesBurned":250,
                 "workoutDate":"%s","notes":"test"}
                """.formatted(name, type, minutes, LocalDate.now());
    }

    private ResultActions register(String username) throws Exception {
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson(username, username + "@example.com")));
    }

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)));
    }

    private static String tokenFor(ResultActions loginResult) throws Exception {
        return JsonPath.read(loginResult.andReturn().getResponse().getContentAsString(), "$.token");
    }

    private String newUserToken() throws Exception {
        String name = uniqueName();
        register(name).andExpect(status().isCreated());
        return tokenFor(login(name, "StrongPass123"));
    }

    private long createWorkout(String token, String name, String type) throws Exception {
        String body = mvc.perform(post("/api/workouts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(workoutJson(name, type, 30)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}
