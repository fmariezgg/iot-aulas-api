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
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class CommandApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    private long user;
    private long inactiveUser;
    private long actuator;
    private long sensor;
    private long retired;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbc);
        user = insertUser("a@uam.edu.ni", true);
        inactiveUser = insertUser("i@uam.edu.ni", false);
        long building = jdbc.queryForObject(
                "INSERT INTO building (name, address) VALUES ('B', 'Campus') RETURNING id", Long.class);
        long room = jdbc.queryForObject("INSERT INTO classroom (building_id, code, floor, capacity) "
                + "VALUES (?, 'A-1', 1, 30) RETURNING id", Long.class, building);
        actuator = insertDevice(room, "ACTUATOR", "AC", "ONLINE");
        sensor = insertDevice(room, "TEMPERATURE", "T1", "ONLINE");
        retired = insertDevice(room, "ACTUATOR", "Old", "RETIRED");
    }

    @AfterEach
    void tearDown() {
        DbCleaner.clean(jdbc);
    }

    private long insertUser(String email, boolean active) {
        return jdbc.queryForObject("INSERT INTO app_user (name, email, password_hash, role, active) "
                + "VALUES ('Ana', ?, 'h', 'TEACHER', ?) RETURNING id", Long.class, email, active);
    }

    private long insertDevice(long room, String type, String name, String status) {
        return jdbc.queryForObject("INSERT INTO device (classroom_id, type, name, status) "
                + "VALUES (?, ?, ?, ?) RETURNING id", Long.class, room, type, name, status);
    }

    private ResultActions create(long device, long issuer, String payload) throws Exception {
        return mockMvc.perform(post("/api/commands").contentType(MediaType.APPLICATION_JSON)
                .content("{\"deviceId\":%d,\"issuedBy\":%d,\"type\":\"SET_TEMPERATURE\",\"payload\":%s}"
                        .formatted(device, issuer, payload)));
    }

    private ResultActions changeStatus(long id, String body) throws Exception {
        return mockMvc.perform(patch("/api/commands/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createOne() throws Exception {
        create(actuator, user, "{\"temperature\": 22}").andExpect(status().isCreated());
        return jdbc.queryForObject("SELECT max(id) FROM command", Long.class);
    }

    @Test
    void create_startsPending_andReturnsThePayloadAsJson_andIsAudited() throws Exception {
        create(actuator, user, "{\"temperature\": 22}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.payload.temperature").value(22))
                .andExpect(jsonPath("$.deviceName").value("AC"))
                .andExpect(jsonPath("$.issuedByName").value("Ana"))
                .andExpect(jsonPath("$.sentAt").value(nullValue()))
                .andExpect(jsonPath("$.issuedAt").value(notNullValue()));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE action = 'COMMAND_ISSUED' AND user_id = ?",
                Integer.class, user)).isEqualTo(1);
    }

    @Test
    void create_withoutPayload_isAllowed_butANonObjectPayloadIsRejected() throws Exception {
        create(actuator, user, "null").andExpect(status().isCreated())
                .andExpect(jsonPath("$.payload").value(nullValue()));
        create(actuator, user, "\"just text\"").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PAYLOAD"));
    }

    @Test
    void create_enforcesIssuerDeviceTypeAndDeviceStatus() throws Exception {
        create(actuator, inactiveUser, "null").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("USER_INACTIVE"));
        create(sensor, user, "null").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DEVICE_NOT_ACTUATOR"));
        create(retired, user, "null").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DEVICE_RETIRED"));
        create(999999, user, "null").andExpect(status().isNotFound());
        create(actuator, 999999, "null").andExpect(status().isNotFound());
    }

    @Test
    void lifecycle_pendingToSentToAcknowledged() throws Exception {
        long id = createOne();

        changeStatus(id, "{\"status\":\"ACKNOWLEDGED\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        changeStatus(id, "{\"status\":\"SENT\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT")).andExpect(jsonPath("$.sentAt").value(notNullValue()));
        changeStatus(id, "{\"status\":\"ACKNOWLEDGED\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.acknowledgedAt").value(notNullValue()));
        changeStatus(id, "{\"status\":\"FAILED\",\"errorMessage\":\"x\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
    }

    @Test
    void failing_requiresAReason_andNothingGoesBackToPending() throws Exception {
        long id = createOne();

        changeStatus(id, "{\"status\":\"FAILED\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERROR_MESSAGE_REQUIRED"));
        changeStatus(id, "{\"status\":\"PENDING\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        changeStatus(id, "{\"status\":\"FAILED\",\"errorMessage\":\"Broker down\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorMessage").value("Broker down"));
    }

    @Test
    void list_filtersByDeviceAndStatus_newestFirst() throws Exception {
        long first = createOne();
        long second = createOne();
        changeStatus(first, "{\"status\":\"SENT\"}");

        mockMvc.perform(get("/api/commands")).andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value((int) second));
        mockMvc.perform(get("/api/commands").param("status", "SENT"))
                .andExpect(jsonPath("$.content", hasSize(1))).andExpect(jsonPath("$.content[0].id").value((int) first));
        mockMvc.perform(get("/api/commands").param("deviceId", String.valueOf(retired)))
                .andExpect(jsonPath("$.content", hasSize(0)));
        mockMvc.perform(get("/api/commands/999999")).andExpect(status().isNotFound());
    }
}
