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
class MaintenanceApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    private long teacher;
    private long technician;
    private long inactiveUser;
    private long room;
    private long otherRoom;
    private long device;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbc);
        teacher = insertUser("t@uam.edu.ni", "TEACHER", true);
        technician = insertUser("x@uam.edu.ni", "TECHNICIAN", true);
        inactiveUser = insertUser("i@uam.edu.ni", "TEACHER", false);
        long building = jdbc.queryForObject(
                "INSERT INTO building (name, address) VALUES ('B', 'Campus') RETURNING id", Long.class);
        room = insertRoom(building, "A-1");
        otherRoom = insertRoom(building, "A-2");
        device = jdbc.queryForObject("INSERT INTO device (classroom_id, type, name, status) "
                + "VALUES (?, 'ACTUATOR', 'AC', 'ONLINE') RETURNING id", Long.class, room);
    }

    @AfterEach
    void tearDown() {
        DbCleaner.clean(jdbc);
    }

    private long insertUser(String email, String role, boolean active) {
        return jdbc.queryForObject("INSERT INTO app_user (name, email, password_hash, role, active) "
                + "VALUES ('U-' || ?, ?, 'h', ?, ?) RETURNING id", Long.class, role, email, role, active);
    }

    private long insertRoom(long building, String code) {
        return jdbc.queryForObject("INSERT INTO classroom (building_id, code, floor, capacity) "
                + "VALUES (?, ?, 1, 30) RETURNING id", Long.class, building, code);
    }

    private ResultActions create(long classroom, String deviceId, long createdBy, String extra) throws Exception {
        return mockMvc.perform(post("/api/maintenance-requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"classroomId\":%d,\"deviceId\":%s,\"createdBy\":%d,\"title\":\"AC roto\"%s}"
                        .formatted(classroom, deviceId, createdBy, extra)));
    }

    private long createOne() throws Exception {
        create(room, "null", teacher, "").andExpect(status().isCreated());
        return jdbc.queryForObject("SELECT max(id) FROM maintenance_request", Long.class);
    }

    @Test
    void create_startsOpenWithMediumPriority_andNamesTheParties() throws Exception {
        create(room, String.valueOf(device), teacher, ",\"description\":\"No enfria\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.classroomCode").value("A-1"))
                .andExpect(jsonPath("$.deviceName").value("AC"))
                .andExpect(jsonPath("$.createdByName").value("U-TEACHER"))
                .andExpect(jsonPath("$.assignedTo").value(nullValue()))
                .andExpect(jsonPath("$.resolvedAt").value(nullValue()))
                .andExpect(jsonPath("$.updatedAt").value(notNullValue()));
    }

    @Test
    void create_rejectsInactiveUser_andDeviceFromAnotherClassroom() throws Exception {
        create(room, "null", inactiveUser, "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("USER_INACTIVE"));
        create(otherRoom, String.valueOf(device), teacher, "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DEVICE_NOT_IN_CLASSROOM"));
        create(999999, "null", teacher, "").andExpect(status().isNotFound());
    }

    @Test
    void assign_requiresAnActiveTechnician_andMovesOpenToInProgress() throws Exception {
        long id = createOne();

        mockMvc.perform(patch("/api/maintenance-requests/" + id + "/assign")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"technicianId\":" + teacher + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TECHNICIAN_REQUIRED"));

        mockMvc.perform(patch("/api/maintenance-requests/" + id + "/assign")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"technicianId\":" + technician + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedTo").value((int) technician))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void status_resolvedSetsResolvedAt_andReopeningClearsIt() throws Exception {
        long id = createOne();

        mockMvc.perform(patch("/api/maintenance-requests/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resolvedAt").value(notNullValue()));
        mockMvc.perform(patch("/api/maintenance-requests/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resolvedAt").value(nullValue()));
        mockMvc.perform(patch("/api/maintenance-requests/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"NOPE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_filtersByStatusAssigneeAndClassroom() throws Exception {
        long first = createOne();
        create(otherRoom, "null", teacher, "").andExpect(status().isCreated());
        mockMvc.perform(patch("/api/maintenance-requests/" + first + "/assign")
                .contentType(MediaType.APPLICATION_JSON).content("{\"technicianId\":" + technician + "}"));

        mockMvc.perform(get("/api/maintenance-requests")).andExpect(jsonPath("$.content", hasSize(2)));
        mockMvc.perform(get("/api/maintenance-requests").param("status", "OPEN"))
                .andExpect(jsonPath("$.content", hasSize(1)));
        mockMvc.perform(get("/api/maintenance-requests").param("assignedTo", String.valueOf(technician)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value((int) first));
        mockMvc.perform(get("/api/maintenance-requests").param("classroomId", String.valueOf(otherRoom)))
                .andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    void validation_andNotFound() throws Exception {
        mockMvc.perform(post("/api/maintenance-requests").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists());
        mockMvc.perform(get("/api/maintenance-requests/999999")).andExpect(status().isNotFound());
    }
}
