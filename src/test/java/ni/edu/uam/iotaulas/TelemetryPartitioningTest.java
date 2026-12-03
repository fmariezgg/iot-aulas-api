package ni.edu.uam.iotaulas;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * V3 schema behaviour on the real Flyway-migrated PostgreSQL: partition layout and routing.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
class TelemetryPartitioningTest {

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
        jdbc.execute("DROP TABLE IF EXISTS reading_2019_03");
        jdbc.execute("DELETE FROM reading_hourly");
        jdbc.execute("DELETE FROM reading_latest");
        jdbc.execute("DELETE FROM reading");
        jdbc.execute("DELETE FROM device");
        jdbc.execute("DELETE FROM classroom");
        jdbc.execute("DELETE FROM building");
    }

    @Test
    void migrationCreatesDefaultAndCurrentPlusTwoMonthlyPartitions() {
        YearMonth now = YearMonth.now(ZoneOffset.UTC);
        List<String> partitions = jdbc.queryForList("""
                SELECT c.relname FROM pg_inherits i
                JOIN pg_class c ON c.oid = i.inhrelid
                WHERE i.inhparent = 'reading'::regclass""", String.class);

        assertThat(partitions).contains("reading_default")
                .contains(name(now), name(now.plusMonths(1)), name(now.plusMonths(2)));
    }

    @Test
    void reading_isRoutedToItsMonthlyPartition() {
        jdbc.execute("CREATE TABLE reading_2019_03 PARTITION OF reading "
                + "FOR VALUES FROM ('2019-03-01T00:00:00Z') TO ('2019-04-01T00:00:00Z')");

        insertReading("2019-03-15T10:00:00Z");

        assertThat(partitionOf("2019-03-15T10:00:00Z")).isEqualTo("reading_2019_03");
    }

    @Test
    void reading_outsideEveryPartition_landsInDefault() {
        insertReading("2019-03-15T10:00:00Z");

        assertThat(partitionOf("2019-03-15T10:00:00Z")).isEqualTo("reading_default");
    }

    @Test
    void reading_hasReceivedAtDefault() {
        insertReading("2019-03-15T10:00:00Z");

        Integer withReceivedAt = jdbc.queryForObject("SELECT count(*) FROM reading WHERE received_at IS NOT NULL",
                Integer.class);
        assertThat(withReceivedAt).isEqualTo(1);
    }

    @Test
    void readingHourly_rejectsZeroSamples() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO reading_hourly (device_id, metric, bucket_start, avg_value, min_value, max_value, samples)
                VALUES (?, 'temperature', '2019-03-15T10:00:00Z', 1, 1, 1, 0)""", deviceId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insertReading(String recordedAt) {
        jdbc.update("INSERT INTO reading (device_id, metric, reading_value, unit, recorded_at) "
                + "VALUES (?, 'temperature', 21.5, 'C', ?::timestamptz)", deviceId, recordedAt);
    }

    private String partitionOf(String recordedAt) {
        return jdbc.queryForObject(
                "SELECT tableoid::regclass::text FROM reading WHERE recorded_at = ?::timestamptz",
                String.class, recordedAt);
    }

    private static String name(YearMonth month) {
        return String.format("reading_%d_%02d", month.getYear(), month.getMonthValue());
    }
}
