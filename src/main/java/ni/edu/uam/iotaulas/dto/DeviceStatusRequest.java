package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotNull;
import ni.edu.uam.iotaulas.model.DeviceStatus;

public record DeviceStatusRequest(@NotNull(message = "status is required") DeviceStatus status) {
}
