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
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class AlertApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    private long user;
    private long inactiveUser;
    private long device;
    private long otherDevice;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbc);
        user = insertUser("a@uam.edu.ni", true);
        inactiveUser = insertUser("i@uam.edu.ni", false);
        long building = jdbc.queryForObject(
                "INSERT INTO building (name, address) VALUES ('B', 'Campus') RETURNING id", Long.class);
        long room = jdbc.queryForObject("INSERT INTO classroom (building_id, code, floor, capacity) "
                + "VALUES (?, 'A-1', 1, 30) RETURNING id", Long.class, building);
        device = insertDevice(room, "T1");
        otherDevice = insertDevice(room, "T2");
    }

    @AfterEach
    void tearDown() {
        DbCleaner.clean(jdbc);
    }

    private long insertUser(String email, boolean active) {
        return jdbc.queryForObject("INSERT INTO app_user (name, email, password_hash, role, active) "
                + "VALUES ('Ana', ?, 'h', 'ADMIN', ?) RETURNING id", Long.class, email, active);
    }

    private long insertDevice(long room, String name) {
        return jdbc.queryForObject("INSERT INTO device (classroom_id, type, name, status) "
                + "VALUES (?, 'TEMPERATURE', ?, 'ONLINE') RETURNING id", Long.class, room, name);
    }

    private ResultActions createRule(String metric, String deviceId, String operator, double threshold, long createdBy)
            throws Exception {
        return mockMvc.perform(post("/api/alert-rules").contentType(MediaType.APPLICATION_JSON).content(
                ("{\"name\":\"Regla\",\"metric\":\"%s\",\"deviceId\":%s,\"operator\":\"%s\",\"threshold\":%s,"
                        + "\"severity\":\"HIGH\",\"createdBy\":%d}")
                        .formatted(metric, deviceId, operator, threshold, createdBy)));
    }

    private void reading(long deviceId, String metric, double value) throws Exception {
        mockMvc.perform(post("/api/devices/" + deviceId + "/readings").contentType(MediaType.APPLICATION_JSON)
                .content("{\"metric\":\"%s\",\"value\":%s,\"unit\":\"x\"}".formatted(metric, value)))
                .andExpect(status().isCreated());
    }

    private int alertCount() {
        return jdbc.queryForObject("SELECT count(*) FROM alert", Integer.class);
    }

    @Test
    void createRule_validatesMetricUserAndDevice() throws Exception {
        createRule("temperature", "null", "GT", 30, user).andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.severity").value("HIGH"))
                .andExpect(jsonPath("$.deviceId").value(org.hamcrest.Matchers.nullValue()));
        createRule("nope", "null", "GT", 30, user).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNKNOWN_METRIC"));
        createRule("temperature", "null", "GT", 30, inactiveUser).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("USER_INACTIVE"));
        createRule("temperature", "999999", "GT", 30, user).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/alert-rules").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.operator").exists());
    }

    @Test
    void everyOperator_triggersOnlyWhenTheThresholdCondition_isMet() throws Exception {
        createRule("temperature", "null", "GT", 30, user);
        createRule("humidity", "null", "GTE", 80, user);
        createRule("light", "null", "LT", 100, user);
        createRule("occupancy", "null", "LTE", 5, user);

        reading(device, "temperature", 30);   // GT 30: equal is not enough
        reading(device, "humidity", 79);      // GTE 80: below
        reading(device, "light", 100);        // LT 100: equal is not enough
        reading(device, "occupancy", 6);      // LTE 5: above
        assertThat(alertCount()).isZero();

        reading(device, "temperature", 30.5);
        reading(device, "humidity", 80);
        reading(device, "light", 99);
        reading(device, "occupancy", 5);
        assertThat(alertCount()).isEqualTo(4);
    }

    @Test
    void globalRuleAppliesToAnyDevice_deviceRuleOnlyToItsDevice() throws Exception {
        createRule("temperature", String.valueOf(device), "GT", 30, user);

        reading(otherDevice, "temperature", 40);
        assertThat(alertCount()).isZero();
        reading(device, "temperature", 40);
        assertThat(alertCount()).isEqualTo(1);

        createRule("temperature", "null", "GT", 35, user);
        reading(otherDevice, "temperature", 40);
        assertThat(alertCount()).isEqualTo(2);
    }

    @Test
    void anOpenAlertIsNotDuplicated_untilItIsResolved() throws Exception {
        createRule("temperature", "null", "GT", 30, user);

        reading(device, "temperature", 35);
        reading(device, "temperature", 36);
        assertThat(alertCount()).isEqualTo(1);

        long id = jdbc.queryForObject("SELECT id FROM alert", Long.class);
        mockMvc.perform(patch("/api/alerts/" + id + "/resolve")).andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedAt").value(notNullValue()));
        reading(device, "temperature", 37);
        assertThat(alertCount()).isEqualTo(2);
    }

    @Test
    void disabledRule_raisesNothing() throws Exception {
        createRule("temperature", "null", "GT", 30, user);
        long rule = jdbc.queryForObject("SELECT id FROM alert_rule", Long.class);
        mockMvc.perform(patch("/api/alert-rules/" + rule + "/active").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\": false}")).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));

        reading(device, "temperature", 50);
        assertThat(alertCount()).isZero();
    }

    @Test
    void acknowledgeAndResolve_trackWhoAndWhen_andCannotRepeat() throws Exception {
        createRule("temperature", "null", "GT", 30, user);
        reading(device, "temperature", 45);
        long id = jdbc.queryForObject("SELECT id FROM alert", Long.class);

        mockMvc.perform(patch("/api/alerts/" + id + "/acknowledge").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + inactiveUser + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("USER_INACTIVE"));
        mockMvc.perform(patch("/api/alerts/" + id + "/acknowledge").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + user + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.acknowledgedByName").value("Ana"))
                .andExpect(jsonPath("$.observedValue").value(45.0))
                .andExpect(jsonPath("$.deviceName").value("T1"))
                .andExpect(jsonPath("$.ruleName").value("Regla"));
        mockMvc.perform(patch("/api/alerts/" + id + "/acknowledge").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + user + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ALREADY_ACKNOWLEDGED"));
        mockMvc.perform(patch("/api/alerts/" + id + "/resolve")).andExpect(status().isOk());
        mockMvc.perform(patch("/api/alerts/" + id + "/resolve")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ALREADY_RESOLVED"));
        mockMvc.perform(patch("/api/alerts/999999/resolve")).andExpect(status().isNotFound());
    }

    @Test
    void list_filtersOpenAlertsAndDevice() throws Exception {
        createRule("temperature", "null", "GT", 30, user);
        reading(device, "temperature", 40);
        reading(otherDevice, "temperature", 41);
        long first = jdbc.queryForObject("SELECT min(id) FROM alert", Long.class);
        mockMvc.perform(patch("/api/alerts/" + first + "/resolve"));

        mockMvc.perform(get("/api/alerts")).andExpect(jsonPath("$.content", hasSize(2)));
        mockMvc.perform(get("/api/alerts").param("open", "true")).andExpect(jsonPath("$.content", hasSize(1)));
        mockMvc.perform(get("/api/alerts").param("open", "false")).andExpect(jsonPath("$.content", hasSize(1)));
        mockMvc.perform(get("/api/alerts").param("deviceId", String.valueOf(device)))
                .andExpect(jsonPath("$.content", hasSize(1)));
        mockMvc.perform(get("/api/alert-rules")).andExpect(jsonPath("$.content", hasSize(1)));
    }
}
