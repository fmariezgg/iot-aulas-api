package ni.edu.uam.iotaulas;

import ni.edu.uam.iotaulas.exception.GlobalExceptionHandler;
import ni.edu.uam.iotaulas.model.Alert;
import ni.edu.uam.iotaulas.model.AlertOperator;
import ni.edu.uam.iotaulas.model.AlertRule;
import ni.edu.uam.iotaulas.model.AlertSeverity;
import ni.edu.uam.iotaulas.model.AppUser;
import ni.edu.uam.iotaulas.model.AuditLog;
import ni.edu.uam.iotaulas.model.Building;
import ni.edu.uam.iotaulas.model.Classroom;
import ni.edu.uam.iotaulas.model.Command;
import ni.edu.uam.iotaulas.model.CommandStatus;
import ni.edu.uam.iotaulas.model.Device;
import ni.edu.uam.iotaulas.model.DeviceStatus;
import ni.edu.uam.iotaulas.model.DeviceType;
import ni.edu.uam.iotaulas.model.MaintenanceRequest;
import ni.edu.uam.iotaulas.model.RequestPriority;
import ni.edu.uam.iotaulas.model.RequestStatus;
import ni.edu.uam.iotaulas.model.Role;
import ni.edu.uam.iotaulas.model.Schedule;
import ni.edu.uam.iotaulas.repository.AlertRepository;
import ni.edu.uam.iotaulas.repository.AlertRuleRepository;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import ni.edu.uam.iotaulas.repository.AuditLogRepository;
import ni.edu.uam.iotaulas.repository.BuildingRepository;
import ni.edu.uam.iotaulas.repository.ClassroomRepository;
import ni.edu.uam.iotaulas.repository.CommandRepository;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import ni.edu.uam.iotaulas.repository.MaintenanceRequestRepository;
import ni.edu.uam.iotaulas.repository.ScheduleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies, against real PostgreSQL, the schema and rules added by V4: schedule exclusion, command
 * lifecycle with JSONB, maintenance resolution rule, alerts and audit log.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
class RoadmapSchemaTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private AppUserRepository users;
    @Autowired private BuildingRepository buildings;
    @Autowired private ClassroomRepository classrooms;
    @Autowired private DeviceRepository devices;
    @Autowired private ScheduleRepository schedules;
    @Autowired private CommandRepository commands;
    @Autowired private MaintenanceRequestRepository requests;
    @Autowired private AlertRuleRepository rules;
    @Autowired private AlertRepository alerts;
    @Autowired private AuditLogRepository auditLogs;

    private AppUser teacher;
    private Classroom room;
    private Classroom otherRoom;
    private Device device;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        teacher = users.save(new AppUser("Ana", "ana@uam.edu.ni", "hash", Role.TEACHER));
        Building building = buildings.save(new Building("Building A", "Main Campus"));
        room = classrooms.save(new Classroom(building, "A-101", 1, 30));
        otherRoom = classrooms.save(new Classroom(building, "A-102", 1, 30));
        device = devices.save(new Device(room, DeviceType.ACTUATOR, "AC-1", "uam/a101/ac1", DeviceStatus.ONLINE));
    }

    @AfterEach
    void cleanDatabase() {
        // Children first; metric_type is seeded by Flyway and is never deleted.
        jdbc.update("DELETE FROM alert");
        jdbc.update("DELETE FROM alert_rule");
        jdbc.update("DELETE FROM audit_log");
        jdbc.update("DELETE FROM command");
        jdbc.update("DELETE FROM maintenance_request");
        jdbc.update("DELETE FROM schedule");
        jdbc.update("DELETE FROM device");
        jdbc.update("DELETE FROM classroom");
        jdbc.update("DELETE FROM building");
        jdbc.update("DELETE FROM app_user");
    }

    private Schedule block(Classroom classroom, DayOfWeek day, String from, String to) {
        return new Schedule(classroom, teacher, "Networks", day, LocalTime.parse(from), LocalTime.parse(to));
    }

    // ---------------------------------------------------------------- schedule

    @Test
    void schedule_overlappingBlock_isRejectedAndMappedTo409() {
        schedules.saveAndFlush(block(room, DayOfWeek.MONDAY, "09:00", "11:00"));

        assertThatThrownBy(() -> schedules.saveAndFlush(block(room, DayOfWeek.MONDAY, "08:00", "10:00")))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class, ex -> {
                    assertThat(sqlState(ex)).isEqualTo("23P01");
                    ProblemDetail problem = new GlobalExceptionHandler().handleDataIntegrity(ex);
                    assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
                    assertThat(problem.getDetail()).doesNotContainIgnoringCase("schedule");
                });
    }

    @Test
    void schedule_adjacentBlocksAndOtherRoomOrDay_areAccepted() {
        schedules.saveAndFlush(block(room, DayOfWeek.MONDAY, "09:00", "11:00"));

        schedules.saveAndFlush(block(room, DayOfWeek.MONDAY, "11:00", "12:00"));      // touches the end: allowed
        schedules.saveAndFlush(block(room, DayOfWeek.MONDAY, "08:00", "09:00"));      // touches the start: allowed
        schedules.saveAndFlush(block(otherRoom, DayOfWeek.MONDAY, "09:00", "11:00")); // another classroom
        schedules.saveAndFlush(block(room, DayOfWeek.TUESDAY, "09:00", "11:00"));     // another day

        assertThat(schedules.count()).isEqualTo(5);
    }

    @Test
    void schedule_endNotAfterStart_isRejectedByCheck() {
        assertThatThrownBy(() -> schedules.saveAndFlush(block(room, DayOfWeek.MONDAY, "10:00", "10:00")))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class,
                        ex -> assertThat(sqlState(ex)).isEqualTo("23514"));
    }

    @Test
    void schedule_courseNameIsOptionalAndPersisted() {
        Schedule withCourse = schedules.saveAndFlush(block(room, DayOfWeek.MONDAY, "09:00", "10:00"));
        Schedule without = schedules.saveAndFlush(
                new Schedule(room, teacher, DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(11, 0)));

        assertThat(schedules.findById(withCourse.getId()).orElseThrow().getCourseName()).isEqualTo("Networks");
        assertThat(schedules.findById(without.getId()).orElseThrow().getCourseName()).isNull();
    }

    // ----------------------------------------------------------------- command

    @Test
    void command_payloadIsStoredAsJsonObject_andLifecycleIsPersisted() {
        Command saved = commands.save(new Command(device, teacher, "SET_TEMPERATURE",
                "{\"temperature\": 22}", CommandStatus.PENDING, Instant.parse("2026-12-01T10:00:00Z")));

        assertThat(jdbc.queryForObject("SELECT jsonb_typeof(payload) FROM command WHERE id = ?",
                String.class, saved.getId())).isEqualTo("object");
        assertThat(jdbc.queryForObject("SELECT payload->>'temperature' FROM command WHERE id = ?",
                String.class, saved.getId())).isEqualTo("22");

        Command loaded = commands.findById(saved.getId()).orElseThrow();
        loaded.markSent(Instant.parse("2026-12-01T10:00:01Z"));
        commands.save(loaded);
        loaded = commands.findById(saved.getId()).orElseThrow();
        loaded.markAcknowledged(Instant.parse("2026-12-01T10:00:02Z"));
        commands.save(loaded);

        Command reloaded = commands.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(CommandStatus.ACKNOWLEDGED);
        assertThat(reloaded.getSentAt()).isEqualTo(Instant.parse("2026-12-01T10:00:01Z"));
        assertThat(reloaded.getAcknowledgedAt()).isEqualTo(Instant.parse("2026-12-01T10:00:02Z"));
    }

    @Test
    void command_failureKeepsTheReason_andInvalidStatusIsRejectedByCheck() {
        Command saved = commands.save(new Command(device, teacher, "TURN_ON", null,
                CommandStatus.PENDING, Instant.parse("2026-12-01T10:00:00Z")));
        Command loaded = commands.findById(saved.getId()).orElseThrow();
        loaded.markFailed("Broker unreachable");
        commands.save(loaded);

        Command reloaded = commands.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(CommandStatus.FAILED);
        assertThat(reloaded.getErrorMessage()).isEqualTo("Broker unreachable");
        assertThat(reloaded.getPayload()).isNull();

        assertThatThrownBy(() -> jdbc.update("UPDATE command SET status = 'BOGUS' WHERE id = ?", saved.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ------------------------------------------------------------- maintenance

    @Test
    void maintenance_resolvedAtFollowsStatus_andDatabaseEnforcesTheRule() {
        Instant created = Instant.parse("2026-12-01T08:00:00Z");
        MaintenanceRequest request = requests.save(new MaintenanceRequest(room, device, teacher, null,
                "AC broken", "No cold air", RequestStatus.OPEN, RequestPriority.HIGH, created));
        assertThat(request.getUpdatedAt()).isEqualTo(created);
        assertThat(request.getResolvedAt()).isNull();

        request.changeStatus(RequestStatus.RESOLVED, Instant.parse("2026-12-02T08:00:00Z"));
        requests.save(request);
        MaintenanceRequest resolved = requests.findById(request.getId()).orElseThrow();
        assertThat(resolved.getResolvedAt()).isEqualTo(Instant.parse("2026-12-02T08:00:00Z"));

        resolved.changeStatus(RequestStatus.IN_PROGRESS, Instant.parse("2026-12-03T08:00:00Z"));
        requests.save(resolved);
        MaintenanceRequest reopened = requests.findById(request.getId()).orElseThrow();
        assertThat(reopened.getResolvedAt()).isNull();
        assertThat(reopened.getUpdatedAt()).isEqualTo(Instant.parse("2026-12-03T08:00:00Z"));

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE maintenance_request SET resolved_at = now() WHERE id = ?", request.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ------------------------------------------------------------------ alerts

    @Test
    void alerts_globalRuleHasNoDevice_andAlertCanBeAcknowledgedAndResolved() {
        AlertRule global = rules.save(new AlertRule("Hot room", "temperature", null,
                AlertOperator.GT, 30.0, AlertSeverity.HIGH, teacher));
        AlertRule forDevice = rules.save(new AlertRule("Device rule", "temperature", device,
                AlertOperator.LTE, 5.0, AlertSeverity.LOW, teacher));
        assertThat(rules.findById(global.getId()).orElseThrow().getDevice()).isNull();
        assertThat(rules.findById(forDevice.getId()).orElseThrow().isActive()).isTrue();

        Alert alert = alerts.save(new Alert(global, device, 35.5, Instant.parse("2026-12-01T12:00:00Z")));
        Alert loaded = alerts.findById(alert.getId()).orElseThrow();
        loaded.acknowledge(teacher, Instant.parse("2026-12-01T12:05:00Z"));
        loaded.resolve(Instant.parse("2026-12-01T12:30:00Z"));
        alerts.save(loaded);

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM alert WHERE acknowledged_by IS NOT NULL AND resolved_at IS NOT NULL",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void alertRule_unknownMetricOrOperator_isRejectedByTheDatabase() {
        assertThatThrownBy(() -> rules.saveAndFlush(new AlertRule("Bad metric", "not_a_metric", null,
                AlertOperator.GT, 1.0, AlertSeverity.LOW, teacher)))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class,
                        ex -> assertThat(sqlState(ex)).isEqualTo("23503"));

        AlertRule rule = rules.save(new AlertRule("Ok", "humidity", null,
                AlertOperator.GT, 1.0, AlertSeverity.LOW, teacher));
        assertThatThrownBy(() -> jdbc.update("UPDATE alert_rule SET operator = 'EQ' WHERE id = ?", rule.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ------------------------------------------------------------------- audit

    @Test
    void auditLog_survivesUserDeletion_withUserCleared() {
        AppUser actor = users.save(new AppUser("Temp", "temp@uam.edu.ni", "hash", Role.ADMIN));
        AuditLog entry = auditLogs.save(new AuditLog(actor, "COMMAND_ISSUED", "command", 7L,
                "{\"type\": \"TURN_ON\"}", Instant.parse("2026-12-01T10:00:00Z")));

        users.deleteById(actor.getId());

        AuditLog kept = auditLogs.findById(entry.getId()).orElseThrow();
        assertThat(kept.getUser()).isNull();
        assertThat(kept.getAction()).isEqualTo("COMMAND_ISSUED");
        assertThat(jdbc.queryForObject("SELECT detail->>'type' FROM audit_log WHERE id = ?",
                String.class, entry.getId())).isEqualTo("TURN_ON");
    }

    private static String sqlState(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql) {
                return sql.getSQLState();
            }
        }
        return null;
    }
}
