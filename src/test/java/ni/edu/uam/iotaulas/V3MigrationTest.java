package ni.edu.uam.iotaulas;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Timestamp;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Applies V1+V2, inserts legacy (non-partitioned) readings, then applies V3 and checks nothing was lost.
 * Uses its own container so it can stop the migration at version 2.
 */
class V3MigrationTest {

    @Test
    void v3_preservesLegacyReadings_andBackfillsDerivedTables() {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16")) {
            postgres.start();
            DriverManagerDataSource dataSource = new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            Flyway.configure().dataSource(dataSource).target("2").load().migrate();

            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            long building = jdbc.queryForObject(
                    "INSERT INTO building (name, address) VALUES ('B', 'Campus') RETURNING id", Long.class);
            long classroom = jdbc.queryForObject(
                    "INSERT INTO classroom (building_id, code, floor, capacity) VALUES (?, 'C-1', 1, 30) RETURNING id",
                    Long.class, building);
            long device = jdbc.queryForObject(
                    "INSERT INTO device (classroom_id, type, name, status) VALUES (?, 'TEMPERATURE', 'S1', 'ONLINE') RETURNING id",
                    Long.class, classroom);
            for (String[] row : new String[][] {
                    {"2024-05-10T10:15:00Z", "20"}, {"2024-05-10T10:45:00Z", "24"}, {"2024-06-01T00:00:00Z", "22"}}) {
                jdbc.update("INSERT INTO reading (device_id, metric, reading_value, unit, recorded_at) "
                        + "VALUES (?, 'temperature', ?, 'C', ?::timestamptz)", device, Double.parseDouble(row[1]), row[0]);
            }
            long maxLegacyId = jdbc.queryForObject("SELECT max(id) FROM reading", Long.class);

            Flyway.configure().dataSource(dataSource).load().migrate();

            assertThat(jdbc.queryForObject("SELECT count(*) FROM reading", Integer.class)).isEqualTo(3);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM reading_default", Integer.class)).isZero();
            assertThat(jdbc.queryForObject(
                    "SELECT tableoid::regclass::text FROM reading WHERE recorded_at = '2024-05-10T10:15:00Z'",
                    String.class)).isEqualTo("reading_2024_05");
            assertThat(jdbc.queryForObject(
                    "SELECT tableoid::regclass::text FROM reading WHERE recorded_at = '2024-06-01T00:00:00Z'",
                    String.class)).isEqualTo("reading_2024_06");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM reading WHERE received_at IS NULL", Integer.class))
                    .isZero();

            // The identity continues after the legacy max id.
            long newId = jdbc.queryForObject("INSERT INTO reading (device_id, metric, reading_value, recorded_at) "
                    + "VALUES (?, 'temperature', 1, now()) RETURNING id", Long.class, device);
            assertThat(newId).isGreaterThan(maxLegacyId);

            // Backfill: newest value per device+metric and a closed-hour aggregate.
            assertThat(jdbc.queryForObject("SELECT reading_value FROM reading_latest WHERE device_id = ?",
                    Double.class, device)).isEqualTo(22.0);
            assertThat(jdbc.queryForObject("SELECT recorded_at FROM reading_latest WHERE device_id = ?",
                    Timestamp.class, device).toInstant()).isEqualTo(Instant.parse("2024-06-01T00:00:00Z"));
            assertThat(jdbc.queryForMap("SELECT avg_value, min_value, max_value, samples FROM reading_hourly "
                    + "WHERE bucket_start = '2024-05-10T10:00:00Z'"))
                    .containsEntry("avg_value", 22.0).containsEntry("min_value", 20.0)
                    .containsEntry("max_value", 24.0).containsEntry("samples", 2);
        }
    }
}
