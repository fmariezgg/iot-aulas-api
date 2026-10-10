package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ni.edu.uam.iotaulas.model.DeviceStatus;
import ni.edu.uam.iotaulas.model.DeviceType;

public record DeviceRequest(
        @NotNull(message = "classroomId is required")
        Long classroomId,

        @NotNull(message = "type is required")
        DeviceType type,

        @NotBlank(message = "name is required")
        @Size(max = 100, message = "name must have at most 100 characters")
        String name,

        @Size(max = 200, message = "mqttTopic must have at most 200 characters")
        String mqttTopic,

        // Optional: defaults to OFFLINE when omitted.
        DeviceStatus status
) {
}
