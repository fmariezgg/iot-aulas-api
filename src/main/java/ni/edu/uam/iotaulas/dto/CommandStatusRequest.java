package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ni.edu.uam.iotaulas.model.CommandStatus;

public record CommandStatusRequest(
        @NotNull(message = "status is required") CommandStatus status,
        // Required when moving to FAILED.
        @Size(max = 500, message = "errorMessage must have at most 500 characters") String errorMessage
) {
}
