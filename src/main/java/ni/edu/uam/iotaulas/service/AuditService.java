package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.model.AuditLog;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import ni.edu.uam.iotaulas.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Clock;
import java.time.Instant;

/**
 * Appends rows to audit_log inside the caller's transaction, so the audit row and the audited change
 * commit or roll back together.
 */
@Service
public class AuditService {

    private final AuditLogRepository logs;
    private final AppUserRepository users;
    private final ObjectMapper mapper;
    private final Clock clock;

    public AuditService(AuditLogRepository logs, AppUserRepository users, ObjectMapper mapper, Clock clock) {
        this.logs = logs;
        this.users = users;
        this.mapper = mapper;
        this.clock = clock;
    }

    /**
     * @param userId       acting user, or null when the action has no identified actor yet (no login)
     * @param detailPairs  alternating key, value strings stored as a JSON object, e.g. {@code "role", "TEACHER"}
     */
    @Transactional
    public void record(Long userId, String action, String entityType, Long entityId, String... detailPairs) {
        ObjectNode detail = mapper.createObjectNode();
        for (int i = 0; i + 1 < detailPairs.length; i += 2) {
            detail.put(detailPairs[i], detailPairs[i + 1]);
        }
        logs.save(new AuditLog(userId == null ? null : users.getReferenceById(userId), action, entityType,
                entityId, detail.toString(), Instant.now(clock)));
    }
}
