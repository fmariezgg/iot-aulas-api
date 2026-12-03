package ni.edu.uam.iotaulas;

import ni.edu.uam.iotaulas.dto.ReadingRequest;
import ni.edu.uam.iotaulas.service.ReadingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ingestion keeps reading_latest and device.last_seen_at consistent with the raw readings.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
class ReadingIngestTest {

    @Autowired
    private ReadingService service;
    @Autowired
    private JdbcTemplate jdbc;

    private long deviceId;

    @BeforeEach
    void createDevice() {
        cleanDatabase();
        long building = jdbc.queryForObject(
                "INSERT INTO building (name, address) VALUES ('B', 'Campus') RETURNING id", Long.class);
        long classroom = jdbc.queryForObject(
                "INSERT INTO classroom (building_id, code, floor, capacity) VALUES (?, 'C-1', 1, 30) RETURNING id",
                Long.class, building);
        deviceId = jdbc.queryForObject(
                "INSERT INTO device (classroom_id, type, name, status) VALUES (?, 'TEMPERATURE', 'S1', 'ONLINE') RETURNING id",
                Long.class, classroom);
    }

    @AfterEach
    void cleanDatabase() {
        jdbc.execute("DELETE FROM reading_hourly");
        jdbc.execute("DELETE FROM reading_latest");
        jdbc.execute("DELETE FROM reading");
        jdbc.execute("DELETE FROM device");
        jdbc.execute("DELETE FROM classroom");
        jdbc.execute("DELETE FROM building");
    }

    @Test
    void firstReading_createsLatestRow() {
        ingest(20.0, "2026-01-10T10:00:00Z");

        assertThat(latestValue()).isEqualTo(20.0);
    }

    @Test
    void newerReading_replacesLatest() {
        ingest(20.0, "2026-01-10T10:00:00Z");
        ingest(25.0, "2026-01-10T11:00:00Z");

        assertThat(latestValue()).isEqualTo(25.0);
        assertThat(latestRecordedAt()).isEqualTo(Instant.parse("2026-01-10T11:00:00Z"));
    }

    @Test
    void olderReadingArrivingLate_doesNotOverwriteLatest() {
        ingest(25.0, "2026-01-10T11:00:00Z");
        ingest(18.0, "2026-01-10T09:00:00Z");

        assertThat(latestValue()).isEqualTo(25.0);
        assertThat(latestRecordedAt()).isEqualTo(Instant.parse("2026-01-10T11:00:00Z"));
        // The late reading is still stored as raw data.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM reading", Integer.class)).isEqualTo(2);
    }

    @Test
    void ingest_updatesDeviceLastSeenAt_withoutChangingStatus() {
        Instant before = Instant.now().minusSeconds(1);

        ingest(20.0, "2020-01-01T00:00:00Z");

        Instant lastSeen = jdbc.queryForObject("SELECT last_seen_at FROM device WHERE id = ?", Timestamp.class, deviceId)
                .toInstant();
        assertThat(lastSeen).isAfterOrEqualTo(before.truncatedTo(ChronoUnit.MILLIS));
        assertThat(jdbc.queryForObject("SELECT status FROM device WHERE id = ?", String.class, deviceId))
                .isEqualTo("ONLINE");
    }

    @Test
    void lastSeenAt_neverMovesBackwards() {
        Instant future = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);
        jdbc.update("UPDATE device SET last_seen_at = ? WHERE id = ?", Timestamp.from(future), deviceId);

        ingest(20.0, "2026-01-10T10:00:00Z");

        assertThat(jdbc.queryForObject("SELECT last_seen_at FROM device WHERE id = ?", Timestamp.class, deviceId)
                .toInstant()).isEqualTo(future);
    }

    private void ingest(double value, String recordedAt) {
        service.create(deviceId, new ReadingRequest("temperature", value, "C", Instant.parse(recordedAt)));
    }

    private double latestValue() {
        return jdbc.queryForObject("SELECT reading_value FROM reading_latest WHERE device_id = ? AND metric = 'temperature'",
                Double.class, deviceId);
    }

    private Instant latestRecordedAt() {
        return jdbc.queryForObject("SELECT recorded_at FROM reading_latest WHERE device_id = ? AND metric = 'temperature'",
                Timestamp.class, deviceId).toInstant();
    }
}
