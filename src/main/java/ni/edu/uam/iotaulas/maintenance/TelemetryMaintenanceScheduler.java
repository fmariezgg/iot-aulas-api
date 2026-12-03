package ni.edu.uam.iotaulas.maintenance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Triggers the maintenance jobs. Disable with {@code app.telemetry.maintenance.scheduling-enabled=false}
 * (tests do); the cron expressions are configurable with the properties named below.
 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.telemetry.maintenance.scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class TelemetryMaintenanceScheduler {

    private static final Logger log = LoggerFactory.getLogger(TelemetryMaintenanceScheduler.class);

    private final TelemetryMaintenanceService maintenance;

    public TelemetryMaintenanceScheduler(TelemetryMaintenanceService maintenance) {
        this.maintenance = maintenance;
    }

    @Scheduled(cron = "${app.telemetry.maintenance.partitions-cron:0 0 2 * * *}")
    void createPartitions() {
        run("partition creation", maintenance::ensurePartitions);
    }

    @Scheduled(cron = "${app.telemetry.maintenance.aggregation-cron:0 5 * * * *}")
    void aggregate() {
        run("hourly aggregation", maintenance::aggregateHourly);
    }

    @Scheduled(cron = "${app.telemetry.maintenance.retention-cron:0 30 3 * * *}")
    void retain() {
        run("retention", maintenance::enforceRetention);
    }

    // A failing job must never kill the scheduler thread; it is retried on the next trigger.
    private void run(String job, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            log.error("Telemetry maintenance job '{}' failed", job, e);
        }
    }
}
