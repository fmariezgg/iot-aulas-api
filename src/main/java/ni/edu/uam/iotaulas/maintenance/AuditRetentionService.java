package ni.edu.uam.iotaulas.maintenance;

import ni.edu.uam.iotaulas.repository.AuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Deletes audit_log rows older than the retention window ({@code app.audit.retention-days}, 365 by default). */
@Service
public class AuditRetentionService {

    private static final Logger log = LoggerFactory.getLogger(AuditRetentionService.class);

    private final AuditLogRepository logs;
    private final Clock clock;
    private final int retentionDays;

    public AuditRetentionService(AuditLogRepository logs, Clock clock,
                                 @Value("${app.audit.retention-days:365}") int retentionDays) {
        this.logs = logs;
        this.clock = clock;
        this.retentionDays = retentionDays;
    }

    /** @return how many rows were deleted */
    @Transactional
    public int purge() {
        int deleted = logs.deleteOlderThan(Instant.now(clock).minus(Duration.ofDays(retentionDays)));
        if (deleted > 0) {
            log.info("Audit retention removed {} rows older than {} days", deleted, retentionDays);
        }
        return deleted;
    }
}
