package ni.edu.uam.iotaulas.dto;

import ni.edu.uam.iotaulas.model.AlertOperator;
import ni.edu.uam.iotaulas.model.AlertSeverity;

public record AlertRuleResponse(Long id, String name, String metric, Long deviceId, String deviceName,
                                AlertOperator operator, double threshold, AlertSeverity severity, boolean active,
                                Long createdBy, String createdByName) {
}
