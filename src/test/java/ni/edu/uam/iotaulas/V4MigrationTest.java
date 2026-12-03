package ni.edu.uam.iotaulas;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Applies V1-V3, inserts legacy rows, then applies V4. Uses its own container so it can stop at version 3.
 */
class V4MigrationTest {

    private record Fixture(JdbcTemplate jdbc, DriverManagerDataSource dataSource, long classroom, long device,
                           long user) {
    }

    private static Fixture migrateToV3(PostgreSQLContainer postgres) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        Flyway.configure().dataSource(dataSource).target("3").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        long user = jdbc.queryForObject("INSERT INTO app_user (name, email, password_hash, role) "
                + "VALUES ('Ana', 'ana@uam.edu.ni', 'h', 'TEACHER') RETURNING id", Long.class);
        long building = jdbc.queryForObject(
                "INSERT INTO building (name, address) VALUES ('B', 'Campus') RETURNING id", Long.class);
        long classroom = jdbc.queryForObject(
                "INSERT INTO classroom (building_id, code, floor, capacity) VALUES (?, 'C-1', 1, 30) RETURNING id",
                Long.class, building);
        long device = jdbc.queryForObject("INSERT INTO device (classroom_id, type, name, status) "
                + "VALUES (?, 'ACTUATOR', 'AC', 'ONLINE') RETURNING id", Long.class, classroom);
        return new Fixture(jdbc, dataSource, classroom, device, user);
    }

    @Test
    void v4_convertsLegacyPayloads_andKeepsExistingRows() {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16")) {
            postgres.start();
            Fixture f = migrateToV3(postgres);
            for (String payload : new String[] {"{\"a\": 1}", "TURN_ON", null}) {
                f.jdbc().update("INSERT INTO command (device_id, issued_by, type, payload, status, issued_at) "
                        + "VALUES (?, ?, 'T', ?, 'PENDING', now())", f.device(), f.user(), payload);
            }
            f.jdbc().update("INSERT INTO maintenance_request (classroom_id, created_by, title, status, priority, created_at) "
                    + "VALUES (?, ?, 'Leak', 'OPEN', 'LOW', '2026-01-02T03:04:05Z')", f.classroom(), f.user());
            f.jdbc().update("INSERT INTO schedule (classroom_id, teacher_id, day_of_week, start_time, end_time) "
                    + "VALUES (?, ?, 'MONDAY', '09:00', '10:00')", f.classroom(), f.user());

            Flyway.configure().dataSource(f.dataSource()).load().migrate();

            // Valid JSON stays JSON; free text is preserved as a JSON string; NULL stays NULL.
            List<Map<String, Object>> payloads = f.jdbc().queryForList(
                    "SELECT jsonb_typeof(payload) AS kind, payload::text AS text FROM command ORDER BY id");
            assertThat(payloads.get(0)).containsEntry("kind", "object").containsEntry("text", "{\"a\": 1}");
            assertThat(payloads.get(1)).containsEntry("kind", "string").containsEntry("text", "\"TURN_ON\"");
            assertThat(payloads.get(2).get("kind")).isNull();

            // Existing maintenance rows get updated_at = created_at, not the migration time.
            assertThat(f.jdbc().queryForObject(
                    "SELECT count(*) FROM maintenance_request WHERE updated_at = created_at", Integer.class))
                    .isEqualTo(1);
            assertThat(f.jdbc().queryForObject("SELECT count(*) FROM schedule", Integer.class)).isEqualTo(1);
        }
    }

    @Test
    void v4_failsOnPurposeWhenLegacySchedulesOverlap() {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16")) {
            postgres.start();
            Fixture f = migrateToV3(postgres);
            for (String[] block : new String[][] {{"09:00", "11:00"}, {"10:00", "12:00"}}) {
                f.jdbc().update("INSERT INTO schedule (classroom_id, teacher_id, day_of_week, start_time, end_time) "
                        + "VALUES (?, ?, 'MONDAY', ?::time, ?::time)", f.classroom(), f.user(), block[0], block[1]);
            }

            assertThatThrownBy(() -> Flyway.configure().dataSource(f.dataSource()).load().migrate())
                    .isInstanceOf(FlywayException.class);
        }
    }
}
