package ni.edu.uam.iotaulas.dto;

import ni.edu.uam.iotaulas.model.AlertOperator;
import ni.edu.uam.iotaulas.model.AlertSeverity;

import java.time.Instant;

public record AlertResponse(Long id, Long ruleId, String ruleName, AlertSeverity severity, String metric,
                            AlertOperator operator, double threshold, Long deviceId, String deviceName,
                            double observedValue, Instant triggeredAt, Long acknowledgedBy,
                            String acknowledgedByName, Instant acknowledgedAt, Instant resolvedAt) {
}
