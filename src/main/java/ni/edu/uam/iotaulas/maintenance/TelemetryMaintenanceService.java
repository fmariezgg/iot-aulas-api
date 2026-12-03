package ni.edu.uam.iotaulas.maintenance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeps the partitioned {@code reading} table healthy: future monthly partitions, hourly aggregation and
 * retention. Every job runs in one transaction guarded by a PostgreSQL advisory lock, so only one app
 * instance runs a given job at a time; an instance that loses the race returns {@code Optional.empty()}.
 *
 * <p>Dynamic DDL is built only from computed {@link YearMonth} values with the fixed name pattern
 * {@code reading_YYYY_MM}; no external input ever reaches a SQL string.
 */
@Service
public class TelemetryMaintenanceService {

    /** Advisory lock keys (arbitrary constants, one per job). */
    public static final long LOCK_PARTITIONS = 0x494F5401L;
    public static final long LOCK_AGGREGATION = 0x494F5402L;
    public static final long LOCK_RETENTION = 0x494F5403L;

    private static final Logger log = LoggerFactory.getLogger(TelemetryMaintenanceService.class);
    private static final Pattern PARTITION_NAME = Pattern.compile("reading_(\\d{4})_(\\d{2})");

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final TelemetryMaintenanceProperties props;

    public TelemetryMaintenanceService(JdbcTemplate jdbc, PlatformTransactionManager txManager, Clock clock,
                                       TelemetryMaintenanceProperties props) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
        this.props = props;
    }

    public record RetentionResult(int droppedPartitions, int deletedHourlyRows) {
    }

    /**
     * Creates the monthly partitions for the current month and the next N months (idempotent).
     * A month is skipped with a WARNING if the DEFAULT partition already holds rows for it, because
     * PostgreSQL refuses to create the partition until those rows are moved by hand.
     *
     * @return number of partitions created, or empty if another instance holds the lock
     */
    public Optional<Integer> ensurePartitions() {
        return withLock(LOCK_PARTITIONS, () -> {
            YearMonth current = YearMonth.now(clock.withZone(ZoneOffset.UTC));
            int created = 0;
            for (int i = 0; i <= props.partitionsAheadMonths(); i++) {
                YearMonth month = current.plusMonths(i);
                String name = partitionName(month);
                if (partitionExists(name)) {
                    continue;
                }
                if (defaultHasRowsIn(month)) {
                    log.warn("Cannot create partition {}: the DEFAULT partition holds rows for that month; "
                            + "move them manually", name);
                    continue;
                }
                jdbc.execute("CREATE TABLE IF NOT EXISTS " + name + " PARTITION OF reading FOR VALUES FROM ('"
                        + start(month) + "') TO ('" + start(month.plusMonths(1)) + "')");
                created++;
            }
            warnIfDefaultHasRows();
            return created;
        });
    }

    /**
     * Recomputes hourly buckets for the last N closed hours from the raw data (never increments, so
     * re-running is idempotent and late-arriving readings are folded in).
     *
     * @return number of buckets upserted, or empty if another instance holds the lock
     */
    public Optional<Integer> aggregateHourly() {
        return withLock(LOCK_AGGREGATION, () -> {
            Instant end = clock.instant().truncatedTo(ChronoUnit.HOURS);
            return aggregate(end.minus(props.aggregationWindowHours(), ChronoUnit.HOURS), end);
        });
    }

    /**
     * Drops monthly partitions that end before the raw retention cutoff (DETACH + DROP, never a bulk
     * DELETE; the DEFAULT partition and partitions still within retention are untouched) and deletes
     * hourly rows older than the hourly retention. Hourly buckets of a partition are recomputed right
     * before it is dropped, so the aggregate survives even if the aggregation job was down.
     *
     * @return what was removed, or empty if another instance holds the lock
     */
    public Optional<RetentionResult> enforceRetention() {
        return withLock(LOCK_RETENTION, () -> {
            Instant now = clock.instant();
            Instant rawCutoff = now.minus(props.rawRetentionDays(), ChronoUnit.DAYS);
            int dropped = 0;
            for (YearMonth month : monthlyPartitions()) {
                Instant end = start(month.plusMonths(1));
                if (end.isAfter(rawCutoff)) {
                    continue;
                }
                String name = partitionName(month);
                aggregate(start(month), end);
                jdbc.execute("ALTER TABLE reading DETACH PARTITION " + name);
                jdbc.execute("DROP TABLE " + name);
                log.info("Dropped expired partition {}", name);
                dropped++;
            }
            int hourly = jdbc.update("DELETE FROM reading_hourly WHERE bucket_start < ?",
                    utc(now.minus(props.hourlyRetentionDays(), ChronoUnit.DAYS)));
            warnIfDefaultHasRows();
            return new RetentionResult(dropped, hourly);
        });
    }

    /** True if the DEFAULT partition holds rows, i.e. readings fell outside every monthly partition. */
    public boolean warnIfDefaultHasRows() {
        boolean hasRows = Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM reading_default)",
                Boolean.class));
        if (hasRows) {
            log.warn("Partition reading_default contains rows: readings arrived outside every monthly partition");
        }
        return hasRows;
    }

    private int aggregate(Instant from, Instant to) {
        return jdbc.update("""
                INSERT INTO reading_hourly (device_id, metric, bucket_start, avg_value, min_value, max_value, samples)
                SELECT device_id, metric, date_trunc('hour', recorded_at, 'UTC'),
                       avg(reading_value), min(reading_value), max(reading_value), count(*)
                FROM reading
                WHERE recorded_at >= ? AND recorded_at < ?
                GROUP BY device_id, metric, date_trunc('hour', recorded_at, 'UTC')
                ON CONFLICT (device_id, metric, bucket_start) DO UPDATE
                    SET avg_value = EXCLUDED.avg_value,
                        min_value = EXCLUDED.min_value,
                        max_value = EXCLUDED.max_value,
                        samples = EXCLUDED.samples
                """, utc(from), utc(to));
    }

    private List<YearMonth> monthlyPartitions() {
        List<String> names = jdbc.queryForList("""
                SELECT c.relname FROM pg_inherits i
                JOIN pg_class c ON c.oid = i.inhrelid
                WHERE i.inhparent = 'reading'::regclass""", String.class);
        // Anything not named reading_YYYY_MM (e.g. reading_default) is ignored on purpose.
        return names.stream().map(PARTITION_NAME::matcher).filter(Matcher::matches)
                .filter(m -> Integer.parseInt(m.group(2)) >= 1 && Integer.parseInt(m.group(2)) <= 12)
                .map(m -> YearMonth.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))))
                .sorted().toList();
    }

    private boolean partitionExists(String name) {
        return jdbc.queryForObject("SELECT to_regclass(?) IS NOT NULL", Boolean.class, name);
    }

    private boolean defaultHasRowsIn(YearMonth month) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM reading_default WHERE recorded_at >= ? AND recorded_at < ?)",
                Boolean.class, utc(start(month)), utc(start(month.plusMonths(1)))));
    }

    // Runs the job in a transaction that first tries the advisory lock; the lock is released at commit/rollback.
    private <T> Optional<T> withLock(long key, Supplier<T> job) {
        return Optional.ofNullable(tx.execute(status -> {
            if (!Boolean.TRUE.equals(jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(?)", Boolean.class, key))) {
                log.info("Maintenance job (lock {}) is running on another instance; skipping", key);
                return null;
            }
            return job.get();
        }));
    }

    private static String partitionName(YearMonth month) {
        return String.format("reading_%04d_%02d", month.getYear(), month.getMonthValue());
    }

    private static Instant start(YearMonth month) {
        return month.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
