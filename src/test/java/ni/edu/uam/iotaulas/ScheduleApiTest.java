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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class ScheduleApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    private long teacher;
    private long technician;
    private long inactiveTeacher;
    private long room;
    private long otherRoom;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbc);
        teacher = insertUser("t@uam.edu.ni", "TEACHER", true);
        technician = insertUser("x@uam.edu.ni", "TECHNICIAN", true);
        inactiveTeacher = insertUser("i@uam.edu.ni", "TEACHER", false);
        long building = jdbc.queryForObject(
                "INSERT INTO building (name, address) VALUES ('B', 'Campus') RETURNING id", Long.class);
        room = insertRoom(building, "A-1");
        otherRoom = insertRoom(building, "A-2");
    }

    @AfterEach
    void tearDown() {
        DbCleaner.clean(jdbc);
    }

    private long insertUser(String email, String role, boolean active) {
        return jdbc.queryForObject("INSERT INTO app_user (name, email, password_hash, role, active) "
                + "VALUES ('U', ?, 'h', ?, ?) RETURNING id", Long.class, email, role, active);
    }

    private long insertRoom(long building, String code) {
        return jdbc.queryForObject("INSERT INTO classroom (building_id, code, floor, capacity) "
                + "VALUES (?, ?, 1, 30) RETURNING id", Long.class, building, code);
    }

    private org.springframework.test.web.servlet.ResultActions createSchedule(long classroom, long teacherId, String day,
                                                                      String from, String to) throws Exception {
        return mockMvc.perform(post("/api/schedules").contentType(MediaType.APPLICATION_JSON).content(
                "{\"classroomId\":%d,\"teacherId\":%d,\"courseName\":\"Redes\",\"dayOfWeek\":\"%s\",\"startTime\":\"%s\",\"endTime\":\"%s\"}"
                        .formatted(classroom, teacherId, day, from, to)));
    }

    @Test
    void validSchedule_returns201_withClassroomAndTeacherNames() throws Exception {
        createSchedule(room, teacher, "MONDAY", "09:00", "11:00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.classroomCode").value("A-1"))
                .andExpect(jsonPath("$.teacherName").value("U"))
                .andExpect(jsonPath("$.courseName").value("Redes"))
                .andExpect(jsonPath("$.dayOfWeek").value("MONDAY"))
                .andExpect(jsonPath("$.startTime").value("09:00:00"));
    }

    @Test
    void teacherMustBeAnActiveTeacher() throws Exception {
        createSchedule(room, technician, "MONDAY", "09:00", "10:00")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TEACHER_REQUIRED"));
        createSchedule(room, inactiveTeacher, "MONDAY", "09:00", "10:00")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TEACHER_REQUIRED"));
    }

    @Test
    void endMustBeAfterStart_andUnknownReferencesReturn404() throws Exception {
        createSchedule(room, teacher, "MONDAY", "10:00", "10:00")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TIME_RANGE"));
        createSchedule(999999, teacher, "MONDAY", "09:00", "10:00").andExpect(status().isNotFound());
        createSchedule(room, 999999, "MONDAY", "09:00", "10:00").andExpect(status().isNotFound());
    }

    @Test
    void overlappingBlock_returns409_butAdjacentOtherRoomAndOtherDayAreAccepted() throws Exception {
        createSchedule(room, teacher, "MONDAY", "09:00", "11:00").andExpect(status().isCreated());

        createSchedule(room, teacher, "MONDAY", "10:00", "12:00").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        createSchedule(room, teacher, "MONDAY", "11:00", "12:00").andExpect(status().isCreated());
        createSchedule(otherRoom, teacher, "MONDAY", "09:00", "11:00").andExpect(status().isCreated());
        createSchedule(room, teacher, "TUESDAY", "09:00", "11:00").andExpect(status().isCreated());
    }

    @Test
    void list_filtersByClassroomAndTeacher_andDeleteRemovesTheBlock() throws Exception {
        createSchedule(room, teacher, "MONDAY", "09:00", "10:00").andExpect(status().isCreated());
        createSchedule(otherRoom, teacher, "MONDAY", "09:00", "10:00").andExpect(status().isCreated());

        mockMvc.perform(get("/api/schedules")).andExpect(jsonPath("$.content", hasSize(2)));
        mockMvc.perform(get("/api/schedules").param("classroomId", String.valueOf(room)))
                .andExpect(jsonPath("$.content", hasSize(1)));
        mockMvc.perform(get("/api/schedules").param("teacherId", String.valueOf(technician)))
                .andExpect(jsonPath("$.content", hasSize(0)));

        long id = jdbc.queryForObject("SELECT id FROM schedule WHERE classroom_id = ?", Long.class, room);
        mockMvc.perform(delete("/api/schedules/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/schedules/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/schedules/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void missingFields_return400() throws Exception {
        mockMvc.perform(post("/api/schedules").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.classroomId").exists())
                .andExpect(jsonPath("$.errors.dayOfWeek").exists());
    }
}
