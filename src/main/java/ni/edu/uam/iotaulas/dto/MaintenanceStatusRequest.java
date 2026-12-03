package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotNull;
import ni.edu.uam.iotaulas.model.RequestStatus;

public record MaintenanceStatusRequest(@NotNull(message = "status is required") RequestStatus status) {
}
