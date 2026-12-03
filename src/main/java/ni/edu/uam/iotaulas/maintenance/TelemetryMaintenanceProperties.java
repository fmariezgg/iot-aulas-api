package ni.edu.uam.iotaulas.maintenance;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Thresholds of the telemetry maintenance job ({@code app.telemetry.maintenance.*}).
 * Cron expressions live on the scheduler; {@code scheduling-enabled=false} turns the schedule off.
 */
@ConfigurationProperties(prefix = "app.telemetry.maintenance")
public record TelemetryMaintenanceProperties(
        /* Raw readings older than this are dropped, one whole monthly partition at a time. */
        @DefaultValue("90") int rawRetentionDays,
        /* Hourly aggregates older than this are deleted. */
        @DefaultValue("730") int hourlyRetentionDays,
        /* Monthly partitions kept ready ahead of the current month. */
        @DefaultValue("2") int partitionsAheadMonths,
        /* How many closed hours back each aggregation run recomputes (covers late-arriving readings). */
        @DefaultValue("48") int aggregationWindowHours
) {
}
