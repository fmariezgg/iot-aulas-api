package ni.edu.uam.iotaulas;

import ni.edu.uam.iotaulas.maintenance.TelemetryMaintenanceProperties;
import ni.edu.uam.iotaulas.maintenance.TelemetryMaintenanceScheduler;
import ni.edu.uam.iotaulas.maintenance.TelemetryMaintenanceService;
import ni.edu.uam.iotaulas.maintenance.TelemetryMaintenanceService.RetentionResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Maintenance job against PostgreSQL. "Now" is a fixed clock in 2019, so the test is independent of the real
 * date and never touches the partitions the migration created for the present; every reading_2019_* partition
 * created here is dropped afterwards.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class TelemetryMaintenanceTest {

    private static final Instant NOW = Instant.parse("2019-06-20T10:30:00Z");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager txManager;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private ApplicationContext context;

    private TelemetryMaintenanceService service;
    private long deviceId;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        // Defaults: raw 90 days, hourly 730 days, 2 months ahead, 48 hour window.
        service = new TelemetryMaintenanceService(jdbc, txManager, Clock.fixed(NOW, ZoneOffset.UTC),
                new TelemetryMaintenanceProperties(90, 730, 2, 48));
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
        for (String partition : jdbc.queryForList(
                "SELECT c.relname FROM pg_inherits i JOIN pg_class c ON c.oid = i.inhrelid "
                        + "WHERE i.inhparent = 'reading'::regclass AND c.relname LIKE 'reading\\_2019\\_%'", String.class)) {
            jdbc.execute("DROP TABLE " + partition);
        }
        jdbc.execute("DELETE FROM device");
        jdbc.execute("DELETE FROM classroom");
        jdbc.execute("DELETE FROM building");
    }

    @Test
    void scheduling_isDisabledInTests() {
        assertThat(context.getBeanNamesForType(TelemetryMaintenanceScheduler.class)).isEmpty();
    }

    @Test
    void ensurePartitions_createsCurrentPlusAheadMonths_andIsIdempotent() {
        assertThat(service.ensurePartitions()).contains(3);
        assertThat(service.ensurePartitions()).contains(0);

        assertThat(partitions()).contains("reading_2019_06", "reading_2019_07", "reading_2019_08", "reading_default");
        insertReading("2019-07-31T23:59:59Z", 1, "temperature");
        insertReading("2019-08-01T00:00:00Z", 1, "temperature");
        assertThat(partitionOf("2019-07-31T23:59:59Z")).isEqualTo("reading_2019_07");
        assertThat(partitionOf("2019-08-01T00:00:00Z")).isEqualTo("reading_2019_08");
    }

    @Test
    void ensurePartitions_skipsMonthWhoseRowsSitInDefault_andWarns(CapturedOutput output) {
        insertReading("2019-07-10T10:00:00Z", 1, "temperature");

        assertThat(service.ensurePartitions()).contains(2);

        assertThat(partitions()).doesNotContain("reading_2019_07");
        assertThat(output).contains("Cannot create partition reading_2019_07")
                .contains("Partition reading_default contains rows");
    }

    @Test
    void defaultPartitionWithRows_logsWarning(CapturedOutput output) {
        assertThat(service.warnIfDefaultHasRows()).isFalse();
        insertReading("2001-01-01T00:00:00Z", 1, "temperature");

        assertThat(service.warnIfDefaultHasRows()).isTrue();
        assertThat(output).contains("Partition reading_default contains rows");
    }

    @Test
    void aggregateHourly_computesStats_onlyForClosedHoursInWindow_andIsIdempotent() {
        insertReading("2019-06-19T08:10:00Z", 10, "temperature");
        insertReading("2019-06-19T08:50:00Z", 20, "temperature");
        insertReading("2019-06-19T08:20:00Z", 50, "humidity");
        insertReading("2019-06-20T10:15:00Z", 99, "temperature"); // current hour is not closed yet
        insertReading("2019-06-18T09:59:00Z", 99, "temperature"); // before the 48 h window

        assertThat(service.aggregateHourly()).contains(2);
        assertThat(service.aggregateHourly()).contains(2);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM reading_hourly", Integer.class)).isEqualTo(2);
        Map<String, Object> temp = bucket("temperature", "2019-06-19T08:00:00Z");
        assertThat(temp).containsEntry("avg_value", 15.0).containsEntry("min_value", 10.0)
                .containsEntry("max_value", 20.0).containsEntry("samples", 2);
        assertThat(bucket("humidity", "2019-06-19T08:00:00Z")).containsEntry("samples", 1);
    }

    @Test
    void aggregateHourly_recomputesBucketWhenLateReadingArrives_insteadOfIncrementing() {
        insertReading("2019-06-19T08:10:00Z", 10, "temperature");
        insertReading("2019-06-19T08:50:00Z", 20, "temperature");
        service.aggregateHourly();

        insertReading("2019-06-19T08:30:00Z", 30, "temperature");
        service.aggregateHourly();
        service.aggregateHourly();

        assertThat(bucket("temperature", "2019-06-19T08:00:00Z"))
                .containsEntry("samples", 3).containsEntry("avg_value", 20.0).containsEntry("max_value", 30.0);
    }

    @Test
    void retention_dropsOldPartition_keepsRecentOnes_andKeepsHourlyWithinRetention() {
        // Cutoff = 2019-03-22: Feb ends 2019-03-01 (expired); March ends 2019-04-01 (still partly within retention).
        jdbc.execute("CREATE TABLE reading_2019_02 PARTITION OF reading "
                + "FOR VALUES FROM ('2019-02-01T00:00:00Z') TO ('2019-03-01T00:00:00Z')");
        jdbc.execute("CREATE TABLE reading_2019_03 PARTITION OF reading "
                + "FOR VALUES FROM ('2019-03-01T00:00:00Z') TO ('2019-04-01T00:00:00Z')");
        insertReading("2019-02-10T10:10:00Z", 10, "temperature");
        insertReading("2019-02-10T10:40:00Z", 20, "temperature");
        insertReading("2019-03-25T10:00:00Z", 5, "temperature");
        insertReading("2001-01-01T00:00:00Z", 1, "temperature"); // DEFAULT partition must never be dropped
        insertHourly("2016-01-01T00:00:00Z"); // older than 730 days: deleted
        insertHourly("2018-01-01T00:00:00Z"); // within 730 days: kept

        RetentionResult result = service.enforceRetention().orElseThrow();

        assertThat(result.droppedPartitions()).isEqualTo(1);
        assertThat(result.deletedHourlyRows()).isEqualTo(1);
        assertThat(partitions()).doesNotContain("reading_2019_02").contains("reading_2019_03", "reading_default");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM reading", Integer.class)).isEqualTo(2);
        // The expired month survives as an hourly aggregate, as do the rows within hourly retention.
        assertThat(bucket("temperature", "2019-02-10T10:00:00Z"))
                .containsEntry("avg_value", 15.0).containsEntry("samples", 2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM reading_hourly WHERE bucket_start = '2018-01-01T00:00:00Z'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM reading_hourly WHERE bucket_start = '2016-01-01T00:00:00Z'",
                Integer.class)).isZero();
    }

    @Test
    void retention_isIdempotent() {
        jdbc.execute("CREATE TABLE reading_2019_02 PARTITION OF reading "
                + "FOR VALUES FROM ('2019-02-01T00:00:00Z') TO ('2019-03-01T00:00:00Z')");

        assertThat(service.enforceRetention().orElseThrow().droppedPartitions()).isEqualTo(1);
        assertThat(service.enforceRetention().orElseThrow().droppedPartitions()).isZero();
    }

    @Test
    void jobs_skipWhenAnotherInstanceHoldsTheAdvisoryLock() throws SQLException {
        try (Connection other = dataSource.getConnection()) {
            other.setAutoCommit(false);
            try (var stmt = other.createStatement()) {
                stmt.execute("SELECT pg_advisory_xact_lock(" + TelemetryMaintenanceService.LOCK_PARTITIONS + ")");
                stmt.execute("SELECT pg_advisory_xact_lock(" + TelemetryMaintenanceService.LOCK_AGGREGATION + ")");
                stmt.execute("SELECT pg_advisory_xact_lock(" + TelemetryMaintenanceService.LOCK_RETENTION + ")");

                assertThat(service.ensurePartitions()).isEmpty();
                assertThat(service.aggregateHourly()).isEmpty();
                assertThat(service.enforceRetention()).isEmpty();
            }
            other.commit();
        }

        assertThat(service.ensurePartitions()).isPresent();
    }

    private void insertReading(String recordedAt, double value, String metric) {
        jdbc.update("INSERT INTO reading (device_id, metric, reading_value, unit, recorded_at) "
                + "VALUES (?, ?, ?, 'u', ?::timestamptz)", deviceId, metric, value, recordedAt);
    }

    private void insertHourly(String bucketStart) {
        jdbc.update("INSERT INTO reading_hourly (device_id, metric, bucket_start, avg_value, min_value, max_value, samples) "
                + "VALUES (?, 'temperature', ?::timestamptz, 1, 1, 1, 1)", deviceId, bucketStart);
    }

    private Map<String, Object> bucket(String metric, String bucketStart) {
        return jdbc.queryForMap("SELECT avg_value, min_value, max_value, samples FROM reading_hourly "
                + "WHERE device_id = ? AND metric = ? AND bucket_start = ?::timestamptz", deviceId, metric, bucketStart);
    }

    private List<String> partitions() {
        return jdbc.queryForList("SELECT c.relname FROM pg_inherits i JOIN pg_class c ON c.oid = i.inhrelid "
                + "WHERE i.inhparent = 'reading'::regclass", String.class);
    }

    private String partitionOf(String recordedAt) {
        return jdbc.queryForObject("SELECT tableoid::regclass::text FROM reading WHERE recorded_at = ?::timestamptz",
                String.class, recordedAt);
    }
}
