package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ni.edu.uam.iotaulas.model.AlertOperator;
import ni.edu.uam.iotaulas.model.AlertSeverity;

public record AlertRuleRequest(
        @NotBlank(message = "name is required")
        @Size(max = 100, message = "name must have at most 100 characters") String name,
        @NotBlank(message = "metric is required") String metric,
        // Optional: null applies the rule to every device.
        Long deviceId,
        @NotNull(message = "operator is required") AlertOperator operator,
        @NotNull(message = "threshold is required") Double threshold,
        // Optional: defaults to MEDIUM.
        AlertSeverity severity,
        @NotNull(message = "createdBy is required") Long createdBy
) {
}
