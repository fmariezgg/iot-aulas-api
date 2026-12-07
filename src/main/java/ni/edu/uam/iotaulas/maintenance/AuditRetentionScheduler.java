package ni.edu.uam.iotaulas.maintenance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Daily audit purge; shares the {@code scheduling-enabled} switch with the telemetry jobs (tests turn it off). */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.telemetry.maintenance.scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class AuditRetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(AuditRetentionScheduler.class);

    private final AuditRetentionService retention;

    public AuditRetentionScheduler(AuditRetentionService retention) {
        this.retention = retention;
    }

    @Scheduled(cron = "${app.audit.retention-cron:0 0 4 * * *}")
    void purge() {
        try {
            retention.purge();
        } catch (RuntimeException e) {
            log.error("Audit retention job failed", e);
        }
    }
}
