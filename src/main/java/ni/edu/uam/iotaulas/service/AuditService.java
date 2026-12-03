package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.AuditLogResponse;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.model.AppUser;
import ni.edu.uam.iotaulas.model.AuditLog;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import ni.edu.uam.iotaulas.repository.AuditLogRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Clock;
import java.time.Instant;

/**
 * Appends rows to audit_log inside the caller's transaction, so the audit row and the audited change
 * commit or roll back together, and reads them back for the audit screen.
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

    /** Newest first; entityType is an optional filter (e.g. "command"). */
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> list(String entityType, int page, int size) {
        String filter = entityType == null || entityType.isBlank() ? null : entityType.trim();
        return PageResponse.from(logs.search(filter,
                Pagination.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))), this::toResponse);
    }

    private AuditLogResponse toResponse(AuditLog a) {
        AppUser user = a.getUser();
        return new AuditLogResponse(a.getId(), user == null ? null : user.getId(), user == null ? null : user.getName(),
                a.getAction(), a.getEntityType(), a.getEntityId(),
                a.getDetail() == null ? null : mapper.readTree(a.getDetail()), a.getCreatedAt());
    }
}
