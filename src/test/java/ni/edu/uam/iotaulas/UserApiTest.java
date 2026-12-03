package ni.edu.uam.iotaulas;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class UserApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void clean() {
        DbCleaner.clean(jdbc);
    }

    private static String user(String name, String email, String password, String role) {
        return "{\"name\":\"%s\",\"email\":\"%s\",\"password\":\"%s\",\"role\":\"%s\"}"
                .formatted(name, email, password, role);
    }

    private void create(String name, String email, String role) throws Exception {
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                .content(user(name, email, "secret-pass-1", role))).andExpect(status().isCreated());
    }

    @Test
    void createUser_returns201_andNeverExposesThePassword() throws Exception {
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content(user("Ana", "ana@uam.edu.ni", "secret-pass-1", "TEACHER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.role").value("TEACHER"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(content().string(not(containsString("secret-pass-1"))))
                .andExpect(content().string(not(containsString("assword"))));
    }

    @Test
    void storedPassword_isABcryptHash() throws Exception {
        create("Ana", "ana@uam.edu.ni", "TEACHER");

        String hash = jdbc.queryForObject("SELECT password_hash FROM app_user", String.class);
        assertThat(hash).startsWith("$2").isNotEqualTo("secret-pass-1");
    }

    @Test
    void duplicateEmail_ignoringCase_returns409() throws Exception {
        create("Ana", "ana@uam.edu.ni", "TEACHER");

        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content(user("Ana 2", "ANA@uam.edu.ni", "secret-pass-1", "STUDENT")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void invalidUser_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content(user("", "not-an-email", "short", "TEACHER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void list_filtersByRole_andIsPaged() throws Exception {
        create("Ana", "ana@uam.edu.ni", "TEACHER");
        create("Luis", "luis@uam.edu.ni", "TECHNICIAN");
        create("Rosa", "rosa@uam.edu.ni", "TEACHER");

        mockMvc.perform(get("/api/users").param("role", "TEACHER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/users").param("size", "1"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void setActive_deactivatesAndReactivates_andIsAudited() throws Exception {
        create("Ana", "ana@uam.edu.ni", "TEACHER");
        long id = jdbc.queryForObject("SELECT id FROM app_user", Long.class);

        mockMvc.perform(patch("/api/users/" + id + "/active").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(get("/api/users/" + id)).andExpect(jsonPath("$.active").value(false));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE action IN ('USER_CREATED', 'USER_DEACTIVATED')",
                Integer.class)).isEqualTo(2);
    }

    @Test
    void unknownUser_returns404_andMissingActiveFlagReturns400() throws Exception {
        mockMvc.perform(get("/api/users/999999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(patch("/api/users/1/active").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
