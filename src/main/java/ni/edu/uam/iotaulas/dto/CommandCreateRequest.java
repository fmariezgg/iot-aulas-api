package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

public record CommandCreateRequest(
        @NotNull(message = "deviceId is required") Long deviceId,
        @NotNull(message = "issuedBy is required") Long issuedBy,
        @NotBlank(message = "type is required")
        @Size(max = 50, message = "type must have at most 50 characters") String type,
        // Optional parameters; when present it must be a JSON object (e.g. {"temperature": 22}).
        JsonNode payload
) {
}
