package ni.edu.uam.iotaulas.dto;

import tools.jackson.databind.JsonNode;

import java.time.Instant;

public record AuditLogResponse(Long id, Long userId, String userName, String action, String entityType,
                               Long entityId, JsonNode detail, Instant createdAt) {
}
