package ni.edu.uam.iotaulas;

import ni.edu.uam.iotaulas.maintenance.AuditRetentionService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class DashboardAuditApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AuditRetentionService retention;

    private long user;
    private long room;
    private long device;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbc);
        user = jdbc.queryForObject("INSERT INTO app_user (name, email, password_hash, role) "
                + "VALUES ('Ana', 'a@uam.edu.ni', 'h', 'ADMIN') RETURNING id", Long.class);
        long building = jdbc.queryForObject(
                "INSERT INTO building (name, address) VALUES ('B', 'Campus') RETURNING id", Long.class);
        room = jdbc.queryForObject("INSERT INTO classroom (building_id, code, floor, capacity) "
                + "VALUES (?, 'A-1', 1, 30) RETURNING id", Long.class, building);
        device = jdbc.queryForObject("INSERT INTO device (classroom_id, type, name, status) "
                + "VALUES (?, 'TEMPERATURE', 'T1', 'ONLINE') RETURNING id", Long.class, room);
    }

    @AfterEach
    void tearDown() {
        DbCleaner.clean(jdbc);
    }

    @Test
    void dashboard_summarisesTheCampus() throws Exception {
        // An ONLINE device that never reported counts as "without signal".
        jdbc.update("INSERT INTO device (classroom_id, type, name, status, last_seen_at) "
                + "VALUES (?, 'LIGHT', 'L1', 'ONLINE', now())", room);
        jdbc.update("INSERT INTO device (classroom_id, type, name, status) VALUES (?, 'HUMIDITY', 'H1', 'OFFLINE')", room);
        jdbc.update("INSERT INTO maintenance_request (classroom_id, created_by, title, status, priority, created_at) "
                + "VALUES (?, ?, 'x', 'OPEN', 'LOW', now()), (?, ?, 'y', 'CLOSED', 'LOW', now())", room, user, room, user);

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buildings").value(1))
                .andExpect(jsonPath("$.classrooms").value(1))
                .andExpect(jsonPath("$.devices").value(3))
                .andExpect(jsonPath("$.devicesByStatus.ONLINE").value(2))
                .andExpect(jsonPath("$.devicesByStatus.OFFLINE").value(1))
                .andExpect(jsonPath("$.devicesByStatus.RETIRED").value(0))
                .andExpect(jsonPath("$.staleDevices").value(1))
                .andExpect(jsonPath("$.openMaintenanceRequests").value(1))
                .andExpect(jsonPath("$.openAlerts").value(0))
                .andExpect(jsonPath("$.pendingCommands").value(0))
                .andExpect(jsonPath("$.activeUsers").value(1));
    }

    @Test
    void latest_returnsTheCurrentValuePerMetric_withDisplayNameAndUnit() throws Exception {
        for (String body : new String[] {"{\"metric\":\"temperature\",\"value\":21,\"unit\":\"C\"}",
                "{\"metric\":\"temperature\",\"value\":23,\"unit\":\"C\"}",
                "{\"metric\":\"humidity\",\"value\":55}"}) {
            mockMvc.perform(post("/api/devices/" + device + "/readings")
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/devices/" + device + "/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].metric").value("humidity"))
                .andExpect(jsonPath("$[0].displayName").value("Humedad"))
                .andExpect(jsonPath("$[0].unit").value("%"))      // falls back to the catalog unit
                .andExpect(jsonPath("$[1].metric").value("temperature"))
                .andExpect(jsonPath("$[1].value").value(23.0))
                .andExpect(jsonPath("$[1].unit").value("C"));
        mockMvc.perform(get("/api/devices/999999/latest")).andExpect(status().isNotFound());
    }

    @Test
    void deviceStatus_canBeChanged_includingRetired_andIsAudited() throws Exception {
        mockMvc.perform(patch("/api/devices/" + device + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RETIRED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RETIRED"));
        mockMvc.perform(patch("/api/devices/" + device + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"BROKEN\"}")).andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/devices/999999/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ONLINE\"}")).andExpect(status().isNotFound());

        mockMvc.perform(get("/api/audit-log").param("entityType", "device"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].action").value("DEVICE_STATUS_CHANGED"))
                .andExpect(jsonPath("$.content[0].detail.status").value("RETIRED"));
    }

    @Test
    void devices_canBeListedPerClassroom() throws Exception {
        long building = jdbc.queryForObject("SELECT building_id FROM classroom WHERE id = ?", Long.class, room);
        long other = jdbc.queryForObject("INSERT INTO classroom (building_id, code, floor, capacity) "
                + "VALUES (?, 'A-2', 1, 30) RETURNING id", Long.class, building);
        jdbc.update("INSERT INTO device (classroom_id, type, name, status) VALUES (?, 'LIGHT', 'L9', 'ONLINE')", other);

        mockMvc.perform(get("/api/devices")).andExpect(jsonPath("$.content", hasSize(2)));
        mockMvc.perform(get("/api/devices").param("classroomId", String.valueOf(other)))
                .andExpect(jsonPath("$.content", hasSize(1))).andExpect(jsonPath("$.content[0].name").value("L9"));
    }

    @Test
    void auditLog_isNewestFirst_filterable_andPaged() throws Exception {
        jdbc.update("INSERT INTO audit_log (action, entity_type, created_at) VALUES "
                + "('A', 'command', now() - interval '2 hours'), ('B', 'device', now() - interval '1 hour'), "
                + "('C', 'command', now())");

        mockMvc.perform(get("/api/audit-log")).andExpect(jsonPath("$.content[0].action").value("C"))
                .andExpect(jsonPath("$.totalElements").value(3));
        mockMvc.perform(get("/api/audit-log").param("entityType", "command"))
                .andExpect(jsonPath("$.content", hasSize(2)));
        mockMvc.perform(get("/api/audit-log").param("size", "1").param("page", "2"))
                .andExpect(jsonPath("$.content[0].action").value("A")).andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void retention_deletesOnlyRowsOlderThanTheWindow() {
        jdbc.update("INSERT INTO audit_log (action, entity_type, created_at) VALUES "
                + "('old', 'x', now() - interval '400 days'), ('recent', 'x', now() - interval '364 days')");

        assertThat(retention.purge()).isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT action FROM audit_log", String.class)).containsExactly("recent");
    }
}
